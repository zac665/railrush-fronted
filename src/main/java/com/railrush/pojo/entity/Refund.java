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
@TableName("refund")
public class Refund implements Serializable {
    private static final long serialVersionUID = 1L;
    private Long id;
    private Long orderId;//订单ID
    private String orderNo;//订单号
    private Long userId;//用户ID
    private BigDecimal totalAmount;//订单总金额
    private BigDecimal refundFee;//退票手续费
    private BigDecimal refundAmount;//实际退款金额
    private String reason;//退票原因
    private String remark;//备注
    private Integer status;//退票状态:0处理中 1已退款 2失败
    private LocalDateTime createdAt;//创建时间
}
