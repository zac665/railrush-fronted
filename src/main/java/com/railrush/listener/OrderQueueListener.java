package com.railrush.listener;

import com.railrush.common.constant.OrderConstant;
import com.railrush.common.constant.RedisKeyConstant;
import com.railrush.service.impl.OrderServiceImpl;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.util.Map;

@Slf4j
@Component
public class OrderQueueListener {

    @Autowired
    private OrderServiceImpl orderService;
    @RabbitListener(queues = OrderConstant.ORDER_QUEUE)
    public void handleOrderMessage(Map<String, Object> message) {
        log.info("收到 订单message: {}", message);
        try {
//            Thread.sleep(10000); // 延迟10秒处理，模拟排队等待
            Long orderId = ((Number) message.get("orderId")).longValue();
            String orderNo = (String) message.get("orderNo");
            String queueKey = RedisKeyConstant.QUEUE_KEY_PREFIX
                    + message.get("trainNo") + ":"
                    + message.get("trainDate").toString() + ":"
                    + message.get("seatType");

            // Redis 库存已在 submit() 同步扣减，此处直接处理订单成功
            orderService.processOrderSuccess(orderId, orderNo, queueKey);
        } catch (Exception e) {
            log.error("处理订单消息异常: {}", e.getMessage(), e);
        }
    }
}
