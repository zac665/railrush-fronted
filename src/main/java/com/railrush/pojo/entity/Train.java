package com.railrush.pojo.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.sql.Time;
import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
@TableName("train")
public class Train implements Serializable {
    private Long id;
    private String trainNo;//车次号
    private Integer fromStationId;//出发站ID
    private Integer toStationId;//到达站ID
    private Time startTime;//发车时间
    private Time arriveTime;//到达时间
    private String duration;//历时
    private Integer distance;//里程(公里)
    private Integer status;//1运行 0停运
    private LocalDateTime createdAt;//创建时间
}
