package com.railrush.pojo.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
@TableName("order_ticket")
public class OrderTicket implements Serializable {
    private Long id;
    private String orderNo;//订单号
    private String trainNo;//车次号
    private LocalDate trainDate;//乘车日期
    private Long passengerId;//乘车人ID
    private String passengerName;//乘车人姓名
    private String idCard;//身份证号
    private String seatNo;//座位号
    private String seatType;//座位类型
    private BigDecimal ticketPrice;//票价
    private LocalDateTime createdAt;//创建时间
}
