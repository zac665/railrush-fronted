package com.railrush.pojo.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.sql.Time;
import java.time.LocalDate;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class RefundVO implements Serializable {
    private String orderNo;
    private String trainNo;
    private String fromStationName;
    private String toStationName;
    private LocalDate trainDate;
    private Time startTime;
    private BigDecimal totalAmount;
    private BigDecimal refundFee;
    private BigDecimal refundAmount;
    private String reason;
    private String remark;
}
