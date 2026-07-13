package com.railrush.config;

import com.railrush.interceptor.JwtInterceptor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Slf4j
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    private final JwtInterceptor jwtInterceptor;

    public WebMvcConfig(JwtInterceptor jwtInterceptor) {
        this.jwtInterceptor = jwtInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        log.info("JwtInterceptor 注册");
        registry.addInterceptor(jwtInterceptor)
                .excludePathPatterns("/auth/login","/auth/register","/auth/verifyCode/**","/stations","/tickets/search","/error")
                .addPathPatterns("/**");
    }
}
