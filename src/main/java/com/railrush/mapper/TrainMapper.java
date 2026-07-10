package com.railrush.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.railrush.pojo.entity.Train;
import org.apache.ibatis.annotations.Select;

import javax.management.Query;

public interface TrainMapper extends BaseMapper<Train> {
    @Select("SELECT * FROM train WHERE train_no = #{trainNo}")
    Train selectByTrainNo(String trainNo);
}
