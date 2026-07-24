package com.railrush.common.constant;

import java.math.BigDecimal;

public class RefundConstant {
    //手续费5%
    public static final BigDecimal HAND_FEE = BigDecimal.valueOf(0.05);
    // RabbitMQ 队列名
    public static final String REFUND_QUEUE = "railrush.refund.queue";
    //退票最长时间
    public static final long REFUND_TIMEOUT = 1*24L;
    // 退票状态：处理中
    public static final int REFUND_STATUS_PROCESSING = 0;
    // 退票状态：已退款
    public static final int REFUND_STATUS_SUCCESS = 1;
    // 退票状态：失败
    public static final int REFUND_STATUS_FAILED = 2;
    //死信交换机
    public static final String REFUND_DLX = "railrush.refund.dlx";
    //死信队列
    public static final String REFUND_DLQ = "railrush.refund.dlq";
}
