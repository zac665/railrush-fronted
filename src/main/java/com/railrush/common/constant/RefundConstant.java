package com.railrush.common.constant;

import java.math.BigDecimal;

public class RefundConstant {
    //开车前15天以上：免手续费
    public static final BigDecimal HAND_FEE_FREE = BigDecimal.ZERO;
    //开车前48小时~15天：收取票价5%手续费
    public static final BigDecimal HAND_FEE_5 = BigDecimal.valueOf(0.05);
    //开车前24~48小时：收取票价10%手续费
    public static final BigDecimal HAND_FEE_10 = BigDecimal.valueOf(0.10);
    //开车前不足24小时：收取票价20%手续费
    public static final BigDecimal HAND_FEE_20 = BigDecimal.valueOf(0.20);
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
