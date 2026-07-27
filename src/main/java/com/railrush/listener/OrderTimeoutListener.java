package com.railrush.listener;

import com.railrush.common.constant.RedisKeyConstant;
import com.railrush.common.result.Result;
import com.railrush.service.impl.OrderServiceImpl;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.listener.KeyExpirationEventMessageListener;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.stereotype.Component;

/**
 * 订单支付超时监听器（基于 Redis keyspace 过期事件）
 * 当 railrush:order:pay_timeout:{orderNo} 过期时触发，自动取消未支付订单并返还库存。
 * 复用 cancelOrder() 的 CAS + 分布式锁逻辑：
 * - 若订单仍为 SUCCESS（待支付）→ 取消 + 返还 DB/Redis 库存
 * - 若订单已支付/已取消 → CAS 不命中，安全跳过
 */
@Slf4j
@Component
public class OrderTimeoutListener extends KeyExpirationEventMessageListener {

    @Autowired
    private OrderServiceImpl orderService;

    public OrderTimeoutListener(RedisMessageListenerContainer listenerContainer) {
        super(listenerContainer);
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        String expiredKey = message.toString();
        // 仅处理支付超时key
        if (!expiredKey.startsWith(RedisKeyConstant.ORDER_PAY_TIMEOUT_PREFIX)) {
            return;
        }
        String orderNo = expiredKey.substring(RedisKeyConstant.ORDER_PAY_TIMEOUT_PREFIX.length());
        log.info("订单{}支付超时key过期，开始自动取消", orderNo);

        try {
            Result result = orderService.cancelOrder(orderNo);
            if (result.getCode() == 200) {
                log.info("订单{}支付超时，已自动取消并返还库存", orderNo);
            } else {
                // 订单已支付/已取消/不存在，无需处理
                log.info("订单{}无需超时取消，原因: {}", orderNo, result.getMessage());
            }
        } catch (Exception e) {
            // Redis过期事件不具备重试机制，失败仅记录日志，后续可由定时任务兜底补偿
            log.error("订单{}超时自动取消处理异常，需人工或定时任务补偿", orderNo, e);
        }
    }
}
