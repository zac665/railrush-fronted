package com.railrush.Task;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.railrush.common.constant.RedisKeyConstant;
import com.railrush.mapper.TrainMapper;
import com.railrush.mapper.TrainStockMapper;
import com.railrush.pojo.entity.Train;
import com.railrush.pojo.entity.TrainStock;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.sql.Time;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

@Component
@EnableScheduling
@Slf4j
public class TrainStockClearTask {

    @Autowired
    private TrainStockMapper trainStockMapper;
    @Autowired
    private TrainMapper trainMapper;
    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    @Autowired
    private RedissonClient redissonClient;

    /**
     * 每分钟执行一次，将发车前1小时内车次的库存置为售罄（total = sold）
     */
    @Scheduled(fixedRate = 60000)
    public void clearExpireStock() {
        RLock lock = redissonClient.getLock(RedisKeyConstant.STOCK_CLEAR_LOCK);
        boolean isLocked = false;
        try {
            isLocked = lock.tryLock(0, 5, TimeUnit.MINUTES);
            if (!isLocked) {
                log.info("未获取到锁，退出清理过期库存任务");
                return;
            }
            LocalDateTime now = LocalDateTime.now();
            log.info("开始清理过期库存，当前时间：{}", now);
            // 只查询当天的库存记录
            List<TrainStock> stocks = trainStockMapper.selectList(
                    new LambdaQueryWrapper<TrainStock>()
                            .eq(TrainStock::getTrainDate, now.toLocalDate())
            );
            if (stocks == null || stocks.isEmpty()) {
                log.info("无车次库存");
                return;
            }
            log.info("共查询到{}条库存记录", stocks.size());
            boolean hasCleaned = false;
            for (TrainStock stock : stocks) {
                Train train = trainMapper.selectById(stock.getTrainId());
                if (train == null) {
                    log.info("车次{}不存在", stock.getTrainId());
                    continue;
                }
                Time trainStartTime = train.getStartTime();
                // 发车时间 = 库存日期 + 发车时刻
                LocalDateTime startTime = LocalDateTime.of(stock.getTrainDate(), trainStartTime.toLocalTime());
                long hoursBetween = ChronoUnit.HOURS.between(now, startTime);
                log.debug("车次{} 日期{} 发车时间{} 距发车{}小时", train.getTrainNo(), stock.getTrainDate(), startTime, hoursBetween);
                // 距发车不超过1小时
                if (hoursBetween <= 1&& hoursBetween >= 0) {
                    // 将total设为sold，使stock=0（售罄）
                    trainStockMapper.update(null,
                            new LambdaUpdateWrapper<TrainStock>()
                                    .eq(TrainStock::getId, stock.getId())
                                    .setSql("total = sold")
                    );
                    // Redis库存置为0
                    String stockKey = RedisKeyConstant.STOCK_KEY_PREFIX
                            + train.getTrainNo() + ":"
                            + stock.getTrainDate() + ":"
                            + stock.getSeatType();
                    // 删除Redis库存缓存
                    stringRedisTemplate.delete(stockKey);
                    // 删除排队队列缓存
                    String queueKey = RedisKeyConstant.QUEUE_KEY_PREFIX
                            + train.getTrainNo() + ":"
                            + stock.getTrainDate() + ":"
                            + stock.getSeatType();
                    stringRedisTemplate.delete(queueKey);
                    log.info("已清理车次{} 日期{} 座位{}", train.getTrainNo(), stock.getTrainDate(), stock.getSeatType());
                    hasCleaned = true;
                }
            }
            // 仅在有库存被清理时，才删除车次列表缓存
            if (hasCleaned) {
                LocalDate today = now.toLocalDate();
                String pattern = RedisKeyConstant.TRAIN_LIST_CACHE_KEY + "*:" + today;
                Set<String> trainCacheKeys = stringRedisTemplate.keys(pattern);
                if (trainCacheKeys != null && !trainCacheKeys.isEmpty()) {
                    stringRedisTemplate.delete(trainCacheKeys);
                }
            }
        } catch (Exception e) {
            log.error("清理过期库存异常：{}", e.getMessage(), e);
        } finally {
            if (lock != null && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }
}
