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
    private OrderService orderService;
    @Autowired
    private WalletService walletService;
    @Autowired
    private WalletRecordService walletRecordService;
    @Autowired
    private RedissonClient redissonClient;
    @Autowired
    private OrderServiceImpl orderServiceImpl;
    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    @Autowired
    private TrainStockService trainStockService;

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
            // 更新订单状态为已退票
            orderService.update()
                    .eq("order_no", orderNo)
                    .set("status", OrderConstant.ORDER_STATUS_REFUND)
                    .update();
            orderServiceImpl.evictOrderListCache(refund.getUserId());

            // 1. 先更新用户钱包余额（钱包操作更易失败，先做以便异常时库存未变动，MQ重试可整体重试）
            Long userId = refund.getUserId();
            Wallet wallet = walletService.query().eq("user_id", userId).one();
            if (wallet != null) {
                wallet.setBalance(wallet.getBalance().add(refund.getRefundAmount()));
                walletService.updateById(wallet);
                stringRedisTemplate.delete(RedisKeyConstant.WALLET_CACHE_PREFIX + userId);
                stringRedisTemplate.delete(RedisKeyConstant.AUTH_CACHE_KEY + userId);
                // 保存钱包记录
                WalletRecord walletRecord = new WalletRecord();
                walletRecord.setUserId(userId);
                walletRecord.setWalletId(wallet.getId());
                walletRecord.setAmount(refund.getRefundAmount());
                walletRecord.setType(WalletConstant.WALLET_RECORD_REFUND);
                walletRecord.setOrderId(refund.getOrderId());
                walletRecord.setRemark("退票退款:" + orderNo);
                walletRecord.setCreatedAt(LocalDateTime.now());
                walletRecordService.save(walletRecord);
            }

            // 2. 返还库存（钱包成功后再返还，避免钱包失败但库存已还的不一致问题）
            Long trainId = ((Number) message.get("trainId")).longValue();
            String trainNo = (String) message.get("trainNo");
            LocalDate trainDate = LocalDate.parse((String) message.get("trainDate"));
            String seatType = (String) message.get("seatType");
            int seatCount = ((Number) message.get("seatCount")).intValue();

            // 2.1 数据库库存返还：sold = sold - seatCount
            boolean updated = trainStockService.update(
                    new LambdaUpdateWrapper<TrainStock>()
                            .eq(TrainStock::getTrainId, trainId)
                            .eq(TrainStock::getTrainDate, trainDate)
                            .eq(TrainStock::getSeatType, seatType)
                            .setSql("sold = sold - " + seatCount)
            );
            if (!updated) {
                log.error("退票{}数据库库存返还失败", orderNo);
            }

            // 2.2 Redis库存返还：stockKey 增加 seatCount
            String stockKey = RedisKeyConstant.STOCK_KEY_PREFIX + trainNo + ":" + trainDate + ":" + seatType;
            Long newStock = stringRedisTemplate.opsForValue().increment(stockKey, seatCount);
            log.info("退票{}Redis库存返还{}张，当前库存: {}", orderNo, seatCount, newStock);

            // 2.3 清除车次搜索列表缓存
            orderServiceImpl.evictTrainSearchCache(trainDate);
            // 2.4 清除订单成功时间缓存
            stringRedisTemplate.delete(RedisKeyConstant.SUCCESS_TIME_PREFIX + orderNo);

            // 退款成功，更新退款记录状态为已退款
            refundService.update()
                    .eq("id", refund.getId())
                    .set("status", RefundConstant.REFUND_STATUS_SUCCESS)
                    .update();
            log.info("订单{}退款成功", orderNo);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();// 恢复中断状态
            log.warn("退款处理中，获取锁被中断，订单{}", orderNo);
            refundService.update()
                    .eq("id", refundId)
                    .set("status", RefundConstant.REFUND_STATUS_FAILED)
                    .update();
            throw new RuntimeException("退款处理中，获取锁被中断，请稍后重试");
        } catch (DuplicateKeyException e) {
            log.info("订单{}已存在退款记录，不再重复处理", orderNo);
        } catch (Exception e) {
            log.error("处理订单退款消息异常: orderNo={}:{}", orderNo, e.getMessage(), e);
            refundService.update()
                    .eq("id", refundId)
                    .set("status", RefundConstant.REFUND_STATUS_FAILED)
                    .update();
            throw e;
        } finally {
            if (locked && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }
}
