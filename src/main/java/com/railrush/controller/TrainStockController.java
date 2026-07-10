package com.railrush.controller;

import com.railrush.common.result.Result;
import com.railrush.pojo.dto.TrainStockDTO;
import com.railrush.service.TrainStockService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/trainStock")
@Slf4j
public class TrainStockController {

    @Autowired
    private TrainStockService trainStockService;

    @GetMapping
    public Result getTrainStocks(TrainStockDTO trainStockDTO){
        return trainStockService.getTrainStocks(trainStockDTO);
    }

    @PostMapping
    public Result addStock(@RequestBody TrainStockDTO trainStockDTO){
        return trainStockService.addStock(trainStockDTO);
    }

    @PutMapping("/{id}")
    public Result updateStock(@RequestBody TrainStockDTO trainStockDTO, @PathVariable("id") Long id){
        return trainStockService.updateStock(trainStockDTO, id);
    }

    @DeleteMapping("/{id}")
    public Result deleteStock(@PathVariable("id") Long id){
        return trainStockService.deleteStock(id);
    }
}
