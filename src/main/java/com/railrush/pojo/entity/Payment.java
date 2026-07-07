package com.railrush.pojo.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
@TableName("payment")
public class Payment implements Serializable {
    private Long id;
    private Long orderId;//订单ID
    private String orderNo;//订单号
    private BigDecimal amount;//支付金额
    private Integer payType;//支付方式:1支付宝 2微信 3银行卡
    private Integer status;//支付状态:0待支付 1已支付 2已退款
    private LocalDateTime payTime;//支付时间
    private LocalDateTime createdAt;//创建时间
}
