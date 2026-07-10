package com.railrush.pojo.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class TrainStockDTO extends PageQuery implements Serializable{
    private String trainNo;
    private LocalDate trainDate;
    private String seatType;
    private BigDecimal price;
    private Integer total;
    private Integer sold;
}
