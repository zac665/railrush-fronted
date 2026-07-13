package com.railrush.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.railrush.common.constant.RedisKeyConstant;
import com.railrush.common.result.Result;
import com.railrush.mapper.StationMapper;
import com.railrush.pojo.entity.Station;
import com.railrush.pojo.vo.StationVO;
import com.railrush.service.StationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
public class StationServiceImpl extends ServiceImpl<StationMapper, Station> implements StationService {

    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @Override
    public Result getStations() {
        String stationListCacheKey = RedisKeyConstant.STATION_LIST_CACHE_KEY;
        String cacheJson = stringRedisTemplate.opsForValue().get(stationListCacheKey);
        if (cacheJson != null) {
            if(cacheJson.isEmpty()){
                return Result.ok("没有车站信息");
            }
            try{
                List<StationVO> stationVOList=objectMapper.readValue(cacheJson,
                        new TypeReference<>(){});
                return Result.ok(stationVOList);
            }catch (Exception e){
                log.warn("车站列表缓存反序列化失败, key={}", stationListCacheKey,e);
            }
        }
        List<Station> list = query().list();
        List<StationVO> stationVOList = new ArrayList<>();
        for (Station station : list) {
            stationVOList.add(new StationVO(station.getId(), station.getName()));
        }
        try{
            String json=objectMapper.writeValueAsString(stationVOList);
            int ttl=RedisKeyConstant.STATION_CACHE_EXPIRE_TIME
                    + ThreadLocalRandom.current().nextInt(60*2);
            stringRedisTemplate.opsForValue().set(stationListCacheKey, json,
                    ttl, TimeUnit.SECONDS);
        }catch (Exception e){
            log.warn("车站列表缓存序列化失败, key={}", stationListCacheKey,e);
        }
        return Result.ok(stationVOList);
    }
}
