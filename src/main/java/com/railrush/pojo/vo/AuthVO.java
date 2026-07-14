package com.railrush.pojo.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class AuthVO implements Serializable {
    private String accessToken;
    private String refreshToken;
    private String nickname;
    private String phone;
    private String email;
    private String role;
}
