package com.railrush.pojo.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class RefundDTO implements Serializable {
    private String reason;//原因
    private String remark;//备注
}
