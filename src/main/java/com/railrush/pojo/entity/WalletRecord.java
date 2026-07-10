package com.railrush.pojo.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor

public class WalletRecord implements Serializable {
    private Long id;
    private Long userId;
    private Long walletId;
    private BigDecimal amount;
    private Integer type;//1.充值 2.消费 3.退款
    private Long orderId;
    private String remark;
    private LocalDateTime createdAt;
}
