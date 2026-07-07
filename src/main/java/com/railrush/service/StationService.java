package com.railrush.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.railrush.common.result.Result;
import com.railrush.pojo.entity.Station;

public interface StationService extends IService<Station> {
    Result getStations();
}
