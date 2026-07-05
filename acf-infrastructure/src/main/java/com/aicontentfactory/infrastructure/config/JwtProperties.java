package com.aicontentfactory.infrastructure.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * JWT 配置属性。
 * 从 application.yml 的 jwt 段读取，支持环境变量覆盖。
 */
@Data
@Component
@ConfigurationProperties(prefix = "jwt")
public class JwtProperties {
    /** JWT 签名密钥，生产环境通过 JWT_SECRET 环境变量注入 */
    private String secret = "ai-content-factory-default-secret-key-min-256-bits";
    /** Token 有效期，默认 7 天 = 604800000 毫秒 */
    private Long expirationMs = 604800000L;
}
