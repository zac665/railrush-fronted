package com.railrush.common.constant;

import java.math.BigDecimal;

public class OrderConstant {
    //排队
    public static final Integer ORDER_STATUS_WAITING = 0;
    //成功
    public static final Integer ORDER_STATUS_SUCCESS = 1;
    //失败
    public static final Integer ORDER_STATUS_FAILURE = 2;
    //已支付
    public static final Integer ORDER_STATUS_PAID = 3;
    //已退
    public static final Integer ORDER_STATUS_REFUND = 4;
    //已取消
    public static final Integer ORDER_STATUS_CANCEL = 5;
    //订单号前缀
    public static final String ORDER_NO_PREFIX = "RR";
    //排队中
    public static final String ORDER_STATUS_WAITING_DESC = "排队中";
    //成功
    public static final String ORDER_STATUS_SUCCESS_DESC = "抢票成功";
    //失败
    public static final String ORDER_STATUS_FAILURE_DESC = "抢票失败";
    //已支付
    public static final String ORDER_STATUS_PAID_DESC = "已支付";
    //已退票
    public static final String ORDER_STATUS_REFUND_DESC = "已退票";
    //已取消
    public static final String ORDER_STATUS_CANCEL_DESC = "已取消";
    // RabbitMQ 队列名
    public static final String ORDER_QUEUE = "railrush.order.queue";
    //BigDecimal最大值
    public static final BigDecimal BIGDECIMAL_MAX = BigDecimal.valueOf(999999999999.99);
    //订单死信交换机
    public static final String ORDER_DLX="railrush.order.dix";
    //订单死信队列
    public static final String ORDER_DLQ="railrush.order.dlq";

    // ==================== 支付超时自动取消 ====================
    // 支付超时时间（分钟）
    public static final int ORDER_PAY_TIMEOUT_MINUTES = 15;
}
