package com.railrush.pojo.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class OrderVO implements Serializable {
    private Long id;
    private String orderNo;
    private String trainNo;
    private String routeText;//行程
    private String trainDate;
    private BigDecimal totalAmount;
    private Integer status;
    private String statusText;
    private String createTime;
    private String successTime;
}
