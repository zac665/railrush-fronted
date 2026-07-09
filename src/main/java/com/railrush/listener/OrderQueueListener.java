package com.railrush.listener;

import com.railrush.common.constant.OrderConstant;
import com.railrush.service.impl.OrderServiceImpl;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.Map;

@Slf4j
@Component
public class OrderQueueListener {

    @Autowired
    private OrderServiceImpl orderService;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    private DefaultRedisScript<Long> deductStockScript;
    @PostConstruct
    public void init() {
        deductStockScript = new DefaultRedisScript<>();
        deductStockScript.setLocation(new ClassPathResource("lua/deduct_stock.lua"));
        deductStockScript.setResultType(Long.class);
    }

    @RabbitListener(queues = OrderConstant.ORDER_QUEUE)
    public void handleOrderMessage(Map<String, Object> message){
        log.info("收到 订单message: {}", message);
        try {
            Long orderId = ((Number) message.get("orderId")).longValue();
            String orderNo = (String) message.get("orderNo");
            String trainNo = (String) message.get("trainNo");
            String date = message.get("trainDate").toString();
            String seatType = (String) message.get("seatType");
            int seatCount = ((Number) message.get("seatCount")).intValue();

            String stockKey = OrderConstant.STOCK_KEY_PREFIX + trainNo + ":" + date + ":" + seatType;
            String queueKey = OrderConstant.QUEUE_KEY_PREFIX + trainNo + ":" + date + ":" + seatType;

            // 扣减库存
            Long result=stringRedisTemplate.execute(
                    deductStockScript,
                    Collections.singletonList(stockKey),
                    String.valueOf(seatCount)
            );
            if(result != null && result ==1){
                // 库存充足，扣减库存
                orderService.processOrderSuccess(orderId, orderNo, queueKey);
            }else{
                orderService.processOrderFailure(orderId, orderNo, queueKey);
            }
        } catch (Exception e) {
            log.error("处理订单消息异常: {}", e.getMessage(), e);
        }
    }
}
