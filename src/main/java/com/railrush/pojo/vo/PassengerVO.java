package com.railrush.pojo.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class PassengerVO implements Serializable {
    private Long id;
    private String name;
    private String idCard;
    private String phone;
    private String seatNo;
    private BigDecimal ticketPrice;
}
