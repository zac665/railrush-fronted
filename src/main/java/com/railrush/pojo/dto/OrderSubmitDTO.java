package com.railrush.pojo.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class OrderSubmitDTO implements Serializable {
    private String trainNo;
    private String fromStation;
    private String toStation;
    private LocalDate trainDate;
    private String seatType;
    private List<Long> passengerIds;
    private List<String> selectedSeats;
}
