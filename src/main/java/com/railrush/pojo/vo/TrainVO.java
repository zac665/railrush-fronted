package com.railrush.pojo.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.sql.Time;
import java.time.LocalDate;
import java.util.Map;

/**
 * 车次搜索结果 VO
 * 对应接口 GET /tickets/search 响应中的 trains[] 元素
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class TrainVO implements Serializable {
    private Long id;                    // 车次ID
    private String trainNo;             // 车次号，如"G101"
    private Time startTime;           // 发车时间，如"09:00"
    private Time arriveTime;          // 到达时间，如"13:18"
    private String duration;            // 历时
    private String fromStationName;     // 出发站名
    private String toStationName;       // 到达站名
    private Integer distance;           // 里程(公里)
    private Map<String, TrainStockVO> seats; // 座位信息，key为座位类型


}
