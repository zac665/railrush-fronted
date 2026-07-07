package com.railrush.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.railrush.mapper.TrainStockMapper;
import com.railrush.pojo.entity.TrainStock;
import com.railrush.service.TrainStockService;
import org.springframework.stereotype.Service;

@Service
public class TrainStockServiceImpl extends ServiceImpl<TrainStockMapper, TrainStock> implements TrainStockService {
}
