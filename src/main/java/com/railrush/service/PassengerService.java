package com.railrush.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.railrush.common.result.Result;
import com.railrush.pojo.dto.PassengerDTO;
import com.railrush.pojo.entity.Passenger;

public interface PassengerService extends IService<Passenger> {
    Result getPassengers(PassengerDTO passengerDTO);

    Result save(PassengerDTO passengerDTO);

    Result deletePassenger(Long id);

    Result update(Long id, PassengerDTO passengerDTO);
}
