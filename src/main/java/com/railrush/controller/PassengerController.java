package com.railrush.controller;

import com.railrush.common.result.Result;
import com.railrush.pojo.dto.PassengerDTO;
import com.railrush.service.PassengerService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@RestController
@Slf4j
@RequestMapping("/passengers")
public class PassengerController {

    @Autowired
    private PassengerService passengerService;

    /**
     * 获取乘客
     * @return
     */
    @GetMapping
    public Result getPassengers(PassengerDTO passengerDTO) {
        return passengerService.getPassengers(passengerDTO);
    }

    /**
     * 新增乘客
     * @param passengerDTO
     * @return
     */
    @PostMapping
    public Result save(@RequestBody PassengerDTO passengerDTO) {
        return passengerService.save(passengerDTO);
    }

    /**
     * 删除乘客
     * @param id
     * @return
     */
    @DeleteMapping("/{id}")
    public Result deletePassenger(@PathVariable Long id) {
        return passengerService.deletePassenger(id);
    }

    /**
     * 修改乘客
     * @param passengerDTO
     * @return
     */
    @PutMapping("/{id}")
    public Result update(@PathVariable Long id, @RequestBody PassengerDTO passengerDTO) {
        return passengerService.update(id, passengerDTO);
    }
}
