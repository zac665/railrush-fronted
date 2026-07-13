package com.railrush.config;

import com.railrush.common.constant.OrderConstant;
import com.railrush.common.constant.RefundConstant;
import org.springframework.amqp.core.Queue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    @Bean
    public Queue orderQueue(){
        return new Queue(OrderConstant.ORDER_QUEUE, true);
    }

    @Bean
    public Queue refundQueue(){
        return new Queue(RefundConstant.REFUND_QUEUE, true);
    }
}
