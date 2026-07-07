package com.railrush.pojo.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDate;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class OrderConfirmDTO implements Serializable {
    private String trainNo;
    private LocalDate trainDate;
    private String fromStation;
    private String toStation;
    private String seatType;
}
