package com.railrush.interceptor;

import com.railrush.common.util.JwtUtil;
import com.railrush.common.util.UserContext;
import com.railrush.pojo.entity.User;
import com.railrush.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class RefreshInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;
    private final AuthService authService;

    public RefreshInterceptor(JwtUtil jwtUtil, AuthService authService) {
        this.jwtUtil = jwtUtil;
        this.authService = authService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String token=request.getHeader("Authorization");
        if(token!=null && jwtUtil.isTokenExpiringSoon(token)){
            Long userId= UserContext.getUserId();
            if(userId!=null){
                User user=authService.query().eq("id", userId).one();
                if(user!=null){
                    String newToken= jwtUtil.generateAccessToken(userId, user.getPhone(), user.getRole());
                    response.setHeader("X-New-Token", newToken);
                }
            }
        }
        return true;
    }

}
