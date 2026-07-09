package com.railrush.common.constant;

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
    //submitToken在Redis key前缀
    public static final String TOKEN_PREFIX = "submit:token:";
    //订单号前缀
    public static final String ORDER_NO_PREFIX = "RR";
    //订单号序列Redis key前缀
    public static final String ORDER_SEQ_PREFIX = "order:seq:";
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
    // RabbitMQ 交换机名
    public static final String ORDER_EXCHANGE = "railrush.order.exchange";
    // RabbitMQ 路由键名
    public static final String ORDER_ROUTING_KEY = "order.create";
    // Redis库存key前缀: railrush:stock:{trainId}:{date}:{seatType}
    public static final String STOCK_KEY_PREFIX = "railrush:stock:";
    // Redis排队队列key前缀 (ZSET): railrush:queue:{trainId}:{date}:{seatType}
    public static final String QUEUE_KEY_PREFIX = "railrush:queue:";
}
