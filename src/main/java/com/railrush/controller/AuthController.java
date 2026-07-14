package com.railrush.controller;

import com.railrush.common.result.Result;
import com.railrush.pojo.dto.AuthDTO;
import com.railrush.pojo.dto.PasswordDTO;
import com.railrush.service.AuthService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
@Slf4j
public class AuthController {

    @Autowired
    private AuthService authService;

    /**
     * 登录
     * @param authDTO
     * @return
     */
    @PostMapping("/login")
    public Result login(@RequestBody AuthDTO authDTO){
        return authService.login(authDTO);
    }

    @PostMapping("/register")
    public Result register(@RequestBody AuthDTO authDTO){
        return authService.register(authDTO);
    }
    /**
     * 获取用户信息
     * @return
     */
    @GetMapping("/profile")
    public Result getAuth(){
        return authService.getAuth();
    }

    /**
     * 修改密码
     * @param passwordDTO
     * @return
     */
    @PutMapping("/password")
    public Result changePassword(@RequestBody PasswordDTO passwordDTO){
        return authService.changePassword(passwordDTO);
    }

    /**
     * 修改用户信息
     * @param authDTO
     * @return
     */
    @PutMapping("/profile")
    public Result updateAuth(@RequestBody AuthDTO authDTO){
        return authService.updateAuth(authDTO);
    }

    /**
     * 发送验证码
     * @return
     */
    @PostMapping("/verifyCode/{phone}")
    public Result sendVerifyCode(@PathVariable String phone){
        return authService.sendVerifyCode(phone);
    }
    /**
     * 刷新accessToken
     * @param refreshToken
     * @return
     */
    @PostMapping("refresh")
    public Result refresh(@RequestParam String refreshToken){
        return authService.refresh(refreshToken);
    }
    /**
     * 登出
     * @return
     */
    @PostMapping("/logout")
    public Result logout(){
        return authService.logout();
    }
}
