package com.railrush.config;

import com.railrush.interceptor.JwtInterceptor;
import com.railrush.interceptor.RefreshInterceptor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Slf4j
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    private final JwtInterceptor jwtInterceptor;
    private final RefreshInterceptor refreshInterceptor;

    public WebMvcConfig(JwtInterceptor jwtInterceptor, RefreshInterceptor refreshInterceptor) {
        this.jwtInterceptor = jwtInterceptor;
        this.refreshInterceptor = refreshInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        log.info("JwtInterceptor 注册");
        registry.addInterceptor(jwtInterceptor)
                .excludePathPatterns("/auth/login",
                        "/auth/register",
                        "/auth/verifyCode/**",
                        "/auth/refresh",
                        "/stations",
                        "/tickets/search",
                        "/error")
                .addPathPatterns("/**");

        log.info("RefreshInterceptor 注册");
        registry.addInterceptor(refreshInterceptor)
                .excludePathPatterns("/auth/login",
                        "/auth/register",
                        "/auth/verifyCode/**",
                        "/auth/refresh",
                        "/auth/logout",
                        "/stations",
                        "/tickets/search",
                        "/error")
                .addPathPatterns("/**");
    }
}
