package com.railrush.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.railrush.pojo.entity.Order;
import org.apache.ibatis.annotations.Select;

public interface OrderMapper extends BaseMapper<Order> {
    @Select("SELECT * FROM `order` WHERE order_no = #{orderNo}")
    Order selectByOrderNo(String orderNo);
}
