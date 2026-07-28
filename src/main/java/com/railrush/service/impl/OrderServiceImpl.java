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

@Service
@Slf4j
public class OrderServiceImpl extends ServiceImpl<OrderMapper, Order> implements OrderService {

    @Autowired
    private PassengerService passengerService;
    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    @Autowired
    private TrainService trainService;
    @Autowired
    private TrainStockService trainStockService;
    @Autowired
    private OrderTicketService orderTicketService;
    @Autowired
    private WalletService walletService;
    @Autowired
    private WalletRecordService walletRecordService;
    @Autowired
    private RabbitTemplate rabbitTemplate;
    @Autowired
    private RedissonClient redissonClient;

    private DefaultRedisScript<Long> deductStockScript;// 扣减库存脚本
    private DefaultRedisScript<Long> enqueueOrderScript;// 入队脚本
    private DefaultRedisScript<Long> getQueuePositionScript;// 获取队列位置脚本
    private DefaultRedisScript<Long> dequeueOrderScript;// 出队脚本
    private DefaultRedisScript<Long> validateDeleteTokenScript;// 原子校验并删除提交令牌脚本
    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());// JSON工具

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
     * 确认订单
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
        //获取已被选中的座位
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
     * 提交订单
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

        String stockKey = null;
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
     * 查询订单状态
     */
    @Override
    public Result status(String orderNo) {
        Order order = query().eq("order_no", orderNo).one();
        if (order == null) {
            return Result.fail("订单不存在");
        }
        Integer status = order.getStatus();
        OrderStatusVO orderStatusVO = new OrderStatusVO();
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
     * 获取订单列表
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
     * 获取订单详情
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
     * 获取订单详情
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

        List<OrderTicket> tickets = orderTicketService.query()
                .eq("order_no", orderNo)
                .list();

        orderDetail.setSeatNo(!tickets.isEmpty() ? tickets.get(0).getSeatNo() : null);
        orderDetail.setPayTime(order.getPayTime() != null ?
                order.getPayTime().format(DateTimeFormatter
                        .ofPattern("yyyy-MM-dd HH:mm:ss")) : null);
        orderDetail.setPassengerVOSs(tickets.stream()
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
        // 减去手续费
        BigDecimal refundAmount = orderVO.getTotalAmount().subtract(refundFee);
        orderDetail.setRefundAmount(refundAmount);
        return orderDetail;
    }

    /**
     * 取消订单（超时未支付）
     * 使用 ORDER_PAY_LOCK 与 payOrder 共享同一把锁，保证取消与支付互斥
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
     * 支付订单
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
            //失败直接return，不触发回滚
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

            //更新订单
            order.setStatus(OrderConstant.ORDER_STATUS_PAID);
            order.setPayTime(LocalDateTime.now());
            updateById(order);

            // 保存钱包记录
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
     * 保存选座到order_ticket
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
     * 获取订单VO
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
     * 处理订单成功,数据库更新订单状态和列车余票,并从排队队列中移除订单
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
        evictTrainSearchCache(order.getTrainDate());// 清除列车搜索缓存

        // 将抢票成功时间暂存到 Redis（TTL 15分钟）
        stringRedisTemplate.opsForValue().set(
                RedisKeyConstant.SUCCESS_TIME_PREFIX + orderNo,
                LocalDateTime.now().toString(),
                15, TimeUnit.MINUTES
        );
        log.info("订单{}抢票成功时间已存入Redis", orderNo);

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
     * 处理订单失败,数据库更新订单状态,回补Redis库存,并从排队队列中移除订单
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

        stringRedisTemplate.execute(
                dequeueOrderScript,
                Collections.singletonList(queueKey), // KEYS 参数：排队队列 key
                orderNo// ARGV[1]：订单号
        );
        log.info("订单{}处理失败", orderNo);
    }
}
