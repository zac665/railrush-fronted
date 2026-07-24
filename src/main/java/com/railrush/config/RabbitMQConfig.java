package com.railrush.config;

import com.railrush.common.constant.OrderConstant;
import com.railrush.common.constant.RefundConstant;
import org.springframework.amqp.core.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    @Bean
    public Queue orderQueue(){
        return QueueBuilder.durable(OrderConstant.ORDER_QUEUE)
                .withArgument("x-dead-letter-exchange", OrderConstant.ORDER_DLX)
                .withArgument("x-dead-letter-routing-key", OrderConstant.ORDER_DLQ)
                .build();
    }

    @Bean
    public Queue refundQueue(){
        return QueueBuilder.durable(RefundConstant.REFUND_QUEUE)
                .withArgument("x-dead-letter-exchange", RefundConstant.REFUND_DLX)
                .withArgument("x-dead-letter-routing-key", RefundConstant.REFUND_DLQ)
                .build();
    }

    @Bean
    public DirectExchange orderDlx(){
        return new DirectExchange(OrderConstant.ORDER_DLX, true, false);
    }
    @Bean
    public Queue orderDlq(){
        return QueueBuilder.durable(OrderConstant.ORDER_DLQ).build();
    }
    @Bean
    public Binding orderDlqBinding(){
        return BindingBuilder.bind(orderDlq()).to(orderDlx()).with(OrderConstant.ORDER_DLQ);
    }

    @Bean
    public DirectExchange refundDlx(){
        return new DirectExchange(RefundConstant.REFUND_DLX, true, false);
    }

    @Bean
    public Queue refundDlq(){
        return QueueBuilder.durable(RefundConstant.REFUND_DLQ).build();
    }

    @Bean
    public Binding refundDlqBinding(){
        return BindingBuilder.bind(refundDlq()).to(refundDlx()).with(RefundConstant.REFUND_DLQ);
    }
}
