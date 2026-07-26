package com.railrush.listener;

import com.railrush.common.constant.OrderConstant;
import com.railrush.common.constant.RedisKeyConstant;
import com.railrush.service.impl.OrderServiceImpl;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
public class OrderQueueListener {

    @Autowired
    private OrderServiceImpl orderService;
    @Autowired
    private RedissonClient redissonClient;

    @RabbitListener(queues = OrderConstant.ORDER_QUEUE)
    public void handleOrderMessage(Map<String, Object> message) {
        log.info("收到 订单message: {}", message);
        Long orderId = ((Number) message.get("orderId")).longValue();
        String orderNo = (String) message.get("orderNo");
        String queueKey = RedisKeyConstant.QUEUE_KEY_PREFIX
                + message.get("trainNo") + ":"
                + message.get("trainDate").toString() + ":"
                + message.get("seatType");

        RLock lock = redissonClient.getLock(RedisKeyConstant.ORDER_PAY_LOCK + orderNo);
        boolean locked = false;
        try {
            locked = lock.tryLock(3, 10, TimeUnit.SECONDS);
            if (!locked) {
                log.warn("订单{}正在处理中，获取锁失败，抛异常触发MQ重试", orderNo);
                throw new RuntimeException("订单" + orderNo + "正在处理中，获取锁失败");
            }
            // Redis 库存已在 submit() 同步扣减，此处直接处理订单成功
            orderService.processOrderSuccess(orderId, orderNo, queueKey);
        } catch (InterruptedException e) {
            log.warn("订单{}获取锁被中断", orderNo, e);
            Thread.currentThread().interrupt();
            throw new RuntimeException("订单处理被中断: " + orderNo, e);
        } finally {
            if (locked && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }
}
