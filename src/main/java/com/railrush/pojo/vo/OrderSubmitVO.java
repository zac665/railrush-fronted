package com.railrush.pojo.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class OrderSubmitVO implements Serializable {
    private Long orderId;
    private String orderNo;
}
