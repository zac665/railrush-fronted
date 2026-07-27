package com.railrush.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

/**
 * Redis 配置类
 * 1. 注册 RedisMessageListenerContainer 以支持 keyspace 过期事件监听
 * 2. 启动时开启 notify-keyspace-events Ex（过期事件通知）
 */
@Slf4j
@Configuration
public class RedisConfig {

    @Bean
    public RedisMessageListenerContainer redisMessageListenerContainer(RedisConnectionFactory connectionFactory) {
        // 启动时设置 Redis 开启过期事件通知（Ex = 过期事件 + keyevent 通道）
        try {
            connectionFactory.getConnection().serverCommands()
                    .setConfig("notify-keyspace-events", "Ex");
            log.info("Redis notify-keyspace-events 已设置为 Ex");
        } catch (Exception e) {
            log.warn("Redis notify-keyspace-events 设置失败，请确认 redis.conf 已配置: notify-keyspace-events Ex", e);
        }

        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connectionFactory);
        return container;
    }
}
