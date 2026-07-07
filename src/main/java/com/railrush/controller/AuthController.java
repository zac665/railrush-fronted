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

    @GetMapping("/profile")
    public Result getAuth(){
        return authService.getAuth();
    }

    @PutMapping("/password")
    public Result changePassword(@RequestBody PasswordDTO passwordDTO){
        return authService.changePassword(passwordDTO);
    }

    @PutMapping("/profile")
    public Result updateAuth(@RequestBody AuthDTO authDTO){
        return authService.updateAuth(authDTO);
    }
}
