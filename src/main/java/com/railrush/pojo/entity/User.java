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
@TableName("user")
public class User implements Serializable {
    private Long id;
    private String phone;//手机号
    private String password;//密码
    private String nickname;//用户名
    private String role;//角色
    private String email;//邮箱
    private LocalDateTime createdAt;//创建时间
    private LocalDateTime updatedAt;//更新时间
}
