package com.railrush.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.railrush.common.constant.OrderConstant;
import com.railrush.common.result.Result;
import com.railrush.common.util.UserContext;
import com.railrush.mapper.OrderMapper;
import com.railrush.pojo.dto.OrderConfirmDTO;
import com.railrush.pojo.dto.OrderSubmitDTO;
import com.railrush.pojo.entity.Order;
import com.railrush.pojo.entity.Passenger;
import com.railrush.pojo.entity.Train;
import com.railrush.pojo.entity.TrainStock;
import com.railrush.pojo.vo.ConfirmOrderVO;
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

        // 3. 返回确认订单页数据
        return Result.ok(new ConfirmOrderVO(passengerVOs, submitToken));
    }

    @Override
    public Result submit(HttpServletRequest request, OrderSubmitDTO orderSubmitDTO) {
        String submitToken = request.getHeader("X-Request-Token");
        Long userId = UserContext.getUserId();
        if(!validateSubmitToken(submitToken, userId)){
            return Result.fail("提交令牌无效");
        }
        Order order = new Order();
        //生成全局唯一订单号
        String orderNo = generateOrderNo();
        order.setOrderNo(orderNo);
        order.setUserId(userId);
        Train t=trainService.query()
                .eq("train_no", orderSubmitDTO.getTrainNo())
                .one();
        if (t == null){
            return Result.fail("车次不存在");
        }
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
        //TODO 排队人数待实现
        order.setWaitCount(0);
        order.setCreatedAt(LocalDateTime.now());
        //保存订单
        save(order);
        Long orderId = query().eq("order_no", orderNo).one().getId();
        OrderSubmitVO orderSubmitVO = new OrderSubmitVO(orderId, orderNo);
        //移除已使用的提交令牌
        removeSubmitToken(submitToken);
        //返回订单提交信息
        return Result.ok(orderSubmitVO);
    }

    /**
     * 校验提交令牌是否有效
     * @param token 提交令牌
     * @param userId 当前用户ID
     * @return 是否有效
     */
    private boolean validateSubmitToken(String token, Long userId) {
        if (token == null || userId == null) return false;
        String value = stringRedisTemplate.opsForValue().get(OrderConstant.TOKEN_PREFIX + token);
        if (value == null){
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
        String dateStr= LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String redisKey=OrderConstant.ORDER_SEQ_PREFIX + dateStr;
        Long seq=stringRedisTemplate.opsForValue().increment(redisKey);
        if(seq==null){
            seq=1L;
        }
        return String.format("%s%s%06d",OrderConstant.ORDER_NO_PREFIX ,dateStr, seq);
    }
}
