package com.railrush.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.railrush.common.result.Result;
import com.railrush.common.util.RegexUtils;
import com.railrush.common.util.UserContext;
import com.railrush.mapper.PassengerMapper;
import com.railrush.pojo.dto.PageDTO;
import com.railrush.pojo.dto.PassengerDTO;
import com.railrush.pojo.entity.Passenger;
import com.railrush.pojo.vo.PassengerVO;
import com.railrush.service.PassengerService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
@Slf4j
public class PassengerServiceImpl extends ServiceImpl<PassengerMapper, Passenger> implements PassengerService {
    @Override
    public Result getPassengers(PassengerDTO passengerDTO) {
        Long userId= UserContext.getUserId();
        if(userId == null){
            return Result.fail("用户未登录");
        }
        Page<Passenger> page=passengerDTO.toMPPage();
        Page<Passenger> passengerPage = query().eq("user_id", userId).page(page);
        if(passengerPage.getTotal() == 0){
            return Result.fail("没有乘客信息");
        }
        return Result.ok(PageDTO.of(passengerPage, PassengerVO.class));
    }

    /**
     * 新增乘客
     * @param passengerDTO
     * @return
     */
    @Override
    public Result save(PassengerDTO passengerDTO) {
        String name = passengerDTO.getName();
        String idCard = passengerDTO.getIdCard();
        String phone = passengerDTO.getPhone();
        if(isPassengerInfoValid(name, idCard, phone)!=null){
            return Result.fail(isPassengerInfoValid(name,idCard,phone));
        }
        if(query().eq("id_card", idCard).one()!= null){
            return Result.fail("身份证号不能重复");
        }
        Passenger passenger = new Passenger();
        passenger.setName(name);
        passenger.setPhone(phone);
        passenger.setIdCard(idCard);
        passenger.setUserId(UserContext.getUserId());
        save(passenger);
        PassengerVO passengerVO = new PassengerVO();
        BeanUtils.copyProperties(passenger, passengerVO);
        return Result.ok(passengerVO);
    }

    /**
     * 删除乘客
     * @param id
     * @return
     */

    @Override
    public Result deletePassenger(Long id) {
        Passenger passenger = query().eq("id", id)
                .eq("user_id", UserContext.getUserId())
                .one();
        if (passenger == null) {
            return Result.fail("乘客不存在或无权删除");
        }
        removeById(id);
        return Result.ok();
    }

    @Override
    public Result update(Long id, PassengerDTO passengerDTO) {
        Passenger passenger = query().eq("id", id)
                .eq("user_id", UserContext.getUserId())
                .one();
        if (passenger == null) {
            return Result.fail("乘客不存在或无权修改");
        }
        String name = passengerDTO.getName();
        String idCard = passengerDTO.getIdCard();
        String phone = passengerDTO.getPhone();
        if(isPassengerInfoValid(name, idCard, phone)!=null){
            return Result.fail(isPassengerInfoValid(name,idCard,phone));
        }
        passenger.setName(name);
        passenger.setIdCard(idCard);
        passenger.setPhone(phone);
        updateById(passenger);
        return Result.ok();
    }

    /**
     * 验证乘客信息
     * @param name
     * @param idCard
     * @param phone
     * @return
     */
    public String isPassengerInfoValid(String name, String idCard, String phone) {
        if(name==null||name.isEmpty()){
            return "姓名不能为空";
        }
        if(name.length() < 2 || name.length() > 10){
            return "姓名长度必须在2到10个字符之间";
        }
        if(idCard==null||idCard.isEmpty()){
            return "身份证不能为空";
        }
        if(RegexUtils.isIdCard(idCard)){
            return "身份证格式无效";
        }
        if(phone!=null && !phone.isEmpty()){
            if(RegexUtils.isPhoneInvalid(phone)){
                return "手机号格式无效";
            }
        }
        return null;
    }
}
