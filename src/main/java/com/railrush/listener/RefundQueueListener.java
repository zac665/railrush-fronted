package com.railrush.listener;

import cn.hutool.core.util.StrUtil;
import com.railrush.common.constant.RefundConstant;
import com.railrush.pojo.entity.Order;
import com.railrush.pojo.entity.Refund;
import com.railrush.service.RefundService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

@Component
@Slf4j
public class RefundQueueListener {

    @Autowired
    private RefundService refundService;

    @RabbitListener(queues = RefundConstant.REFUND_QUEUE)
    public void handleRefundMessage(Map<String, Object> message) {
        try {
            Refund refund = new Refund();
            refund.setOrderId(((Number) message.get("orderId")).longValue());
            refund.setUserId(((Number) message.get("userId")).longValue());
            refund.setOrderNo((String) message.get("orderNo"));
            refund.setTotalAmount(new BigDecimal(message.get("totalAmount").toString()));
            refund.setRefundFee(new BigDecimal(message.get("refundFee").toString()));
            refund.setRefundAmount(new BigDecimal(message.get("refundAmount").toString()));
            refund.setReason((String) message.get("reason"));
            if(StrUtil.isNotBlank((String) message.get("remark"))){
                refund.setRemark((String) message.get("remark"));
            }
            refund.setStatus(((Number) message.get("status")).intValue());
            refund.setCreatedAt(LocalDateTime.now());
            refundService.save(refund);
        } catch (Exception e) {
            log.error("处理订单消息异常: {}", e.getMessage(), e);
        }
    }
}
