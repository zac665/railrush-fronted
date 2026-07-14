package com.railrush.Task;

import cn.hutool.core.util.RandomUtil;
import com.railrush.common.constant.RedisKeyConstant;
import com.railrush.common.constant.TrainStockConstant;
import com.railrush.mapper.TrainStockMapper;
import com.railrush.pojo.entity.TrainStock;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RedissonClient;
import org.redisson.api.RLock;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.concurrent.TimeUnit;

@Component
@EnableScheduling
@Slf4j
public class TrainStockInitTask {

    @Autowired
    private TrainStockMapper trainStockMapper;
    @Autowired
    private RedissonClient redissonClient;

    //每天凌晨1点执行，初始化列车库存
    @Scheduled(cron = "0 0 1 * * ?")
    public void initTrainStock() {
        RLock lock = redissonClient.getLock(RedisKeyConstant.STOCK_INIT_LOCK);
        boolean locked;
        try {
            locked = lock.tryLock(0,5, TimeUnit.MINUTES);
            if(!locked){
                return ;
            }
            // 初始化列车库存
            for (int i = 1; i <= TrainStockConstant.TRAIN_COUNT; i++) {
                for (String seatType : new String[]{"FIRST_CLASS", "SECOND_CLASS"}) {
                    TrainStock trainStock = new TrainStock();
                    trainStock.setTrainId((long) i);
                    trainStock.setTrainDate(LocalDate.now().plusDays(TrainStockConstant.TRAIN_PLUS_DAY));
                    trainStock.setSeatType(seatType);
                    trainStock.setPrice(new BigDecimal(RandomUtil.randomDouble(500, 2000)));
                    trainStock.setTotal(100);
                    trainStock.setSold(0);
                    trainStockMapper.insertUpdate(trainStock);
                }
            }

        } catch (DuplicateKeyException e) {
            log.warn("部分车次重复，跳过重复的车次：{}", e.getMessage());
        } catch (Exception e) {
            log.warn("初始化库存异常：{}", e.getMessage());
        } finally {
            if (lock != null && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }
}
