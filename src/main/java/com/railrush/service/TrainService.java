package com.railrush.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.railrush.common.result.Result;
import com.railrush.pojo.entity.Train;

import java.time.LocalDate;

public interface TrainService extends IService<Train> {
    Result getTrains(String fromStation, String toStation, LocalDate date);

    Result getTrainNos();
}
