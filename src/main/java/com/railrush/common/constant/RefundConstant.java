package com.railrush.common.constant;

import java.math.BigDecimal;

public class RefundConstant {
    //手续费5%
    public static final BigDecimal HAND_FEE = BigDecimal.valueOf(0.05);
    // RabbitMQ 队列名
    public static final String REFUND_QUEUE = "railrush.refund.queue";
    //退票最长时间
    public static final long REFUND_TIMEOUT = 1*24L;
}
