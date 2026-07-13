package com.railrush.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.railrush.common.constant.RedisKeyConstant;
import com.railrush.common.result.Result;
import com.railrush.mapper.TrainMapper;
import com.railrush.pojo.entity.Train;
import com.railrush.pojo.entity.Station;
import com.railrush.pojo.entity.TrainStock;
import com.railrush.pojo.vo.TrainStockVO;
import com.railrush.pojo.vo.TrainVO;
import com.railrush.service.StationService;
import com.railrush.service.TrainService;
import com.railrush.service.TrainStockService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Service
@Slf4j
public class TrainServiceImpl extends ServiceImpl<TrainMapper, Train> implements TrainService {

    @Autowired
    private StationService stationService;
    @Autowired
    private TrainStockService trainStockService;
    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    @Autowired
    private final ObjectMapper objectMapper=new ObjectMapper().registerModule(new JavaTimeModule());

    @Override
    public Result getTrains(String fromStation, String toStation, LocalDate date) {
        String cacheKey=RedisKeyConstant.TRAIN_LIST_CACHE_KEY
                + fromStation + ":" + toStation + ":" + date;
        String cache = stringRedisTemplate.opsForValue().get(cacheKey);
        if (cache != null) {
            if(cache.isEmpty()){
                stringRedisTemplate.opsForValue().set(cacheKey, "", RedisKeyConstant.NULL_VALUE_CACHE_EXPIRE_TIME, TimeUnit.SECONDS);
                return Result.fail("缓存暂无符合条件车次");
            }
            try {
                List<TrainVO> trainVOList=objectMapper.readValue(cache, new TypeReference<>(){});
                return Result.ok(trainVOList);
            }catch (Exception e) {
                log.warn("缓存数据反序列化失败, key={}", cacheKey, e);
            }
        }
        Station from = stationService.query().eq("name", fromStation).one();
        Station to = stationService.query().eq("name", toStation).one();
        if (from == null || to == null) {
            return Result.fail("站点不存在");
        }
        int fromStationId = from.getId();
        int toStationId = to.getId();
        //车次列表
        List<Train> trainList = query().eq("from_station_id",
                fromStationId).eq("to_station_id",
                toStationId).list();
        List<TrainVO> trainSearchVOList = new ArrayList<>();
        for(Train train : trainList){
            TrainVO trainVO = new TrainVO();
            BeanUtils.copyProperties(train, trainVO);
            trainVO.setFromStationName(fromStation);
            trainVO.setToStationName(toStation);
            trainVO.setStartTime(train.getStartTime());
            trainVO.setArriveTime(train.getArriveTime());
            Long trainId = train.getId();// 车次ID,用于后续查询车次详情
            // 车次座位信息map
            Map<String, TrainStockVO> trainStockMap = new HashMap<>();
            List<TrainStock> trainStockList = trainStockService.query()
                    .eq("train_id", trainId)
                    .eq("train_date", date).list();
            for(TrainStock trainStock : trainStockList){
                TrainStockVO trainStockVO = new TrainStockVO();
                BeanUtils.copyProperties(trainStock, trainStockVO);
                String seatType = trainStock.getSeatType();
                trainStockMap.put(seatType, trainStockVO);
                trainVO.setSeats(trainStockMap);// 设置车次的座位信息
            }
            trainSearchVOList.add(trainVO);
        }

        try {
            String cacheValue=objectMapper.writeValueAsString(trainSearchVOList);
            int ttl=RedisKeyConstant.LIST_CACHE_EXPIRE_TIME
                    + ThreadLocalRandom.current().nextInt(60*2);
            stringRedisTemplate.opsForValue().set(cacheKey, cacheValue, ttl, TimeUnit.SECONDS);
        }catch (Exception e){
            log.warn("缓存数据序列化失败, key={}", cacheKey, e);
        }

        return Result.ok(trainSearchVOList);
    }

    @Override
    public Result getTrainNos() {
        List<Train> trainList = query().list();
        List<String> trainNos = trainList.stream().map(Train::getTrainNo).collect(Collectors.toList());
        return Result.ok(trainNos);
    }
}
