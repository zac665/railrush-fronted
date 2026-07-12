package com.railrush.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.railrush.common.constant.RefundConstant;
import com.railrush.common.result.Result;
import com.railrush.mapper.OrderMapper;
import com.railrush.mapper.RefundMapper;
import com.railrush.pojo.dto.RefundDTO;
import com.railrush.pojo.entity.Order;
import com.railrush.pojo.entity.Refund;
import com.railrush.pojo.entity.Train;
import com.railrush.pojo.vo.OrderDetail;
import com.railrush.pojo.vo.RefundVO;
import com.railrush.service.OrderService;
import com.railrush.service.RefundService;
import com.railrush.service.TrainService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Service
@Slf4j
public class RefundServiceImpl extends ServiceImpl<RefundMapper, Refund> implements RefundService {

    @Autowired
    private OrderServiceImpl orderServiceImpl;
    @Autowired
    private OrderMapper orderMapper;
    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Override
    public Result refund(String orderNo, RefundDTO refundDTO) {
        Order order = orderMapper.selectByOrderNo(orderNo);
        if(order == null) return Result.fail("订单不存在");
        Long userId = order.getUserId();
        if(userId==null) return Result.fail("用户未登录");
        Long orderId = order.getId();
        LocalDateTime time=LocalDateTime.of(order.getTrainDate(), order.getStartTime().toLocalTime());
        //不在退票有效时间前
        if(!LocalDateTime.now().isBefore(time.minusHours(RefundConstant.REFUND_TIMEOUT))){
            return Result.fail("退票时间已过");
        }
        Map<String, Object> map = new HashMap<>();
        map.put("orderId", orderId);
        map.put("userId", userId);
        map.put("orderNo", order.getOrderNo());
        OrderDetail orderDetail = orderServiceImpl.getOrderDetail(order);
        map.put("totalAmount", orderDetail.getTotalAmount());
        map.put("refundFee", orderDetail.getRefundFee());
        map.put("refundAmount", orderDetail.getRefundAmount());
        map.put("reason", refundDTO.getReason());
        if(refundDTO.getRemark() != null){
            map.put("remark", refundDTO.getRemark());
        }
        map.put("status", 0);
        map.put("createdAt", LocalDateTime.now());
        //消息队列
        rabbitTemplate.convertAndSend(RefundConstant.REFUND_QUEUE, map);

        return Result.ok();
    }

    @Override
    public Result getRefund(String orderNo) {
        Order order = orderMapper.selectByOrderNo(orderNo);
        if(order == null) return Result.fail("订单不存在");
        Refund refund = query().eq("order_no", orderNo).one();
        if(refund == null){
            return Result.fail("退票记录不存在");
        }

        RefundVO refundVO = new RefundVO();
        BeanUtils.copyProperties(refund, refundVO);
        refundVO.setTrainNo(order.getTrainNo());
        refundVO.setFromStationName(order.getFromStationName());
        refundVO.setToStationName(order.getToStationName());
        refundVO.setTrainDate(order.getTrainDate());
        refundVO.setStartTime(order.getStartTime());

        return Result.ok(refundVO);
    }
}
