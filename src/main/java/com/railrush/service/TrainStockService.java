package com.railrush.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.railrush.common.result.Result;
import com.railrush.pojo.dto.TrainStockDTO;
import com.railrush.pojo.entity.TrainStock;

public interface TrainStockService extends IService<TrainStock> {
    Result getTrainStocks(TrainStockDTO trainStockDTO);

    Result addStock(TrainStockDTO trainStockDTO);

    Result updateStock(TrainStockDTO trainStockDTO, Long id);

    Result deleteStock(Long id);
}
