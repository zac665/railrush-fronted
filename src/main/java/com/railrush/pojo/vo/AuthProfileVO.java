package com.railrush.pojo.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class AuthProfileVO implements Serializable {
    private String nickname;
    private String phone;
    private String email;
    private Stats stats;
}
