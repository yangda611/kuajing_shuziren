package com.aicontentfactory.infrastructure.security;

import com.aicontentfactory.domain.user.service.TokenProvider;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JWT 工具类 —— 生成、校验、解析用户认证 Token。
 *
 * 技术选型：使用 jjwt 库（io.jsonwebtoken），而非 Spring Security 内置的 JwtEncoder。
 * 为什么不用 Spring Security 内置方案？
 *   - 内置的 JwtEncoder/JwtDecoder 与 OAuth2 Resource Server 深度耦合
 *   - 本系统只需要简单的 userId + phone 嵌入 Token，不需要 OAuth2 全套
 *   - jjwt 库更轻量，API 更直观，减少 Spring Security 的配置复杂度
 *
 * Token 结构（payload）：
 *   sub: userId（字符串形式）
 *   claim: userId (Long), phone (String)
 *   iat: 签发时间
 *   exp: 过期时间（签发时间 + 7 天）
 *
 * 为什么 Token 中嵌入 phone？
 *   - 前端可直接解析 Token 显示手机号（脱敏），无需额外请求 /api/user/me
 *   - 注意：phone 不是敏感信息（已在前端页面展示），不构成安全隐患
 *
 * 为什么实现 TokenProvider 接口？
 *   - domain 层定义接口，infrastructure 层实现 —— DDD 分层依赖倒置
 *   - 测试环境可用 MockTokenProvider 替换，不依赖真实 JWT
 */
@Slf4j
public class JwtUtil implements TokenProvider {

    /** HMAC-SHA256 签名密钥，从 application.yml jwt.secret 构建 */
    private final SecretKey key;

    /**
     * 构造 JWT 工具实例。
     * 为什么 secret 在构造时传入而非从 application.yml 直接读取？
     *   - 这个类在 @Configuration 中手动 new 出来的，不是 Spring 管理的 Bean
     *   - 如果做成 @Component，无法在创建时注入动态的 secret 值
     *
     * @param secret 密钥字符串（至少 256 bits = 32 字节）
     */
    public JwtUtil(String secret) {
        // 使用 HMAC-SHA256 算法构建密钥
        // 如果 secret.length() < 32 bytes，jjwt 会抛 IllegalArgumentException
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 签发 JWT Token。
     *
     * @param userId 用户 ID（存入 sub 和 claim）
     * @param phone 手机号（存入 claim）
     * @return 签发的 JWT 字符串（三段式：header.payload.signature）
     */
    public String generate(Long userId, String phone) {
        Date now = new Date();
        // 过期时间：now + 7 天
        // 为什么在方法内硬编码 7 天而非复用配置？
        //   - generate() 只负责签发，配置管理由 Spring 在构造时处理
        //   - 如果过期时间需要可配置，应该通过构造参数传入
        Date expiry = new Date(now.getTime() + 7 * 24 * 60 * 60 * 1000L);
        return Jwts.builder()
                .setSubject(String.valueOf(userId))
                .claim("userId", userId)
                .claim("phone", phone)
                .setIssuedAt(now)
                .setExpiration(expiry)
                .signWith(key)
                .compact();
    }

    /**
     * 校验 JWT Token 有效性。
     *
     * 校验内容：
     *   - 签名是否正确（是否被篡改）
     *   - 是否过期
     *   - 格式是否合法
     *
     * 为什么不校验 userId 是否仍然存在于数据库？
     *   - 那需要在每次请求时查询数据库，与"无状态"设计相悖
     *   - 如果用户被禁用/删除，旧 Token 在 7 天内仍然有效
     *   - 这是设计权衡：性能 > 即时性。如需即时失效，后续可引入 Redis Token 黑名单
     *
     * @param token JWT 字符串
     * @return true 有效，false 无效（签名错误/过期/格式非法）
     */
    public boolean validate(String token) {
        try {
            Jwts.parserBuilder().setSigningKey(key).build().parseClaimsJws(token);
            return true;
        } catch (JwtException e) {
            // 日志用 DEBUG 级别 —— 生产环境 Token 过期是正常现象，不需要 WARN
            log.debug("JWT校验失败: {}", e.getMessage());
            return false;
        }
    }

    /**
     * 从 Token 中提取 userId。
     *
     * 注意：调用此方法前应先调用 validate() 确保 Token 有效。
     * 如果 Token 无效，parseClaimsJws 会抛 JwtException（调用方需自行处理）。
     *
     * @param token JWT 字符串
     * @return userId
     */
    public Long getUserIdFromToken(String token) {
        Claims claims = Jwts.parserBuilder().setSigningKey(key).build()
                .parseClaimsJws(token).getBody();
        return claims.get("userId", Long.class);
    }

    /**
     * 从 Token 中提取 phone。
     *
     * @param token JWT 字符串
     * @return phone 字符串
     */
    public String getPhoneFromToken(String token) {
        Claims claims = Jwts.parserBuilder().setSigningKey(key).build()
                .parseClaimsJws(token).getBody();
        return claims.get("phone", String.class);
    }
}
