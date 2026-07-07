package com.railrush.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.railrush.common.result.Result;
import com.railrush.pojo.entity.Passenger;

public interface PassengerService extends IService<Passenger> {
    Result getPassengers();
}
