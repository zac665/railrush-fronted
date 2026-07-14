package com.railrush.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.railrush.common.result.Result;
import com.railrush.pojo.dto.AuthDTO;
import com.railrush.pojo.dto.PasswordDTO;
import com.railrush.pojo.entity.User;

public interface AuthService extends IService<User> {
    Result login(AuthDTO authDTO);

    Result getAuth();

    Result changePassword(PasswordDTO passwordDTO);

    Result updateAuth(AuthDTO authDTO);

    Result register(AuthDTO authDTO);

    Result sendVerifyCode(String phone);

    Result refresh(String refreshToken);

    Result logout();
}
