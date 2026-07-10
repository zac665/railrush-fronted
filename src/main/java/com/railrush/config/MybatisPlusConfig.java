package com.railrush.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@Slf4j
public class MybatisPlusConfig {
    // 配置Mybatis-Plus
    @Bean//将返回值注册为容器管理的 Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        log.info("Mybatis-Plus 配置成功");
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        //自动将分页参数转换为对应数据库的分页 SQL（如 LIMIT）
        PaginationInnerInterceptor paginationInnerInterceptor = new PaginationInnerInterceptor(DbType.MYSQL);
        paginationInnerInterceptor.setMaxLimit(1000L);//设置分页最大限制
        interceptor.addInnerInterceptor(paginationInnerInterceptor);
        return interceptor;
    }
}
