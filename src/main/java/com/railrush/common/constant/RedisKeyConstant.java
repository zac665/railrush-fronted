package com.railrush.common.constant;

public class RedisKeyConstant {
    //订单号序列Redis key前缀
    public static final String ORDER_SEQ_PREFIX = "railrush:order:seq:";
    //submitToken在Redis key前缀
    public static final String TOKEN_PREFIX = "railrush:submit:token:";
    // Redis库存key前缀: railrush:stock:{trainNo}:{date}:{seatType}
    public static final String STOCK_KEY_PREFIX = "railrush:stock:";
    // Redis排队队列key前缀 (ZSET): railrush:queue:{trainNo}:{date}:{seatType}
    public static final String QUEUE_KEY_PREFIX = "railrush:queue:";
    // Redis抢票成功时间key前缀 (暂存，用于倒计时统一计算)
    public static final String SUCCESS_TIME_PREFIX = "railrush:order:success_time:";
    // 订单列表缓存
    public static final String ORDER_LIST_CACHE_PREFIX = "railrush:order:list:cache:";
    //订单详情缓存
    public static final String ORDER_DETAIL_CACHE_PREFIX = "railrush:order:detail:cache:";
    //乘客列表缓存
    public static final String PASSENGER_LIST_CACHE_PREFIX = "railrush:passenger:list:cache:";
    //钱包缓存
    public static final String WALLET_CACHE_PREFIX = "railrush:wallet:cache:";
    //缓存车站列表
    public static final String STATION_LIST_CACHE_KEY = "railrush:station:list:cache";
    //缓存用户
    public static final String AUTH_CACHE_KEY = "railrush:auth:cache";
    //缓存用户基本信息key前缀（不含密码）: railrush:auth:info:cache:{userId}
    public static final String AUTH_INFO_CACHE_PREFIX = "railrush:auth:info:cache:";
    //缓存车次列表
    public static final String TRAIN_LIST_CACHE_KEY = "railrush:train:list:cache";
    //订单取消分布式锁
    public static final String ORDER_CANCEL_LOCK = "railrush:order:cancel:lock:";
    //订单支付分布式锁
    public static final String ORDER_PAY_LOCK = "railrush:order:pay:lock:";
    //钱包统一分布式锁
    public static final String WALLET_LOCK = "railrush:wallet:lock:";
    //退款处理分布式锁
    public static final String ORDER_REFUND_LOCK="railrush:refund:lock:";
    //乘客新增分布式锁
    public static final String PASSENGER_SAVE_LOCK = "railrush:passenger:save:lock";
    //库存初始化分布式锁
    public static final String STOCK_INIT_LOCK = "railrush:stock:init:lock";
    //库存清除分布式锁
    public static final String STOCK_CLEAR_LOCK = "railrush:stock:clear:lock";
    //缓存过期时间
    public static final int LIST_CACHE_EXPIRE_TIME = 60 * 10; // 10 minutes
    //空值缓存过期时间
    public static final int NULL_VALUE_CACHE_EXPIRE_TIME = 60 * 2; // 2 minutes
    //车站缓存过期时间
    public static final int STATION_CACHE_EXPIRE_TIME = 60 * 30; // 30 minutes
    //用户注册验证码缓存key前缀
    public static final String VERIFY_CODE_KEY = "railrush:auth:register:verifycode:";
    //refreshToken缓存key前缀
    public static final String REFRESH_TOKEN_KEY = "railrush:auth:refresh:";
    // 订单支付超时key前缀（key过期触发自动取消）: railrush:order:pay_timeout:{orderNo}
    public static final String ORDER_PAY_TIMEOUT_PREFIX = "railrush:order:pay_timeout:";
}
