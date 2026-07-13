package com.railrush.pojo.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class AuthDTO implements Serializable {
    private String phone;
    private String code;
    private String nickname;
    private String email;
    private String verifyCode;
}
