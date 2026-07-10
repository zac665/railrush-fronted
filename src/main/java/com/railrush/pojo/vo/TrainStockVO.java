package com.railrush.pojo.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class TrainStockVO implements Serializable {
    private Long id;
    private String trainNo;   // 车次编号
    private LocalDate trainDate; // 车次日期
    private String seatType;  // 座位类型
    private BigDecimal price;  // 票价
    private Integer total;     // 总票数
    private Integer sold;      // 已售票数
    private Integer stock;     // 剩余票数

}
