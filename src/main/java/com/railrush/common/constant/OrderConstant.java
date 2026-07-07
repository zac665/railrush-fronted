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
}
