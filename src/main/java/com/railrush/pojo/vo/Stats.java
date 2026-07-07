package com.railrush.pojo.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class Stats implements Serializable {
    private Integer totalSeats;
    private Integer traveled;
    private BigDecimal totalSpent;
}
