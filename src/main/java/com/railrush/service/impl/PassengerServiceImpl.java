package com.railrush.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.railrush.common.result.Result;
import com.railrush.common.util.UserContext;
import com.railrush.mapper.PassengerMapper;
import com.railrush.pojo.entity.Passenger;
import com.railrush.pojo.vo.PassengerVO;
import com.railrush.service.PassengerService;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class PassengerServiceImpl extends ServiceImpl<PassengerMapper, Passenger> implements PassengerService {
    @Override
    public Result getPassengers() {
        Long userId= UserContext.getUserId();
        if(userId == null){
            return Result.fail("用户未登录");
        }
        List<Passenger> passengers = query().eq("user_id", userId).list();
        List<PassengerVO> passengerVOs = passengers.stream().map(passenger -> {
            PassengerVO passengerVO = new PassengerVO();
            BeanUtils.copyProperties(passenger, passengerVO);
            return passengerVO;
        }).collect(Collectors.toList());
        return Result.ok(passengerVOs);
    }
}
