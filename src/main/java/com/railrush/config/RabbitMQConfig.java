package com.railrush.config;

import com.railrush.common.constant.OrderConstant;
import com.railrush.common.constant.RefundConstant;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    @Bean
    public Queue orderQueue(){
        // 声明一个持久化队列
        return new Queue(OrderConstant.ORDER_QUEUE, true);
    }

    @Bean
    public Queue refundQueue(){
        // 声明一个持久化队列
        return new Queue(RefundConstant.REFUND_QUEUE, true);
    }

//    @Bean
//    public DirectExchange orderExchange(){
//        // 声明一个持久化交换机
//        return new DirectExchange(OrderConstant.ORDER_EXCHANGE);
//    }
//
//    @Bean
//    public Binding orderBinding(Queue orderQueue, DirectExchange orderExchange){
//        // 绑定队列和交换机，并指定路由键
//        return BindingBuilder.bind(orderQueue).to(orderExchange).with(OrderConstant.ORDER_ROUTING_KEY);
//    }
}
