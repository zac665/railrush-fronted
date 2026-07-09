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
    private List<String> soldSeats;// 已选中座位
    private List<PassengerVO> passengers;// 乘客信息
    private String submitToken;// 提交订单令牌
    private Integer totalSeats;// 总座位数
}
