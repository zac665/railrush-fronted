package com.railrush.pojo.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class WalletRecordDTO extends PageQuery implements Serializable {
    private BigDecimal amount;
    private Integer type;
    private String remark;
    private LocalDateTime createdAt;
}
