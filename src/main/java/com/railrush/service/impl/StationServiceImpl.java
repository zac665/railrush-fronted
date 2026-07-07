package com.railrush.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.railrush.common.result.Result;
import com.railrush.mapper.StationMapper;
import com.railrush.pojo.entity.Station;
import com.railrush.pojo.vo.StationVO;
import com.railrush.service.StationService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class StationServiceImpl extends ServiceImpl<StationMapper, Station> implements StationService {

    @Override
    public Result getStations() {
        List<Station> list = query().list();
        List<StationVO> stationVOList = new ArrayList<>();
        for (Station station : list) {
            stationVOList.add(new StationVO(station.getId(), station.getName()));
        }
        return Result.ok(stationVOList);
    }
}
