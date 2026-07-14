package com.railrush.interceptor;

import com.railrush.common.util.JwtUtil;
import com.railrush.common.util.UserContext;
import com.railrush.pojo.entity.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Slf4j
@Component
public class JwtInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;

    public JwtInterceptor(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        log.info("拦截请求: {} {}", request.getMethod(), request.getRequestURI());
        // 跨域预检请求（OPTIONS）直接放行，浏览器会自动再发一次真实请求
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        // 获取请求头中的 token
        String token = request.getHeader("Authorization");
        if (token == null || !jwtUtil.validateToken(token)) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);//401
            return false;
        }
        // 校验 token 类型：业务接口只允许 accessToken，拒绝 refreshToken
        if (!"access".equals(jwtUtil.getTokenType(token))) {
            log.warn("非法token类型: 请求{}使用了refreshToken", request.getRequestURI());
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return false;
        }
        //token合法，解析出用户id存入ThreadLocal
        UserContext.setUserId(jwtUtil.getUserId(token));
        return true;
    }

    /**
     * 请求结束后执行（不管成功还是异常都会执行）
     * 职责：清理 ThreadLocal，防止线程复用时数据残留
     */
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) throws Exception {
        UserContext.removeUserId();
    }
}
