package com.railrush.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.OrderItem;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.core.type.TypeReference;
import com.railrush.common.constant.OrderConstant;
import com.railrush.common.constant.RedisKeyConstant;
import com.railrush.common.constant.RefundConstant;
import com.railrush.common.constant.WalletConstant;
import com.railrush.common.result.PageResult;
import com.railrush.common.result.Result;
import com.railrush.common.util.UserContext;
import com.railrush.mapper.OrderMapper;
import com.railrush.pojo.dto.*;
import com.railrush.pojo.entity.*;
import com.railrush.pojo.vo.*;
import com.railrush.service.*;
import jakarta.annotation.PostConstruct;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 订单模块核心服务实现
 * <p>职责：确认订单、提交订单(抢票)、状态轮询、订单列表/详情、取消、支付，
 * 以及 MQ 异步处理回调（抢票成功/失败）
 * <p>技术要点：
 * 1. 高并发抢票：先 Redis Lua 预检扣库存快速失败，再写 DB，避免 DB 压力
 * 2. 防重复提交：一次性提交令牌（Lua 原子校验+删除，失败可归还重试）
 * 3. 并发安全：Redisson 分布式锁 + 数据库 CAS 状态更新 + SQL 级库存上下界保护
 * 4. 缓存一致性：订单/详情/钱包/车次等缓存采用"写后失效"策略
 */
@Service
@Slf4j
public class OrderServiceImpl extends ServiceImpl<OrderMapper, Order> implements OrderService {

    /** 乘车人服务（确认页常用联系人、下单时查乘车人信息） */
    @Autowired
    private PassengerService passengerService;
    /** Redis 操作模板（库存/队列/令牌/缓存等） */
    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    /** 车次服务 */
    @Autowired
    private TrainService trainService;
    /** 车次库存服务（DB 层余票/已售量） */
    @Autowired
    private TrainStockService trainStockService;
    /** 车票服务（一人一票的选座记录） */
    @Autowired
    private OrderTicketService orderTicketService;
    /** 钱包服务（支付扣款） */
    @Autowired
    private WalletService walletService;
    /** 钱包流水服务（支付记账） */
    @Autowired
    private WalletRecordService walletRecordService;
    /** RabbitMQ 模板（提交订单后异步投递抢票消息） */
    @Autowired
    private RabbitTemplate rabbitTemplate;
    /** Redisson 客户端（分布式锁） */
    @Autowired
    private RedissonClient redissonClient;

