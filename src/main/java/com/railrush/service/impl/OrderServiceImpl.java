package com.railrush.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.railrush.common.constant.OrderConstant;
import com.railrush.common.result.Result;
import com.railrush.common.util.UserContext;
import com.railrush.mapper.OrderMapper;
import com.railrush.pojo.dto.OrderConfirmDTO;
import com.railrush.pojo.dto.OrderSubmitDTO;
import com.railrush.pojo.entity.*;
import com.railrush.pojo.vo.ConfirmOrderVO;
import com.railrush.pojo.vo.OrderStatusVO;
import com.railrush.pojo.vo.OrderSubmitVO;
import com.railrush.pojo.vo.PassengerVO;
import com.railrush.service.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Service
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
                .in("status", OrderConstant.ORDER_STATUS_SUCCESS,
                        OrderConstant.ORDER_STATUS_WAITING,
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

        // 4. 返回确认订单页数据
        return Result.ok(new ConfirmOrderVO(soldSeats, passengerVOs, submitToken));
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
        int waitCount = query()
                .eq("train_id", t.getId())
                .eq("train_date", orderSubmitDTO.getTrainDate())
                .eq("seat_type", orderSubmitDTO.getSeatType())
                .eq("status", OrderConstant.ORDER_STATUS_WAITING)
                .count().intValue();
        order.setWaitCount(waitCount);
        order.setCreatedAt(LocalDateTime.now());
        //保存订单
        save(order);
        Long orderId = query().eq("order_no", orderNo).one().getId();
        //保存选座到order_ticket
        List<String> selectedSeats = orderSubmitDTO.getSelectedSeats();
        saveOrderTicket(orderSubmitDTO, orderId, selectedSeats, ticket);
        //封装订单提交信息
        OrderSubmitVO orderSubmitVO = new OrderSubmitVO(orderId, orderNo);
        //移除已使用的提交令牌
        removeSubmitToken(submitToken);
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

    @Override
    public Result status(String orderId) {
        Order order = query().eq("id", orderId).one();
        if (order == null){
            return Result.fail("订单不存在");
        }
        Integer status = order.getStatus();
        OrderStatusVO orderStatusVO = new OrderStatusVO();
        orderStatusVO.setStatus(status == OrderConstant.ORDER_STATUS_SUCCESS ? OrderConstant.ORDER_STATUS_SUCCESS_DESC :
                status == OrderConstant.ORDER_STATUS_WAITING ? OrderConstant.ORDER_STATUS_WAITING_DESC :
                        OrderConstant.ORDER_STATUS_FAILURE_DESC);
        if (status == OrderConstant.ORDER_STATUS_SUCCESS) {
            orderStatusVO.setAmount(order.getTotalAmount());
        }
        if (status == OrderConstant.ORDER_STATUS_WAITING) {
            orderStatusVO.setWaitCount(order.getWaitCount());
        }
        return Result.ok(orderStatusVO);
    }

    /**
     * 校验提交令牌是否有效
     *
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
     * 生成订单号：RR + yyyyMMdd + 6位序列号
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
     * 生成座位号
     */
    private String generateSeatNo(String seatType, int number) {
        String prefix = switch (seatType) {
            case "BUSINESS_CLASS" -> "A";
            case "FIRST_CLASS" -> "C";
            default -> "D";
        };
        return prefix + String.format("%03d", number);
    }
}
