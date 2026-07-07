package com.railrush.pojo.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class TrainStockVO implements Serializable {
    private BigDecimal price;  // 票价
    private Integer stock;     // 剩余票数
    private Integer total;     // 总票数
}
