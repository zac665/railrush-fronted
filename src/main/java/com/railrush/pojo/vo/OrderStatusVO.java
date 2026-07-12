package com.railrush.pojo.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class OrderStatusVO implements Serializable {
    private String status;
    private BigDecimal amount;
    private Integer waitCount;
    private String successTime;
}
