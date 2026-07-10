package com.railrush.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.railrush.common.constant.OrderConstant;
import com.railrush.common.result.Result;
import com.railrush.common.util.UserContext;
import com.railrush.mapper.OrderMapper;
import com.railrush.pojo.dto.OrderConfirmDTO;
import com.railrush.pojo.dto.OrderSubmitDTO;
import com.railrush.pojo.entity.*;
import com.railrush.pojo.vo.*;
import com.railrush.service.*;
import jakarta.annotation.PostConstruct;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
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
    private RefundService refundService;
    @Autowired
    private RabbitTemplate rabbitTemplate;

    private DefaultRedisScript<Long> deductStockScript;// 扣减库存脚本
    private DefaultRedisScript<Long> enqueueOrderScript;// 入队脚本
    private DefaultRedisScript<Long> getQueuePositionScript;// 获取队列位置脚本
    private DefaultRedisScript<Long> dequeueOrderScript;// 出队脚本

    @PostConstruct
    public void init(){
        deductStockScript=new DefaultRedisScript<>();
        deductStockScript.setLocation(new ClassPathResource("lua/deduct_stock.lua"));
        deductStockScript.setResultType(Long.class);
        enqueueOrderScript=new DefaultRedisScript<>();
        enqueueOrderScript.setLocation(new ClassPathResource("lua/enqueue_order.lua"));
        enqueueOrderScript.setResultType(Long.class);
        getQueuePositionScript=new DefaultRedisScript<>();
        getQueuePositionScript.setLocation(new ClassPathResource("lua/get_queue_position.lua"));
        getQueuePositionScript.setResultType(Long.class);
        dequeueOrderScript=new DefaultRedisScript<>();
        dequeueOrderScript.setLocation(new ClassPathResource("lua/dequeue_order.lua"));
        dequeueOrderScript.setResultType(Long.class);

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
                .set(OrderConstant.TOKEN_PREFIX + submitToken, userId.toString(), 10 * 60, TimeUnit.SECONDS); // 10分钟有效期

        // 3. 封装存储已选中座位
        Train t = trainService.query().eq("train_no", orderConfirmDTO.getTrainNo()).one();
        if(t==null){
            return Result.fail("车次不存在");
        }
        List<String> soldSeats=new ArrayList<>();
        //获取已被选中的座位
        List<Long> activeOrderIds=query()
                .eq("train_id", t.getId())
                .eq("train_date", orderConfirmDTO.getTrainDate())
                .eq("seat_type", orderConfirmDTO.getSeatType())
                .in("status", OrderConstant.ORDER_STATUS_WAITING,
                        OrderConstant.ORDER_STATUS_SUCCESS,
                        OrderConstant.ORDER_STATUS_PAID)
                .list()
                .stream().map(o -> o.getId()).collect(Collectors.toList());
        if(!activeOrderIds.isEmpty()){
            soldSeats=orderTicketService.query()
                    .in("order_id", activeOrderIds)
                    .eq("seat_type", orderConfirmDTO.getSeatType())
                    .list()
                    .stream()
                    .map(ot->ot.getSeatNo())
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
    public Result submit(HttpServletRequest request, OrderSubmitDTO orderSubmitDTO) {
        String submitToken = request.getHeader("X-Request-Token");
        Long userId = UserContext.getUserId();
        if (!validateSubmitToken(submitToken, userId)) {
            return Result.fail("提交令牌无效");
        }
        Order order = new Order();
        //生成全局唯一订单号
        String orderNo = generateOrderNo();
        order.setOrderNo(orderNo);
        order.setUserId(userId);
        Train t = trainService.query()
                .eq("train_no", orderSubmitDTO.getTrainNo())
                .one();
        if (t == null) {
            return Result.fail("车次不存在");
        }
        //获取订单信息到order对象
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
        order.setSeatCount(orderSubmitDTO.getPassengerIds().size());
        TrainStock ticket = trainStockService.query()
                .eq("train_id", t.getId())
                .eq("train_date", orderSubmitDTO.getTrainDate())
                .eq("seat_type", orderSubmitDTO.getSeatType())
                .one();
        if (ticket == null) {
            return Result.fail("车次库存不存在");
        }
        order.setTotalAmount(ticket.getPrice()
                .multiply(BigDecimal.valueOf(orderSubmitDTO.getPassengerIds().size())));
        order.setStatus(OrderConstant.ORDER_STATUS_WAITING);
        order.setCreatedAt(LocalDateTime.now());
        //保存订单
        save(order);
        Long orderId = query().eq("order_no", orderNo).one().getId();
        //保存选座到order_ticket
        List<String> selectedSeats = orderSubmitDTO.getSelectedSeats();
        saveOrderTicket(orderSubmitDTO, orderId, selectedSeats, ticket);

        // ==================== Redis 库存和排队队列 Key 构建 ====================
        // 库存 key 格式: railrush:stock:{车次号}:{日期}:{座位类型}
        // 用于 deduct_stock.lua 脚本的原子扣减操作
        String stockKey=OrderConstant.STOCK_KEY_PREFIX//G1101:2026-05-01:1
                +t.getTrainNo()+":"
                +orderSubmitDTO.getTrainDate()+":"
                +orderSubmitDTO.getSeatType();
        // 排队队列 key 格式: railrush:queue:{车次号}:{日期}:{座位类型}
        // 用于 Redis ZSET 有序集合，按提交时间排序维护排队订单
        String queueKey=OrderConstant.QUEUE_KEY_PREFIX
                +t.getTrainNo()+":"
                +orderSubmitDTO.getTrainDate()+":"
                +orderSubmitDTO.getSeatType();
        // 初始化 Redis 库存：如果库存 key 不存在，则将 MySQL 中的剩余库存同步到 Redis
        // 仅首次访问时初始化，后续通过 Lua 脚本原子扣减
        if(stringRedisTemplate.opsForValue().get(stockKey) == null){
            stringRedisTemplate.opsForValue().set(stockKey, String.valueOf(ticket.getStock()));
        }
        // ==================== 执行 Lua 脚本：订单入队 ====================
        // 调用 enqueue_order.lua，将订单号加入 ZSET 排队队列
        // KEYS[1] = queueKey（排队队列 key）
        // ARGV[1] = orderNo（订单号，作为 ZSET 的 member）
        // ARGV[2] = 当前时间戳（作为 ZSET 的 score，越小越靠前）
        /*
        **保证数据一致性，避免脏读。**
        - 先扣库存再入队：确保只有真正抢到库存的订单才进入排队队列
        - waitCount 反映的是"已抢到票且在排队"的真实人数，而非所有提交订单的人数
        - 如果反过来（先入队再扣库存），库存不足时订单已在队列中，waitCount 虚高，用户看到排队中但实际永远抢不到票
        - 并发场景下，多个订单同时查到相同的 waitCount，导致排队序号重复/不准确
        - 如果你已经用 Redis ZSET 做了排队队列（enqueueOrderScript），waitCount 应该直接用 Lua 脚本返回的队列排名，
        - 而不是查数据库。数据库查询在高并发下既慢又不准。
         */
        Long waitCount = stringRedisTemplate.execute(
                enqueueOrderScript,
                Collections.singletonList(queueKey), // KEYS 参数：排队队列 key
                orderNo,                                    // ARGV[1]：订单号
                String.valueOf(System.currentTimeMillis())  // ARGV[2]：当前时间戳（毫秒）
        );
        order.setWaitCount(waitCount!=null?waitCount.intValue():0);
        updateById(order);//数据库更新订单信息

        //发送MQ消息
        Map<String, Object> msg = new HashMap<>();
        msg.put("orderId", orderId);
        msg.put("orderNo", orderNo);
        msg.put("trainNo", t.getTrainNo());
        msg.put("trainDate", orderSubmitDTO.getTrainDate().toString());
        msg.put("seatType", orderSubmitDTO.getSeatType());
        msg.put("seatCount", order.getSeatCount());
        rabbitTemplate.convertAndSend(OrderConstant.ORDER_QUEUE, msg);

        //移除已使用的提交令牌
        removeSubmitToken(submitToken);
        //封装订单提交信息
        OrderSubmitVO orderSubmitVO = new OrderSubmitVO(orderId, orderNo);
        //返回订单提交信息
        return Result.ok(orderSubmitVO);
    }

    /**
     * 保存选座到order_ticket
     */
    private void saveOrderTicket(OrderSubmitDTO orderSubmitDTO, Long orderId, List<String> selectedSeats, TrainStock ticket) {
        for (int i = 0; i < orderSubmitDTO.getPassengerIds().size(); i++) {
            Long passengerId = orderSubmitDTO.getPassengerIds().get(i);
            Passenger p = passengerService.query().eq("id", passengerId).one();
            if(p != null){
                OrderTicket orderTicket = new OrderTicket();
                orderTicket.setOrderId(orderId);
                orderTicket.setPassengerId(passengerId);
                orderTicket.setPassengerName(p.getName());
                orderTicket.setIdCard(p.getIdCard());
                orderTicket.setSeatType(orderSubmitDTO.getSeatType());
                orderTicket.setSeatNo(selectedSeats != null && i < selectedSeats.size() ? selectedSeats.get(i) : "");
                orderTicket.setTicketPrice(ticket.getPrice());
                orderTicket.setCreatedAt(LocalDateTime.now());
                orderTicketService.save(orderTicket);
            }
        }
    }

    /**
     * 查询订单状态
     */
    @Override
    public Result status(String orderId) {
        Order order = query().eq("id", orderId).one();
        if (order == null){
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
            orderStatusVO.setCreateTime(order.getCreatedAt().toString());
        }
        //排队中
        if (status == OrderConstant.ORDER_STATUS_WAITING) {
            String queueKey=OrderConstant.QUEUE_KEY_PREFIX
                    +order.getTrainNo()+":"
                    +order.getTrainDate()+":"
                    +order.getSeatType();
            Long position = stringRedisTemplate.execute(
                    getQueuePositionScript,
                    Collections.singletonList(queueKey), // KEYS 参数：排队队列 key
                    order.getOrderNo()// ARGV[1]：订单号
            );
            //设置排队位置
            orderStatusVO.setWaitCount(position!=null&&position>=0?
                    position.intValue() : 0);
        }
        return Result.ok(orderStatusVO);
    }

    /**
     * 获取订单列表
     */
    @Override
    public Result getOrders() {
        List<Order> orders = query().eq("user_id", UserContext.getUserId()).list();
        if(orders == null || orders.isEmpty()){
            return Result.fail("没有订单");
        }
        List<OrderVO> orderVOS=new ArrayList<>();
        for(Order order:orders){
            OrderVO orderVO = getOrderVO(order);
            orderVOS.add(orderVO);
        }
        return Result.ok(orderVOS);
    }

    /**
     * 获取订单VO
     */
    public OrderVO getOrderVO(Order order) {
        OrderVO orderVO = new OrderVO();
        orderVO.setId(order.getId());
        orderVO.setOrderNo(order.getOrderNo());
        orderVO.setTrainNo(order.getTrainNo());
        orderVO.setRouteText(order.getFromStationName()+
                "->"+ order.getToStationName());
        orderVO.setTrainDate(order.getTrainDate().toString());
        orderVO.setTotalAmount(order.getTotalAmount());
        orderVO.setStatus(order.getStatus());
        orderVO.setStatusText(switch (order.getStatus()){
            case 0 -> "排队中";
            case 1 -> "待支付";
            case 2 -> "失败";
            case 3 -> "已支付";
            case 4 -> "已退票";
            case 5 -> "已取消";
            default -> "未知状态";
        });
        orderVO.setCreateTime(order.getCreatedAt().toString());
        return orderVO;
    }

    /**
     * 获取订单详情
     */
    @Override
    public Result getOrderDetails(Long orderId) {
        Order order = query().eq("id", orderId).one();
        if(order == null){
            return Result.fail("订单不存在");
        }
        OrderVO orderVO = getOrderVO(order);
        OrderDetail orderDetail = new OrderDetail();
        BeanUtils.copyProperties(orderVO, orderDetail);
        orderDetail.setFromStationName(order.getFromStationName());
        orderDetail.setToStationName(order.getToStationName());
        orderDetail.setStartTime(order.getStartTime().toString());
        orderDetail.setArriveTime(order.getArriveTime().toString());
        orderDetail.setSeatType(order.getSeatType());
        OrderTicket firstTicket = orderTicketService.query()
                .eq("order_id", orderId)
                .last("limit 1")
                .one();
        orderDetail.setSeatNo(firstTicket != null ? firstTicket.getSeatNo() : null);
        orderDetail.setPayTime(order.getPayTime() != null ? order.getPayTime().toString() : null);
        orderDetail.setPassengerVOSs(orderTicketService.query()
                .eq("order_id", orderId)
                .list()
                .stream()
                .map(p -> {
                    PassengerVO passengerVO = new PassengerVO();
                    passengerVO.setName(p.getPassengerName());
                    passengerVO.setIdCard(p.getIdCard());
                    OrderTicket ticket = orderTicketService.query()
                            .eq("order_id", orderId)
                            .eq("passenger_id", p.getPassengerId())
                            .one();
                    if (ticket != null) {
                        passengerVO.setSeatNo(ticket.getSeatNo());
                        passengerVO.setTicketPrice(ticket.getTicketPrice());
                    }
                    return passengerVO;
                })
                .collect(Collectors.toList()));
        Refund refund = refundService.query()
                .eq("order_id", orderId)
                .last("limit 1")
                .one();
        if (refund != null) {
            orderDetail.setRefundFee(refund.getRefundFee());
            orderDetail.setRefundAmount(refund.getRefundAmount());
        }
        return Result.ok(orderDetail);
    }

    /**
     * 取消订单（超时未支付）
     */
    @Override
    public Result cancelOrder(Long orderId) {
        Order order = query().eq("id", orderId).one();
        if (order == null) {
            return Result.fail("订单不存在");
        }
        if (order.getStatus() != OrderConstant.ORDER_STATUS_SUCCESS) {
            return Result.fail("该订单状态不可取消");
        }
        order.setStatus(OrderConstant.ORDER_STATUS_CANCEL);
        updateById(order);

        // 1. 数据库库存返还：sold = sold - seatCount
        boolean updated = trainStockService.update(
                new LambdaUpdateWrapper<TrainStock>()
                        .eq(TrainStock::getTrainId, order.getTrainId())
                        .eq(TrainStock::getTrainDate, order.getTrainDate())
                        .eq(TrainStock::getSeatType, order.getSeatType())
                        .setSql("sold = sold - " + order.getSeatCount())
        );
        if (!updated) {
            log.error("订单{}数据库库存返还失败", order.getOrderNo());
        }

        // 2. Redis 库存返还：stockKey 增加 seatCount
        String stockKey = OrderConstant.STOCK_KEY_PREFIX
                + order.getTrainNo() + ":"
                + order.getTrainDate() + ":"
                + order.getSeatType();
        Long newStock = stringRedisTemplate.opsForValue().increment(stockKey, order.getSeatCount());
        log.info("订单{}取消，Redis库存返还{}张，当前库存: {}", order.getOrderNo(), order.getSeatCount(), newStock);

        return Result.ok("订单已取消");
    }

    /**
     * 校验提交令牌是否有效
     * @param token  提交令牌
     * @param userId 当前用户ID
     * @return 是否有效
     */
    private boolean validateSubmitToken(String token, Long userId) {
        if (token == null || userId == null) return false;
        String value = stringRedisTemplate.opsForValue().get(OrderConstant.TOKEN_PREFIX + token);
        if (value == null) {
            return false;
        }
        try {
            Long tokenUserId = Long.valueOf(value.trim());
            return userId.equals(tokenUserId);
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /**
     * 移除已使用的提交令牌
     *
     * @param token 提交令牌
     */
    private void removeSubmitToken(String token) {
        if (token != null) {
            stringRedisTemplate.delete(OrderConstant.TOKEN_PREFIX + token);
        }
    }

    /**
     * 生成全局唯一订单号：RR + yyyyMMdd + 6位序列号
     */
    private String generateOrderNo() {
        String dateStr = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String redisKey = OrderConstant.ORDER_SEQ_PREFIX + dateStr;
        Long seq = stringRedisTemplate.opsForValue().increment(redisKey);
        if (seq == null) {
            seq = 1L;
        }
        return String.format("%s%s%06d", OrderConstant.ORDER_NO_PREFIX, dateStr, seq);
    }

    /**
     * 处理订单成功,数据库更新订单状态和列车余票,并从排队队列中移除订单
     */
    public void processOrderSuccess(Long orderId,String orderNo,String queueKey) {
        Order order = query().eq("id", orderId).one();
        if (order == null){
            log.error("订单{}处理失败，订单不存在", orderNo);
            return;
        }
        order.setStatus(OrderConstant.ORDER_STATUS_SUCCESS);
        order.setWaitCount(0);
        updateById(order);//数据库更新订单信息

        // 更新列车余票
        boolean updated = trainStockService.update(
                new LambdaUpdateWrapper<TrainStock>()
                        .eq(TrainStock::getTrainId, order.getTrainId())
                        .eq(TrainStock::getTrainDate, order.getTrainDate())
                        .eq(TrainStock::getSeatType, order.getSeatType())
                        .setSql("sold = sold + " + order.getSeatCount())
        );
        if (!updated) {
            log.error("订单{}数据库库存扣减失败", orderNo);
            return;
        }

        stringRedisTemplate.execute(
                dequeueOrderScript,
                Collections.singletonList(queueKey), // KEYS 参数：排队队列 key
                orderNo// ARGV[1]：订单号
        );
        log.info("订单{}处理成功",orderNo);
    }

    /**
     * 处理订单失败,数据库更新订单状态,并从排队队列中移除订单
     */
    public void processOrderFailure(Long orderId,String orderNo,String queueKey) {
        Order order = query().eq("id", orderId).one();
        if (order == null){
            return;
        }
        order.setStatus(OrderConstant.ORDER_STATUS_FAILURE);
        order.setWaitCount(0);
        updateById(order);//数据库更新订单信息

        stringRedisTemplate.execute(
                dequeueOrderScript,
                Collections.singletonList(queueKey), // KEYS 参数：排队队列 key
                orderNo// ARGV[1]：订单号
        );
        log.info("订单{}处理失败",orderNo);
    }
}
