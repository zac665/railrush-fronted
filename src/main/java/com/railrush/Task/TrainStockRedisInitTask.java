package com.railrush.Task;

import cn.hutool.core.collection.CollUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.railrush.common.constant.OrderConstant;
import com.railrush.common.constant.RedisKeyConstant;
import com.railrush.pojo.entity.Order;
import com.railrush.pojo.entity.Train;
import com.railrush.pojo.entity.TrainStock;
import com.railrush.service.OrderService;
import com.railrush.service.TrainService;
import com.railrush.service.TrainStockService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.AbstractMap;
import java.util.List;

@Component
@Slf4j
public class TrainStockRedisInitTask {

    @Autowired
    private TrainStockService trainStockService;
    @Autowired
    private TrainService trainService;
    @Autowired
    private OrderService orderService;
    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @EventListener(ApplicationReadyEvent.class)
    public void initRedisStock() {
        log.info("应用启动，预热Redis库存");
        LocalDate today = LocalDate.now();
        LocalDate tomorrow = today.plusDays(1);

        List<TrainStock> stocks = trainStockService.list(new LambdaQueryWrapper<TrainStock>()
                .in(TrainStock::getTrainDate, today, tomorrow));
        if (CollUtil.isEmpty(stocks)) {
            log.info("无数据，无需预热");
            return;
        }

        int count = 0;
        for (TrainStock ts : stocks) {
            Train train = trainService.getById(ts.getTrainId());
            if (train == null) continue;

            String stockKey = RedisKeyConstant.STOCK_KEY_PREFIX
                    + train.getTrainNo() + ":"
                    + ts.getTrainDate() + ":"
                    + ts.getSeatType();

            // 已存在则不覆盖（避免冲掉运行时已扣减的值）
            if (stringRedisTemplate.opsForValue().get(stockKey) != null) {
                continue;
            }

            // 计算在途WAITING订单预留量
            int waitingSeats = orderService.query()
                    .eq("train_id", ts.getTrainId())
                    .eq("train_date", ts.getTrainDate())
                    .eq("seat_type", ts.getSeatType())
                    .eq("status", OrderConstant.ORDER_STATUS_WAITING)
                    .list()
                    .stream()
                    .mapToInt(Order::getSeatCount)
                    .sum();

            int available = Math.max(ts.getStock() - waitingSeats, 0);
            stringRedisTemplate.opsForValue().set(stockKey, String.valueOf(available));
            count++;
        }
        log.info("Redis库存预热完成，初始化{}条记录", count);
    }
}
