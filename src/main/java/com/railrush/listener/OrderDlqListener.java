package com.railrush.listener;

import com.railrush.common.constant.OrderConstant;
import com.railrush.common.constant.RedisKeyConstant;
import com.railrush.service.impl.OrderServiceImpl;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 订单死信队列监听器
 * 当订单消息在主队列重试耗尽后进入DLQ，由此监听器负责兜底清理：
 * 将订单标记为失败、回补Redis库存、从排队队列移除，
 * 防止订单永远卡在WAITING状态导致后续下单被拒绝和Redis库存泄漏。
 */
@Slf4j
@Component
public class OrderDlqListener {

    @Autowired
    private OrderServiceImpl orderService;

    @RabbitListener(queues = OrderConstant.ORDER_DLQ)
    public void handleDeadLetterOrder(Map<String, Object> message) {
        log.warn("收到订单死信消息，开始兜底处理: {}", message);
        Long orderId = ((Number) message.get("orderId")).longValue();
        String orderNo = (String) message.get("orderNo");
        String queueKey = RedisKeyConstant.QUEUE_KEY_PREFIX
                + message.get("trainNo") + ":"
                + message.get("trainDate").toString() + ":"
                + message.get("seatType");

        try {
            orderService.processOrderFailure(orderId, orderNo, queueKey);
            log.info("订单{}死信兜底处理完成，状态已置为失败，Redis库存已回补", orderNo);
        } catch (Exception e) {
            // DLQ处理失败仅记录日志，不再抛异常（避免DLQ无限重试循环）
            // 后续可通过人工干预或定时任务补偿
            log.error("订单{}死信兜底处理异常，需人工介入", orderNo, e);
        }
    }
}
