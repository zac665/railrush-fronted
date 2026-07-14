package com.railrush.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.railrush.pojo.entity.TrainStock;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface TrainStockMapper extends BaseMapper<TrainStock> {
    void insertUpdate(TrainStock trainStock);
}
