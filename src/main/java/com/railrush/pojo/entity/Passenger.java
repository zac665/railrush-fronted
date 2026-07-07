package com.railrush.pojo.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
@TableName("passenger")
public class Passenger implements Serializable {
    private Long id;
    private Long userId;//用户ID
    private String name;//乘车人姓名
    private String idCard;//身份证号
    private String phone;//手机号
    private LocalDateTime createdAt;//创建时间
}
