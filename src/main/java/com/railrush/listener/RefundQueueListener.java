package com.railrush.listener;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.railrush.common.constant.OrderConstant;
import com.railrush.common.constant.RedisKeyConstant;
import com.railrush.common.constant.RefundConstant;
import com.railrush.common.constant.WalletConstant;
import com.railrush.pojo.entity.Refund;
import com.railrush.pojo.entity.TrainStock;
import com.railrush.pojo.entity.Wallet;
import com.railrush.pojo.entity.WalletRecord;
import com.railrush.service.OrderService;
import com.railrush.service.RefundService;
import com.railrush.service.TrainStockService;
import com.railrush.service.WalletRecordService;
import com.railrush.service.WalletService;
import com.railrush.service.impl.OrderServiceImpl;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Component
@Slf4j
public class RefundQueueListener {

    @Autowired
    private RefundService refundService;
    @Autowired
    private RedissonClient redissonClient;
    @Autowired
    private OrderServiceImpl orderServiceImpl;
    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @RabbitListener(queues = RefundConstant.REFUND_QUEUE)
    public void handleRefundMessage(Map<String, Object> message) {
        String orderNo = (String) message.get("orderNo");
        Long refundId = ((Number) message.get("refundId")).longValue();
        RLock lock = redissonClient.getLock(RedisKeyConstant.ORDER_REFUND_LOCK + orderNo);
        boolean locked = false;
        try {
            locked = lock.tryLock(3, 10, TimeUnit.SECONDS);
            if (!locked) {
                log.warn("退款处理中，获取锁失败，订单{}", orderNo);
                throw new RuntimeException("退款处理中，请稍后重试");
            }
            // 查询已创建的退款记录（状态为处理中）
            Refund refund = refundService.query().eq("order_no", orderNo).one();
            if (refund == null) {
                log.info("订单{}不存在退款记录，无法处理", orderNo);
                return;
            }
            if (refund.getStatus() != null && refund.getStatus() == RefundConstant.REFUND_STATUS_SUCCESS) {
                log.info("订单{}退款已完成，跳过重复处理", orderNo);
                return;
            }

            Long trainId = ((Number) message.get("trainId")).longValue();
            String trainNo = (String) message.get("trainNo");
            LocalDate trainDate = LocalDate.parse((String) message.get("trainDate"));
            String seatType = (String) message.get("seatType");
            int seatCount = ((Number) message.get("seatCount")).intValue();

            // 事务内完成 CAS置success+订单状态+钱包记账+库存返还
            //一步失败整体回滚->Mq可安全重试
            refundService.processRefundTransaction(refund, trainId,trainDate, seatType, seatCount);

            //非事务操作
            Long userId = refund.getUserId();
            //清钱包加用户缓存
            stringRedisTemplate.delete(RedisKeyConstant.WALLET_CACHE_PREFIX+userId);
            stringRedisTemplate.delete(RedisKeyConstant.AUTH_CACHE_KEY + userId);
            //清订单列表缓存
            orderServiceImpl.evictOrderListCache(userId);
            //Redis库存返还
            String stockKey=RedisKeyConstant.STOCK_KEY_PREFIX+trainNo+":"+trainDate+":"+seatType;
            stringRedisTemplate.opsForValue().increment(stockKey, seatCount);
            log.info("订单{}退款成功，返还库存{}张", orderNo, seatCount);
            //清车次搜索缓存
            orderServiceImpl.evictTrainSearchCache(trainDate);
            //清订单成功时间缓存
            stringRedisTemplate.delete(RedisKeyConstant.SUCCESS_TIME_PREFIX+orderNo);

            log.info("订单{}退款成功", orderNo);
        } catch (InterruptedException e) {
            log.warn("退款处理中，获取锁被中断，订单{}", orderNo);
            Thread.currentThread().interrupt();// 恢复中断状态
            throw new RuntimeException("退款处理中，获取锁被中断，请稍后重试");
        } catch (DuplicateKeyException e) {
            log.info("订单{}已存在退款记录，不再重复处理", orderNo);
        } catch (Exception e) {
            throw e;
        } finally {
            if (locked && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }
}
