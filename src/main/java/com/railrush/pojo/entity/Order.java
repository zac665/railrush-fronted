package com.railrush.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.sql.Time;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
@TableName("`order`")
public class Order implements Serializable {
    private Long id;
    private String orderNo;//订单号
    private Long userId;//用户id
    private Long trainId;//车次id
    private String trainNo;//车次号
    private Integer fromStationId;//出发站id
    private Integer toStationId;//到达站id
    private String fromStationName;//出发站名
    private String toStationName;//到达站名
    private LocalDate trainDate;//乘车日期
    private Time startTime;//发车时间
    private Time arriveTime;//到站时间
    private String seatType;//座位类型
    private Integer seatCount;//座位数量
    private BigDecimal totalAmount;//订单总金额
    private Integer status;//订单状态
    private Integer waitCount;//排队人数
    private LocalDateTime createdAt;//创建时间
    private LocalDateTime payTime;//支付时间
}
