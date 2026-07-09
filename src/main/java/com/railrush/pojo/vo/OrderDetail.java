package com.railrush.pojo.vo;

import com.railrush.pojo.entity.Passenger;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class OrderDetail implements Serializable {
    private Long id;
    private String orderNo;
    private String trainNo;
    private String trainDate;
    private String fromStationName;
    private String toStationName;
    private String startTime;
    private String arriveTime;
    private String seatType;
    private String seatNo;
    private BigDecimal totalAmount;
    private Integer status;
    private String statusText;
    private String createTime;
    private String payTime;
    private List<PassengerVO> passengerVOSs;
    private BigDecimal refundFee;
    private BigDecimal refundAmount;
}
