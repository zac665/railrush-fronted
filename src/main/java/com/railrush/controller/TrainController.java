package com.railrush.controller;

import com.railrush.common.result.Result;
import com.railrush.service.StationService;
import com.railrush.service.TrainService;
import lombok.AllArgsConstructor;
import lombok.Value;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

@RestController
@RequestMapping("/train")
@Slf4j
public class TrainController {

    @Autowired
    private TrainService trainService;

    @GetMapping
    public Result getTrains(@RequestParam(value="fromStation") String fromStation,
                             @RequestParam(value ="toStation") String toStation,
                             @RequestParam(value ="trainDate") @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate date){
        return trainService.getTrains(fromStation, toStation, date);
    }

    @GetMapping("/trainNos")
    public Result getTrainNos() {
        return trainService.getTrainNos();
    }
}
