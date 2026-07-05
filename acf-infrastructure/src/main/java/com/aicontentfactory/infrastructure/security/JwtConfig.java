package com.aicontentfactory.infrastructure.security;

import com.aicontentfactory.infrastructure.config.JwtProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * JWT 工具配置。
 * 从 SecurityConfig 中分离出来，避免 SecurityConfig -> JwtAuthenticationFilter -> JwtUtil -> SecurityConfig 循环依赖。
 * Spring Boot 3.2+ 默认禁止循环引用。
 */
@Configuration
public class JwtConfig {

    @Bean
    public JwtUtil jwtUtil(JwtProperties jwtProperties) {
        return new JwtUtil(jwtProperties.getSecret());
    }
}
