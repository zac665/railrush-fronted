package com.railrush.pojo.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * 确认订单页响应 VO
 * 对应接口 GET /orders/confirm 的响应 data
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class ConfirmOrderVO implements Serializable {
    private List<PassengerVO> passengers;
    private String submitToken;
}
