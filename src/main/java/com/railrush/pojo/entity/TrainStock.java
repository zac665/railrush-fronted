package com.railrush.pojo.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static com.baomidou.mybatisplus.annotation.FieldStrategy.NEVER;

@Data
@AllArgsConstructor
@NoArgsConstructor
@TableName("train_stock")
public class TrainStock implements Serializable {
    private Long id;
    private Long trainId;//车次ID
    private LocalDate trainDate;//运行日期
    private String seatType;//座位类型
    private BigDecimal price;//票价
    private Integer total;//总票数
    private Integer sold;//已售数量
    //不参与CRUD，只参与查询
    @TableField(insertStrategy=NEVER, updateStrategy=NEVER)
    private Integer stock;//剩余库存（计算列）
    private LocalDateTime createdAt;//创建时间
}
