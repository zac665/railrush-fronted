package com.railrush.common.constant;

public class RedisKeyConstant {
    //用户前缀
    public static final String AUTH_PREFIX = "railrush:user:";
    //订单号序列Redis key前缀
    public static final String ORDER_SEQ_PREFIX = "railrush:order:seq:";
    //submitToken在Redis key前缀
    public static final String TOKEN_PREFIX = "railrush:submit:token:";
    // Redis库存key前缀: railrush:stock:{trainId}:{date}:{seatType}
    public static final String STOCK_KEY_PREFIX = "railrush:stock:";
    // Redis排队队列key前缀 (ZSET): railrush:queue:{trainId}:{date}:{seatType}
    public static final String QUEUE_KEY_PREFIX = "railrush:queue:";
    // Redis抢票成功时间key前缀 (暂存，用于倒计时统一计算)
    public static final String SUCCESS_TIME_PREFIX = "railrush:order:success_time:";
    // 订单列表缓存key前缀: railrush:order:list:cache:{userId}:{page}:{size}
    public static final String ORDER_LIST_CACHE_PREFIX = "railrush:order:list:cache:";
    //缓存过期时间
    public static final int LIST_CACHE_EXPIRE_TIME = 60 * 10; // 10 minutes
    //车站缓存过期时间
    public static final int STATION_CACHE_EXPIRE_TIME = 60 * 30; // 30 minutes
    //缓存车站列表
    public static final String STATION_LIST_CACHE_KEY = "railrush:station:list:cache";
    //缓存用户
    public static final String AUTH_CACHE_KEY = "railrush:auth:cache";
    //缓存车次列表
    public static final String TRAIN_LIST_CACHE_KEY = "railrush:train:list:cache";
    //订单取消锁
    public static final String ORDER_CANCEL_LOCK = "railrush:order:cancel:lock";
    //订单支付锁
    public static final String ORDER_PAY_LOCK = "railrush:order:pay:lock";
    //退款锁
    public static final String ORDER_REFUND_LOCK = "railrush:order:refund:lock";
    //钱包充值锁
    public static final String WALLET_RECHARGE_LOCK = "railrush:wallet:recharge:lock";
}