    private DefaultRedisScript<Long> deductStockScript;// 扣减库存脚本
    private DefaultRedisScript<Long> enqueueOrderScript;// 入队脚本
    private DefaultRedisScript<Long> getQueuePositionScript;// 获取队列位置脚本
    private DefaultRedisScript<Long> dequeueOrderScript;// 出队脚本
    private DefaultRedisScript<Long> validateDeleteTokenScript;// 原子校验并删除提交令牌脚本
    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());// JSON工具（注册JavaTimeModule支持LocalDateTime序列化）

    /**
     * Bean 初始化时加载 classpath 下的 5 个 Lua 脚本
     * Lua 脚本在 Redis 端原子执行，避免高并发下的竞态条件
     */
    @PostConstruct
    public void init() {
        deductStockScript = new DefaultRedisScript<>();
        deductStockScript.setLocation(new ClassPathResource("lua/deduct_stock.lua"));
        deductStockScript.setResultType(Long.class);
        enqueueOrderScript = new DefaultRedisScript<>();
        enqueueOrderScript.setLocation(new ClassPathResource("lua/enqueue_order.lua"));
        enqueueOrderScript.setResultType(Long.class);
        getQueuePositionScript = new DefaultRedisScript<>();
        getQueuePositionScript.setLocation(new ClassPathResource("lua/get_queue_position.lua"));
        getQueuePositionScript.setResultType(Long.class);
        dequeueOrderScript = new DefaultRedisScript<>();
        dequeueOrderScript.setLocation(new ClassPathResource("lua/dequeue_order.lua"));
        dequeueOrderScript.setResultType(Long.class);
        validateDeleteTokenScript = new DefaultRedisScript<>();
        validateDeleteTokenScript.setLocation(new ClassPathResource("lua/validate_delete_token.lua"));
        validateDeleteTokenScript.setResultType(Long.class);
    }

    /**
     * 确认订单（订单确认页数据初始化）
     * <p>流程：
     * 1. 查询当前用户的常用乘车人
     * 2. 生成一次性提交令牌（防重复提交凭证，存 Redis，10 分钟有效）
     * 3. 查询该车次已售座位（前端选座页置灰不可选）
     * 4. 查询该席别总座位数
     *
     * @param orderConfirmDTO 车次号/乘车日期/席别
     * @return ConfirmOrderVO（已售座位、乘车人列表、提交令牌、总座位数）
     */
    @Override
    public Result confirm(OrderConfirmDTO orderConfirmDTO) {
        Long userId = UserContext.getUserId();
        if (userId == null) {
            return Result.fail("用户未登录");
        }

        // 1. 查询当前用户的常用乘车人
        List<Passenger> passengers = passengerService.query().eq("user_id", userId).list();
        List<PassengerVO> passengerVOs = passengers.stream().map(p -> {
            PassengerVO vo = new PassengerVO();
            BeanUtils.copyProperties(p, vo);
            return vo;
        }).collect(Collectors.toList());

        // 2. 生成提交令牌并存储
        String submitToken = UUID.randomUUID().toString().replace("-", "");//-替换为空字符
        stringRedisTemplate.opsForValue()
                .set(RedisKeyConstant.TOKEN_PREFIX + submitToken, userId.toString(), 10 * 60, TimeUnit.SECONDS); // 10分钟有效期

        // 3. 封装存储已选中座位
        Train t = trainService.query().eq("train_no", orderConfirmDTO.getTrainNo()).one();
        if (t == null) {
            return Result.fail("车次不存在");
        }
        List<String> soldSeats = new ArrayList<>();
        //获取已被选中的座位：先查活跃订单（排队中/成功/已支付）的订单号
        List<String> activeOrderNos = query()
                .eq("train_id", t.getId())
                .eq("train_date", orderConfirmDTO.getTrainDate())
                .eq("seat_type", orderConfirmDTO.getSeatType())
                .in("status", OrderConstant.ORDER_STATUS_WAITING,
                        OrderConstant.ORDER_STATUS_SUCCESS,
                        OrderConstant.ORDER_STATUS_PAID)
                .list()
                .stream().map(Order::getOrderNo).collect(Collectors.toList());
        if (!activeOrderNos.isEmpty()) {
            // 再根据订单号批量查车票，提取非空座位号
            soldSeats = orderTicketService.query()
                    .in("order_no", activeOrderNos)
                    .eq("seat_type", orderConfirmDTO.getSeatType())
                    .list()
                    .stream()
                    .map(OrderTicket::getSeatNo)
                    .filter(seatNo -> seatNo != null && !seatNo.isEmpty())
                    .collect(Collectors.toList());
        }

        // 4. 查询总座位数
        TrainStock stock = trainStockService.query()
                .eq("train_id", t.getId())
                .eq("train_date", orderConfirmDTO.getTrainDate())
                .eq("seat_type", orderConfirmDTO.getSeatType())
                .one();
        Integer totalSeats = stock != null ? stock.getTotal() : 100;

        // 5. 返回确认订单页数据
        return Result.ok(new ConfirmOrderVO(soldSeats, passengerVOs, submitToken, totalSeats));
    }

    /**
     * 提交订单（抢票核心入口，高并发设计）
     * <p>流程：
     * 1. Lua 原子校验并消费提交令牌，防止并发重复提交
     * 2. DB 校验：车次存在性、同车次重复下单、库存记录存在性
     * 3. Redis 库存预检：Lua 原子扣减，库存不足快速失败（不写 DB）
     * 4. 库存充足后事务内创建订单+车票（WAITING 排队状态）
     * 5. 加入排队队列（ZSET），记录排队位置
     * 6. 事务提交后发送 MQ 消息，异步执行抢票处理
     * <p>补偿机制：任何失败均回滚事务 + 回补 Redis 库存 + 归还令牌（允许重试）
     *
     * @param request        用于获取 X-Request-Token 请求头（提交令牌）
     * @param orderSubmitDTO 下单参数（车次/日期/席别/乘客/选中座位）
     * @return OrderSubmitVO（订单ID + 订单号）
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result submit(HttpServletRequest request, OrderSubmitDTO orderSubmitDTO) {
        String submitToken = request.getHeader("X-Request-Token");
        Long userId = UserContext.getUserId();

        // 原子校验+删除提交令牌，防止并发重复提交
        if (!validateAndDeleteSubmitToken(submitToken, userId)) {
            return Result.fail("提交令牌无效");
        }

        // stockKey 声明在 try 外，保证 catch 块能定位并回补 Redis 库存
        String stockKey = null;
        // 购票数量 = 乘客数量
        int seatCount = orderSubmitDTO.getPassengerIds().size();

        try {
            Train t = trainService.query()
                    .eq("train_no", orderSubmitDTO.getTrainNo())
                    .one();
            if (t == null) {
                restoreSubmitToken(submitToken, userId);
                return Result.fail("车次不存在");
            }

            // 检查用户是否已有该车次的活跃订单（防止反复进确认页重复提交）
            long activeOrderCount = query()
                    .eq("user_id", userId)
                    .eq("train_id", t.getId())
                    .eq("train_date", orderSubmitDTO.getTrainDate())
                    .eq("seat_type", orderSubmitDTO.getSeatType())
                    .in("status", OrderConstant.ORDER_STATUS_WAITING,
                            OrderConstant.ORDER_STATUS_SUCCESS,
                            OrderConstant.ORDER_STATUS_PAID)
                    .count();
            if (activeOrderCount > 0) {
                return Result.fail("您已购买过该车次的车票，请勿重复购买");
            }

            TrainStock ticket = trainStockService.query()
                    .eq("train_id", t.getId())
                    .eq("train_date", orderSubmitDTO.getTrainDate())
                    .eq("seat_type", orderSubmitDTO.getSeatType())
                    .one();
            if (ticket == null) {
                restoreSubmitToken(submitToken, userId);
                return Result.fail("车次库存不存在");
            }

            // ==================== 先校验库存（快速失败，不写DB） ====================
            stockKey = RedisKeyConstant.STOCK_KEY_PREFIX
                    + t.getTrainNo() + ":"
                    + orderSubmitDTO.getTrainDate() + ":"
                    + orderSubmitDTO.getSeatType();
            // 初始化 Redis 库存（不存在时从 DB 重建，扣除在途订单预留量，不设 TTL）
            // 使用 setIfAbsent 保证并发下仅一个线程初始化成功，避免 get+set 竞态覆盖
            if (stringRedisTemplate.opsForValue().get(stockKey) == null) {
                int waitingSeats = getWaitingSeatCount(t.getTrainNo(), orderSubmitDTO.getTrainDate(), orderSubmitDTO.getSeatType());
                int availableStock = Math.max(ticket.getStock() - waitingSeats, 0);
                stringRedisTemplate.opsForValue().setIfAbsent(stockKey, String.valueOf(availableStock));
            }
            // Lua 脚本原子扣减库存
            Long deductResult = stringRedisTemplate.execute(
                    deductStockScript,
                    Collections.singletonList(stockKey),
                    String.valueOf(seatCount)
            );
            if (deductResult == null || deductResult != 1) {
                restoreSubmitToken(submitToken, userId);
                return Result.fail("库存不足，抢票失败");
            }
            // ==================== 库存充足，创建订单 ====================
            Order order = new Order();
            //生成全局唯一订单号
            String orderNo = generateOrderNo();
            order.setOrderNo(orderNo);
            order.setUserId(userId);
            order.setTrainId(t.getId());
            order.setTrainNo(orderSubmitDTO.getTrainNo());
            order.setFromStationId(t.getFromStationId());
            order.setToStationId(t.getToStationId());
            order.setFromStationName(orderSubmitDTO.getFromStation());
            order.setToStationName(orderSubmitDTO.getToStation());
            order.setTrainDate(orderSubmitDTO.getTrainDate());
            order.setStartTime(t.getStartTime());
            order.setArriveTime(t.getArriveTime());
            order.setSeatType(orderSubmitDTO.getSeatType());
            order.setSeatCount(seatCount);
            order.setTotalAmount(ticket.getPrice()
                    .multiply(BigDecimal.valueOf(seatCount)));
            order.setStatus(OrderConstant.ORDER_STATUS_WAITING);
            order.setCreatedAt(LocalDateTime.now());
            //保存订单
            save(order);

            //保存选座到order_ticket
            List<String> selectedSeats = orderSubmitDTO.getSelectedSeats();
            saveOrderTicket(orderSubmitDTO, orderNo, selectedSeats, ticket);

            // ==================== 入队 ====================
            String queueKey = RedisKeyConstant.QUEUE_KEY_PREFIX
                    + t.getTrainNo() + ":"
                    + orderSubmitDTO.getTrainDate() + ":"
                    + orderSubmitDTO.getSeatType();

            Long waitCount = stringRedisTemplate.execute(
                    enqueueOrderScript,
                    Collections.singletonList(queueKey),
                    orderNo,
                    String.valueOf(System.currentTimeMillis())
            );
            order.setWaitCount(waitCount != null ? waitCount.intValue() : 0);
            updateById(order);
            // 新订单，清除列表缓存
            evictOrderListCache(userId);

            //发送MQ消息（事务提交后再发送，避免消费者读到未提交的数据导致消息静默丢失）
            Map<String, Object> msg = new HashMap<>();
            msg.put("orderId", order.getId());
            msg.put("orderNo", orderNo);
            msg.put("trainNo", t.getTrainNo());
            msg.put("trainDate", orderSubmitDTO.getTrainDate().toString());
            msg.put("seatType", orderSubmitDTO.getSeatType());
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    rabbitTemplate.convertAndSend(OrderConstant.ORDER_QUEUE, msg);
                }
            });

            //封装订单提交信息
            OrderSubmitVO orderSubmitVO = new OrderSubmitVO(order.getId(), orderNo);
            //返回订单提交信息
            return Result.ok(orderSubmitVO);
        } catch (DuplicateKeyException e) {
            // 唯一索引冲突：uk_seat（选座被他人先占）或同车次重复下单，DB层兜底拦截
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            if (stockKey != null) stringRedisTemplate.opsForValue().increment(stockKey, seatCount);
            restoreSubmitToken(submitToken, userId);
            String errMsg = e.getMessage() != null ? e.getMessage() : "";
            if (errMsg.contains("uk_seat")) {
                log.warn("用户{}选座冲突，车次{}，座位已被他人锁定，库存已回补", userId, orderSubmitDTO.getTrainNo());
                return Result.fail("该座位已被他人选购，请更换座位重试");
            }
            log.warn("用户{}重复下单被拦截，车次{}，库存已回补", userId, orderSubmitDTO.getTrainNo());
            return Result.fail("您已购买过该车次的车票，请勿重复购买");
        } catch (Exception e) {
            // 数据库写入失败，手动标记事务回滚 + 回补 Redis 库存 + 归还令牌
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            if (stockKey != null) stringRedisTemplate.opsForValue().increment(stockKey, seatCount);
            restoreSubmitToken(submitToken, userId);
            log.error("订单创建失败，Redis库存已回补{}张，令牌已归还", seatCount, e);
            return Result.fail("系统繁忙，请稍后重试");
        }
    }

    /**
     * 查询订单状态（前端提交订单后轮询使用）
     * <p>按状态返回附加信息：
     * - 抢票成功(待支付)：返回支付金额 + 抢票成功时间（用于支付倒计时，取 Redis 保证多端一致）
     * - 排队中：通过 Lua 脚本查询 Redis 队列中的实时排队位置
     *
     * @param orderNo 订单号
     * @return OrderStatusVO（状态文案/金额/成功时间/排队位置）
     */
    @Override
    public Result status(String orderNo) {
        Order order = query().eq("order_no", orderNo).one();
        if (order == null) {
            return Result.fail("订单不存在");
        }
        Integer status = order.getStatus();
        OrderStatusVO orderStatusVO = new OrderStatusVO();
        // 状态码 → 前端展示文案
        orderStatusVO.setStatus(switch (status) {
            case 0 -> OrderConstant.ORDER_STATUS_WAITING_DESC;
            case 1 -> OrderConstant.ORDER_STATUS_SUCCESS_DESC;
            case 2 -> OrderConstant.ORDER_STATUS_FAILURE_DESC;
            case 3 -> OrderConstant.ORDER_STATUS_PAID_DESC;
            case 4 -> OrderConstant.ORDER_STATUS_REFUND_DESC;
            case 5 -> OrderConstant.ORDER_STATUS_CANCEL_DESC;
            default -> "未知状态";
        });

        if (status == OrderConstant.ORDER_STATUS_SUCCESS) {
            orderStatusVO.setAmount(order.getTotalAmount());
            // 从 Redis 读取抢票成功时间（而非 LocalDateTime.now()），保证倒计时一致
            String successTime = stringRedisTemplate.opsForValue()
                    .get(RedisKeyConstant.SUCCESS_TIME_PREFIX + order.getOrderNo());
            orderStatusVO.setSuccessTime(successTime != null ? successTime :
                    LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
            orderStatusVO.setWaitCount(0);
        }
        //排队中
        if (status == OrderConstant.ORDER_STATUS_WAITING) {
            String queueKey = RedisKeyConstant.QUEUE_KEY_PREFIX
                    + order.getTrainNo() + ":"
                    + order.getTrainDate() + ":"
                    + order.getSeatType();
            //0在最前面，-1表示不在队列中,其余表示在队列的具体位置
            Long position = stringRedisTemplate.execute(
                    getQueuePositionScript,
                    Collections.singletonList(queueKey), // KEYS 参数：排队队列 key
                    order.getOrderNo()// ARGV[1]：订单号
            );
            //设置排队位置
            orderStatusVO.setWaitCount(position != null && position >= 0 ?
                    position.intValue() : 0);
        }
        return Result.ok(orderStatusVO);
    }

    /**
     * 分页查询当前用户的订单列表（缓存优先策略）
     * <p>缓存设计：
     * - key：railrush:order:list:cache:{userId}:{page}:{size}，按用户+分页维度缓存
     * - 空结果短 TTL 缓存防穿透；随机 TTL 防雪崩
     * - 写操作（下单/支付/取消等）主动清除缓存保证一致性
     *
     * @param orderDTO 分页参数
     * @return PageResult&lt;OrderVO&gt;（按创建时间倒序）
     */
    @Override
    public Result getOrders(OrderDTO orderDTO) {
        Long userId = UserContext.getUserId();
        int pageNum = orderDTO.getPage();
        int pageSize = orderDTO.getPageSize();

        // 尝试从缓存获取
        String listCacheKey = RedisKeyConstant.ORDER_LIST_CACHE_PREFIX + userId + ":" + pageNum + ":" + pageSize;
        String cachedJson = stringRedisTemplate.opsForValue().get(listCacheKey);
        if (cachedJson != null) {
            if (cachedJson.isEmpty()) {
                return Result.ok(new PageResult<>(0L, Collections.emptyList()));
            }
            try {
                PageResult<?> pageResult = objectMapper.readValue(cachedJson,
                        new TypeReference<PageResult<OrderVO>>() {
                        });
                return Result.ok(pageResult);
            } catch (Exception e) {
                log.warn("订单列表缓存反序列化失败, key={}", listCacheKey, e);
            }
        }

        // 缓存未命中，查 DB
        Page<Order> page = orderDTO.toMPPage(new OrderItem().setColumn("created_at").setAsc(false));
        Page<Order> orderPage = query()
                .eq("user_id", userId)
                .page(page);
        if (orderPage.getTotal() == 0) {
            // 缓存空结果防穿透
            int emptyTtl = 60 + ThreadLocalRandom.current().nextInt(60);
            stringRedisTemplate.opsForValue().set(listCacheKey, "", emptyTtl, TimeUnit.SECONDS);
            return Result.ok(new PageResult<>(0L, Collections.emptyList()));
        }
        //封装VO
        List<OrderVO> orderVOS = orderPage.getRecords()
                .stream()
                .map(this::getOrderVO)
                .collect(Collectors.toList());

        PageResult<?> pageResult = new PageResult<>(orderPage.getTotal(), orderVOS);

        // 写入缓存，随机 TTL 防雪崩
        int ttl = RedisKeyConstant.LIST_CACHE_EXPIRE_TIME
                + ThreadLocalRandom.current().nextInt(60 * 5);
        try {
            String json = objectMapper.writeValueAsString(pageResult);
            stringRedisTemplate.opsForValue().set(listCacheKey, json, ttl, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.warn("订单列表缓存序列化失败, key={}", listCacheKey, e);
        }

        return Result.ok(pageResult);
    }

    /**
     * 查询订单详情（缓存优先，未命中查 DB 并回填，随机 TTL 防雪崩）
     *
     * @param orderNo 订单号
     * @return OrderDetail（订单信息+乘客车票+退款预览金额）
     */
    @Override
    public Result getOrderDetails(String orderNo) {
        String cacheKey = RedisKeyConstant.ORDER_DETAIL_CACHE_PREFIX + orderNo;
        String cache = stringRedisTemplate.opsForValue().get(cacheKey);
        if (cache != null) {
            try {
                OrderDetail orderDetail = objectMapper.readValue(cache, OrderDetail.class);
                return Result.ok(orderDetail);
            } catch (Exception e) {
                log.warn("订单详情缓存反序列化失败, key={}", cacheKey, e);
            }
        }
        Order order = query().eq("order_no", orderNo).one();
        if (order == null) {
            return Result.fail("订单不存在");
        }
        OrderDetail orderDetail = getOrderDetail(order);

        try {
            String cachevalue = objectMapper.writeValueAsString(orderDetail);
            int ttl = RedisKeyConstant.LIST_CACHE_EXPIRE_TIME
                    + ThreadLocalRandom.current().nextInt(60 * 2);
            stringRedisTemplate.opsForValue().set(cacheKey, cachevalue, ttl, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.warn("订单详情缓存序列化失败, key={}", cacheKey, e);
        }
        return Result.ok(orderDetail);
    }

    /**
     * 组装订单详情对象（内部方法）
     * <p>包含：基础订单信息、每位乘客的车票（座位/票价）、退款预览
     * <p>退款阶梯手续费按距开车时间计算：≥15天免收、≥48小时5%、≥24小时10%、其余20%
     *
     * @param order 订单实体
     * @return OrderDetail
     */
    public OrderDetail getOrderDetail(Order order) {
        String orderNo = order.getOrderNo();
        OrderVO orderVO = getOrderVO(order);
        OrderDetail orderDetail = new OrderDetail();
        BeanUtils.copyProperties(orderVO, orderDetail);
        orderDetail.setFromStationName(order.getFromStationName());
        orderDetail.setToStationName(order.getToStationName());
        orderDetail.setStartTime(order.getStartTime().toString());
        orderDetail.setArriveTime(order.getArriveTime().toString());
        orderDetail.setSeatType(order.getSeatType());

        // 查询该订单下所有车票（每位乘客一张）
        List<OrderTicket> tickets = orderTicketService.query()
                .eq("order_no", orderNo)
                .list();

        orderDetail.setSeatNo(!tickets.isEmpty() ? tickets.get(0).getSeatNo() : null);
        orderDetail.setPayTime(order.getPayTime() != null ?
                order.getPayTime().format(DateTimeFormatter
                        .ofPattern("yyyy-MM-dd HH:mm:ss")) : null);
        orderDetail.setPassengerVOSs(tickets.stream()
                // 车票 → 乘客VO（姓名/身份证/座位/票价）
                .map(t -> {
                    PassengerVO passengerVO = new PassengerVO();
                    passengerVO.setName(t.getPassengerName());
                    passengerVO.setIdCard(t.getIdCard());
                    passengerVO.setSeatNo(t.getSeatNo());
                    passengerVO.setTicketPrice(t.getTicketPrice());
                    return passengerVO;
                })
                .collect(Collectors.toList()));
        // 根据距开车时间计算阶梯手续费
        LocalDateTime departureTime = LocalDateTime.of(order.getTrainDate(), order.getStartTime().toLocalTime());
        long hoursUntilDeparture = Duration.between(LocalDateTime.now(), departureTime).toHours();
        BigDecimal feeRate;
        if (hoursUntilDeparture >= 15 * 24) {
            feeRate = RefundConstant.HAND_FEE_FREE;
        } else if (hoursUntilDeparture >= 48) {
            feeRate = RefundConstant.HAND_FEE_5;
        } else if (hoursUntilDeparture >= 24) {
            feeRate = RefundConstant.HAND_FEE_10;
        } else {
            feeRate = RefundConstant.HAND_FEE_20;
        }
        BigDecimal refundFee = orderVO.getTotalAmount().multiply(feeRate).setScale(2, RoundingMode.HALF_UP);
        orderDetail.setRefundFee(refundFee);
        // 实际退款金额 = 订单总额 - 手续费
        BigDecimal refundAmount = orderVO.getTotalAmount().subtract(refundFee);
        orderDetail.setRefundAmount(refundAmount);
        return orderDetail;
    }

    /**
     * 取消订单（用户主动取消 / 支付超时自动取消）
     * 使用 ORDER_PAY_LOCK 与 payOrder 共享同一把锁，保证取消与支付互斥
     * <p>取消成功后：CAS 置状态 → 清缓存 → 删车票释放座位 → DB 库存返还 → Redis 库存返还
     *
     * @param orderNo 订单号
     * @return 取消结果（仅抢票成功待支付状态的订单可取消）
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result cancelOrder(String orderNo) {
        //添加分布式锁（与payOrder共用同一把锁，防止取消和支付并发覆盖状态）
        RLock lock = redissonClient.getLock(RedisKeyConstant.ORDER_PAY_LOCK + orderNo);
        boolean locked = false;
        try {
            locked = lock.tryLock(3, 10, TimeUnit.SECONDS);//每3秒尝试一次，10s过期
            if (!locked) {
                return Result.fail("订单正在处理中，请稍后重试");
            }
            Order order = query().eq("order_no", orderNo).one();
            if (order == null) {
                return Result.fail("订单不存在");
            }
            if (order.getStatus() != OrderConstant.ORDER_STATUS_SUCCESS) {
                return Result.fail("该订单状态不可取消");
            }
            // CAS更新：仅当状态仍为SUCCESS时才更新为CANCEL，防止并发覆盖
            boolean casSuccess = update()
                    .eq("id", order.getId())
                    .eq("status", OrderConstant.ORDER_STATUS_SUCCESS)
                    .set("status", OrderConstant.ORDER_STATUS_CANCEL)
                    .update();
            if (!casSuccess) {
                return Result.fail("该订单状态不可取消");
            }
            evictOrderListCache(order.getUserId());// 清除列表缓存
            evictOrderDetailCache(orderNo);// 清除详情缓存
            // 删除抢票成功时间缓存
            stringRedisTemplate.delete(RedisKeyConstant.SUCCESS_TIME_PREFIX + orderNo);
            // 删除票据记录，释放座位占用（允许重新购买）
            orderTicketService.query().eq("order_no", orderNo).list()
                    .forEach(ticket -> orderTicketService.removeById(ticket.getId()));

            // 1. 数据库库存返还：sold = sold - seatCount（带下界保护，防止sold变为负数）
            boolean updated = trainStockService.update(
                    new LambdaUpdateWrapper<TrainStock>()
                            .eq(TrainStock::getTrainId, order.getTrainId())
                            .eq(TrainStock::getTrainDate, order.getTrainDate())
                            .eq(TrainStock::getSeatType, order.getSeatType())
                            .ge(TrainStock::getSold, order.getSeatCount())
                            .setSql("sold = sold - " + order.getSeatCount())
            );
            if (!updated) {
                log.error("订单{}数据库库存返还失败", order.getOrderNo());
                throw new RuntimeException("订单" + orderNo + "数据库库存返还失败");
            }
            evictTrainSearchCache(order.getTrainDate());

            // 2. Redis 库存返还：stockKey 增加 seatCount
            String stockKey = RedisKeyConstant.STOCK_KEY_PREFIX
                    + order.getTrainNo() + ":"
                    + order.getTrainDate() + ":"
                    + order.getSeatType();
            Long newStock = stringRedisTemplate.opsForValue().increment(stockKey, order.getSeatCount());
            log.info("订单{}取消，Redis库存返还{}张，当前库存: {}", order.getOrderNo(), order.getSeatCount(), newStock);

            return Result.ok("订单已取消");
        } catch (InterruptedException e) {
            log.warn("取消订单获取锁被中断,orderNo={}", orderNo, e);
            Thread.currentThread().interrupt();
            return Result.fail("系统繁忙，请稍后重试");
        } finally {
            if (locked && lock.isHeldByCurrentThread()) {//判断是否是当前线程持有锁
                lock.unlock();
            }
        }
    }

    /**
     * 支付订单（钱包余额支付）
     * <p>并发控制：订单锁（同订单互斥，与取消共用）+ 钱包锁（同用户钱包互斥）双锁保护
     * <p>事务内操作：钱包扣款（SQL 级 CAS 防透支）→ 订单状态置已支付 → 钱包流水记账，任一失败整体回滚
     * <p>支付成功后清除相关缓存及支付超时 key（防止过期事件误触发自动取消）
     *
     * @param orderNo     订单号
     * @param payOrderDTO 支付参数（支付方式）
     * @return 支付结果
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result payOrder(String orderNo, PayOrderDTO payOrderDTO) {
        Long userId = UserContext.getUserId();
        if (userId == null) {
            return Result.fail("用户未登录");
        }
        RLock lock = redissonClient.getLock(RedisKeyConstant.ORDER_PAY_LOCK + orderNo);
        //ORDER_PAY_LOCK 锁的是 orderNo，不是 userId。同一用户可以同时支付不同的订单。
        RLock walletLock = redissonClient.getLock(RedisKeyConstant.WALLET_LOCK + userId);
        boolean locked = false;
        boolean walletLocked = false;
        try {
            //最多3s获取锁，10s自动释放
            locked = lock.tryLock(3, 10, TimeUnit.SECONDS);
            if (!locked) {
                return Result.fail("订单正在处理中，请稍后重试");
            }
            walletLocked = walletLock.tryLock(3, 10, TimeUnit.SECONDS);
            if (!walletLocked) {
                return Result.fail("钱包正在处理中，请稍后重试");
            }
            //失败直接return，不触发回滚（业务校验失败属于正常流程，非异常）
            Order order = query().eq("order_no", orderNo).one();
            if (order == null) {
                return Result.fail("订单不存在");
            }
            Integer payType = payOrderDTO.getPayType();
            if (payType == null || payType < 1 || payType > 2) {
                return Result.fail("支付类型错误");
            }
            BigDecimal amount = order.getTotalAmount();
            if (amount == null || amount.negate().doubleValue() >= 0) {
                return Result.fail("支付金额不能小于等于零");
            }
            if (order.getStatus() != OrderConstant.ORDER_STATUS_SUCCESS) {
                return Result.fail("该订单状态不可支付");
            }
            Wallet wallet = walletService.query().eq("user_id", userId).one();
            if (wallet == null) {
                return Result.fail("用户钱包未注册");
            }
            if (wallet.getBalance().doubleValue() < amount.doubleValue()) {
                return Result.fail("钱包余额不足,请氪金!!!");
            }

            //DB操作，失败整体回滚
            // 扣减钱包余额（SQL级CAS：WHERE balance >= amount，防止锁超时后并发透支）
            boolean walletUpdated = walletService.update(
                    new LambdaUpdateWrapper<Wallet>()
                            .eq(Wallet::getId, wallet.getId())
                            .ge(Wallet::getBalance, amount)
                            .setSql("balance = balance - " + amount)
            );
            if (!walletUpdated) {
                return Result.fail("钱包余额不足,请氪金!!!");
            }

            //更新订单状态为已支付，记录支付时间
            order.setStatus(OrderConstant.ORDER_STATUS_PAID);
            order.setPayTime(LocalDateTime.now());
            updateById(order);

            // 保存钱包流水记录（支出记为负数）
            WalletRecord walletRecord = new WalletRecord();
            walletRecord.setUserId(userId);
            walletRecord.setWalletId(wallet.getId());
            walletRecord.setAmount(amount.negate()); // 设置金额为负值表示支出
            walletRecord.setType(WalletConstant.WALLET_RECORD_CONSUME);
            walletRecord.setOrderId(order.getId());
            walletRecord.setRemark("支付订单:" + orderNo);
            walletRecord.setCreatedAt(LocalDateTime.now());
            walletRecordService.save(walletRecord);

            evictWalletCache(userId);// 清除钱包缓存
            evictOrderListCache(userId);// 清除列表缓存
            evictOrderDetailCache(orderNo);// 清除详情缓存
            evictAuthCache(userId);// 总消费和出行次数变化
            // 删除支付超时key，防止过期事件触发误取消
            stringRedisTemplate.delete(RedisKeyConstant.ORDER_PAY_TIMEOUT_PREFIX + orderNo);

            return Result.ok("支付成功");
        } catch (InterruptedException e) {
            log.warn("支付订单获取锁被中断,orderNo={}", orderNo);
            Thread.currentThread().interrupt();
            return Result.fail("系统繁忙，请稍后重试");
        } finally {
            if (locked && lock.isHeldByCurrentThread()) {//判断是否是当前线程持有锁
                lock.unlock();
            }
            if (walletLocked && walletLock.isHeldByCurrentThread()) {
                walletLock.unlock();
            }
        }
    }

    /**
     * 保存选座记录到 order_ticket（一人一票）
     * <p>性能：IN 批量查询乘客避免 N+1，saveBatch 批量插入
     * <p>防冲突：依赖表上 uk_seat 唯一索引兜底，冲突时抛 DuplicateKeyException
     *
     * @param orderSubmitDTO 下单参数（乘客ID列表/车次/日期/席别）
     * @param orderNo        订单号
     * @param selectedSeats  用户选中的座位号列表（未选座时为空）
     * @param ticket         库存记录（取票价）
     */
    private void saveOrderTicket(OrderSubmitDTO orderSubmitDTO, String orderNo, List<String> selectedSeats, TrainStock ticket) {
        List<Long> passengerIds = orderSubmitDTO.getPassengerIds();
        // 一次性批量查询所有乘客
        Map<Long, Passenger> passengerMap = passengerService.query()
                .in("id", passengerIds)
                .list()
                .stream()
                .collect(Collectors.toMap(Passenger::getId, p -> p));

        // 组装所有票据
        List<OrderTicket> orderTickets = new ArrayList<>();
        for (int i = 0; i < passengerIds.size(); i++) {
            Long passengerId = passengerIds.get(i);
            Passenger p = passengerMap.get(passengerId);
            if (p != null) {
                OrderTicket orderTicket = new OrderTicket();
                orderTicket.setOrderNo(orderNo);
                orderTicket.setTrainNo(orderSubmitDTO.getTrainNo());
                orderTicket.setTrainDate(orderSubmitDTO.getTrainDate());
                orderTicket.setPassengerId(passengerId);
                orderTicket.setPassengerName(p.getName());
                orderTicket.setIdCard(p.getIdCard());
                orderTicket.setSeatType(orderSubmitDTO.getSeatType());
                // 座位号与乘客按索引一一对应，未选座时置空串
                orderTicket.setSeatNo(selectedSeats != null && i < selectedSeats.size() ? selectedSeats.get(i) : "");
                orderTicket.setTicketPrice(ticket.getPrice());
                orderTicket.setCreatedAt(LocalDateTime.now());
                orderTickets.add(orderTicket);
            }
        }
        // 批量插入
        if (!orderTickets.isEmpty()) {
            orderTicketService.saveBatch(orderTickets);
        }
    }

    /**
     * Order 实体 → 列表展示 VO
     * <p>包含：路线文本拼接、状态码→文案映射、时间格式化；
     * 待支付状态额外从 Redis 取抢票成功时间（供前端倒计时）
     *
     * @param order 订单实体
     * @return OrderVO
     */
    public OrderVO getOrderVO(Order order) {
        OrderVO orderVO = new OrderVO();
        orderVO.setId(order.getId());
        orderVO.setOrderNo(order.getOrderNo());
        orderVO.setTrainNo(order.getTrainNo());
        orderVO.setRouteText(order.getFromStationName() +
                "->" + order.getToStationName());
        orderVO.setTrainDate(order.getTrainDate().toString());
        orderVO.setTotalAmount(order.getTotalAmount());
        orderVO.setStatus(order.getStatus());
        orderVO.setStatusText(switch (order.getStatus()) {
            case 0 -> "排队中";
            case 1 -> "待支付";
            case 2 -> "失败";
            case 3 -> "已支付";
            case 4 -> "已退票";
            case 5 -> "已取消";
            default -> "未知状态";
        });
        orderVO.setCreateTime(order.getCreatedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        // 状态为待支付(1)时，从 Redis 读取抢票成功时间
        if (order.getStatus() == OrderConstant.ORDER_STATUS_SUCCESS) {
            String successTime = stringRedisTemplate.opsForValue()
                    .get(RedisKeyConstant.SUCCESS_TIME_PREFIX + order.getOrderNo());
            orderVO.setSuccessTime(successTime);
        }
        return orderVO;
    }

    /**
     * 原子校验并删除提交令牌（使用 Lua 脚本保证原子性）
     *
     * @param token  提交令牌
     * @param userId 当前用户ID
     * @return 是否有效
     */
    private boolean validateAndDeleteSubmitToken(String token, Long userId) {
        if (token == null || userId == null) return false;
        Long result = stringRedisTemplate.execute(
                validateDeleteTokenScript,
                Collections.singletonList(RedisKeyConstant.TOKEN_PREFIX + token),
                userId.toString()
        );
        return result != null && result == 1;
    }

    /**
     * 业务失败时归还提交令牌（允许用户重试，避免因后端处理失败导致用户被卡死）
     *
     * @param token  提交令牌
     * @param userId 当前用户ID
     */
    private void restoreSubmitToken(String token, Long userId) {
        if (token == null || userId == null) return;
        stringRedisTemplate.opsForValue()
                .set(RedisKeyConstant.TOKEN_PREFIX + token, userId.toString(), 10 * 60, TimeUnit.SECONDS);
    }

    /**
     * 清除用户的订单列表分页缓存（SCAN 匹配所有分页 key 后批量删除）
     */
    public void evictOrderListCache(Long userId) {
        Set<String> keys = stringRedisTemplate.keys(RedisKeyConstant.ORDER_LIST_CACHE_PREFIX + userId + ":*");
        if (keys != null && !keys.isEmpty()) {
            stringRedisTemplate.delete(keys);
        }
    }

    /**
     * 清除订单详情缓存
     */
    public void evictOrderDetailCache(String orderNo) {
        stringRedisTemplate.delete(RedisKeyConstant.ORDER_DETAIL_CACHE_PREFIX + orderNo);
    }

    /**
     * 清除钱包缓存
     */
    private void evictWalletCache(Long userId) {
        stringRedisTemplate.delete(RedisKeyConstant.WALLET_CACHE_PREFIX + userId);
    }

    /**
     * 清除用户认证缓存
     */
    private void evictAuthCache(Long userId) {
        stringRedisTemplate.delete(RedisKeyConstant.AUTH_CACHE_KEY + userId);
    }

    /**
     * 清除列车搜索缓存
     */
    public void evictTrainSearchCache(LocalDate trainDate) {
        if (trainDate == null) {
            return;
        }
        String pattern = RedisKeyConstant.TRAIN_LIST_CACHE_KEY + "*:" + trainDate;
        Set<String> keys = stringRedisTemplate.keys(pattern);
        if (keys != null && !keys.isEmpty()) {
            stringRedisTemplate.delete(keys);
        }
    }

    /**
     * 生成全局唯一订单号：RR + yyyyMMdd + 6位序列号
     * <p>序列号基于 Redis INCR 按天自增，保证高并发下唯一且递增
     */
    private String generateOrderNo() {
        String dateStr = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String redisKey = RedisKeyConstant.ORDER_SEQ_PREFIX + dateStr;
        Long seq = stringRedisTemplate.opsForValue().increment(redisKey);
        if (seq == null) {
            seq = 1L;
        }
        return String.format("%s%s%06d", OrderConstant.ORDER_NO_PREFIX, dateStr, seq);
    }

    /**
     * 统计在途（WAITING）订单已预留的座位数
     * 用于 Redis 库存重建时扣除，避免超卖
     */
    private int getWaitingSeatCount(String trainNo, LocalDate trainDate, String seatType) {
        List<Order> waitingOrders = query().eq("train_no", trainNo)
                .eq("train_date", trainDate)
                .eq("seat_type", seatType)
                .eq("status", OrderConstant.ORDER_STATUS_WAITING)
                .list();
        return waitingOrders.stream()
                .mapToInt(Order::getSeatCount)
                .sum();
    }

    /**
     * 处理订单成功（MQ 消费者回调）
     * <p>流程：CAS 幂等置状态(WAITING→SUCCESS) → 清缓存 → DB已售量扣减(带上界保护)
     * → 存抢票成功时间 → 出队 → 设支付超时key(过期触发自动取消)
     * <p>幂等性：CAS 条件更新保证 MQ 重复投递时安全跳过
     *
     * @param orderId  订单ID
     * @param orderNo  订单号
     * @param queueKey 排队队列 Redis key
     */
    @Transactional(rollbackFor = Exception.class)
    public void processOrderSuccess(Long orderId, String orderNo, String queueKey) {
        Order order = query().eq("id", orderId).one();
        if (order == null) {
            log.error("订单{}处理失败，订单不存在", orderNo);
            return;
        }
        //CAS：仅当排队中时才更新订单状态和等待次数(乐观锁幂等)
        boolean casSuccess = update()
                .eq("id", orderId)
                .eq("status", OrderConstant.ORDER_STATUS_WAITING)
                .set("status", OrderConstant.ORDER_STATUS_SUCCESS)
                .set("wait_count", 0)
                .update();
        if (!casSuccess) {
            log.error("订单{}处理过了，跳过重复消费", orderNo);
            return;
        }

        evictOrderListCache(order.getUserId());// 清除列表缓存
        evictOrderDetailCache(orderNo);// 清除详情缓存
        evictAuthCache(order.getUserId());

        // 更新列车余票（带上界保护：sold + seatCount <= total）
        boolean updated = trainStockService.update(
                new LambdaUpdateWrapper<TrainStock>()
                        .eq(TrainStock::getTrainId, order.getTrainId())
                        .eq(TrainStock::getTrainDate, order.getTrainDate())
                        .eq(TrainStock::getSeatType, order.getSeatType())
                        .apply("sold + {0} <= total", order.getSeatCount())
                        .setSql("sold = sold + " + order.getSeatCount())
        );
        if (!updated) {
            log.error("订单{}数据库库存扣减失败，sold超过total上限", orderNo);
            throw new RuntimeException("订单" + orderNo + "数据库库存扣减失败");
        }
        evictTrainSearchCache(order.getTrainDate());// 清除列车搜索缓存（余票变化）

        // 将抢票成功时间暂存到 Redis（TTL 15分钟，与支付窗口对齐，供前端倒计时统一计算）
        stringRedisTemplate.opsForValue().set(
                RedisKeyConstant.SUCCESS_TIME_PREFIX + orderNo,
                LocalDateTime.now().toString(),
                15, TimeUnit.MINUTES
        );
        log.info("订单{}抢票成功时间已存入Redis", orderNo);

        // 从排队队列中移除该订单（出队）
        stringRedisTemplate.execute(
                dequeueOrderScript,
                Collections.singletonList(queueKey), // KEYS 参数：排队队列 key
                orderNo// ARGV[1]：订单号
        );
        log.info("订单{}处理成功", orderNo);

        // 设置支付超时key：15分钟后过期触发Redis keyspace通知，自动取消未支付订单
        stringRedisTemplate.opsForValue().set(
                RedisKeyConstant.ORDER_PAY_TIMEOUT_PREFIX + orderNo,
                orderNo,
                OrderConstant.ORDER_PAY_TIMEOUT_MINUTES, TimeUnit.MINUTES
        );
        log.info("订单{}支付超时key已设置，{}分钟后过期触发自动取消", orderNo, OrderConstant.ORDER_PAY_TIMEOUT_MINUTES);
    }

    /**
     * 处理订单失败（MQ 消费者回调，库存不足等场景）
     * <p>流程：CAS 幂等置状态(WAITING→FAILURE) → 清缓存 → 删车票释放座位
     * → 回补 Redis 库存（归还submit时预扣量）→ 出队
     *
     * @param orderId  订单ID
     * @param orderNo  订单号
     * @param queueKey 排队队列 Redis key
     */
    @Transactional(rollbackFor = Exception.class)
    public void processOrderFailure(Long orderId, String orderNo, String queueKey) {
        Order order = query().eq("id", orderId).one();
        if (order == null) {
            return;
        }
        // CAS：仅当排队中时才更新为失败（幂等，防止MQ重复投递）
        boolean casSuccess = update()
                .eq("id", orderId)
                .eq("status", OrderConstant.ORDER_STATUS_WAITING)
                .set("status", OrderConstant.ORDER_STATUS_FAILURE)
                .set("wait_count", 0)
                .update();
        if (!casSuccess) {
            log.info("订单{}已处理过，跳过重复消费", orderNo);
            return;
        }
        evictOrderListCache(order.getUserId());// 清除列表缓存
        evictOrderDetailCache(orderNo);// 清除详情缓存
        evictAuthCache(order.getUserId());
        // 删除票据记录，释放座位占用（允许重新购买）
        orderTicketService.query().eq("order_no", orderNo).list()
                .forEach(ticket -> orderTicketService.removeById(ticket.getId()));

        // Redis 库存回补：订单失败需归还submit时预扣的库存
        String stockKey = RedisKeyConstant.STOCK_KEY_PREFIX
                + order.getTrainNo() + ":"
                + order.getTrainDate() + ":"
                + order.getSeatType();
        stringRedisTemplate.opsForValue().increment(stockKey, order.getSeatCount());
        log.info("订单{}失败，Redis库存已回补{}张", orderNo, order.getSeatCount());

        // 从排队队列中移除该订单（出队）
        stringRedisTemplate.execute(
                dequeueOrderScript,
                Collections.singletonList(queueKey), // KEYS 参数：排队队列 key
                orderNo// ARGV[1]：订单号
        );
        log.info("订单{}处理失败", orderNo);
    }
}
