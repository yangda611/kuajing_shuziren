package com.aicontentfactory.infrastructure.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.aicontentfactory.common.exception.ErrorCode;
import com.aicontentfactory.common.result.Result;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.nio.charset.StandardCharsets;

/**
 * Spring Security 安全配置。
 *
 * 核心设计原则：
 *   - 无状态 JWT 认证：不创建 HTTP Session，每个请求携带 Token 独立验证
 *   - 白名单+黑名单模式：注册/登录/健康检查/Swagger 开放，其余需认证
 *   - 统一 JSON 错误响应：401/403 返回标准 Result 格式而非 Spring Security 默认 HTML
 *
 * 为什么不用 Spring Security 默认的 formLogin？
 *   - 本系统是纯 REST API 服务，使用 JSON 通信，不需要":
 *   - 默认 formLogin 会重定向到 /login 页面，对前端不友好
 *   - JWT 认证更适合微服务和前后端分离架构
 *
 * 为什么关闭 CSRF？
 *   - CSRF 攻击依赖 Session Cookie，本系统是无状态的（不创建 Session）
 *   - 纯 API 服务用 Token 认证本身已防御 CSRF
 */
@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    /** JWT 过滤器：在 UsernamePasswordAuthenticationFilter 之前执行 */
    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    /** JSON 序列化工具：用于格式化错误响应 */
    private final ObjectMapper objectMapper;

    /**
     * 配置 Spring Security 过滤链路。
     *
     * 过滤链路：
     *   请求 → JwtAuthenticationFilter（解析 Token，设置 SecurityContext）
     *        → AuthorizationFilter（URL 权限校验）
     *        → Controller
     *
     * 白名单说明（为什么这些路径放开认证）：
     *   /api/auth/register, /api/auth/login  — 注册和登录必须在认证之前
     *   /api/health                          — 健康检查，负载均衡器和监控系统调用
     *   /swagger-ui/**, /api-docs/**         — API 文档，开发调试需要
     *   /api/test/**                         — 测试接口（仅在 dev/test 环境存在）
     *
     * 403 和 401 的区别（为什么用不同的处理器）：
     *   - 401 Unauthorized：未携带有效 Token（未登录/Token过期/Token无效）
     *   - 403 Forbidden：携带了 Token 但权限不足（如普通用户访问 admin 接口）
     *   分开处理让前端能区分"需要重新登录"和"没有权限"
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            // 关闭 CSRF 保护（纯 API 服务，无 Session，无 CSRF 风险）
            .csrf(csrf -> csrf.disable())
            // 无状态会话策略：不创建 Session，不写 Cookie
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            // 异常处理：返回 JSON 格式错误，而非默认的重定向或 HTML
            .exceptionHandling(ex -> ex
                // 401 未认证处理器：Token 无效/过期/缺失
                .authenticationEntryPoint((request, response, authException) -> {
                    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                    Result<Void> result = Result.fail(ErrorCode.UNAUTHORIZED);
                    objectMapper.writeValue(response.getWriter(), result);
                })
                // 403 无权限处理器：Token 有效但角色/权限不足
                .accessDeniedHandler((request, response, accessDeniedException) -> {
                    response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                    Result<Void> result = Result.fail(ErrorCode.FORBIDDEN);
                    objectMapper.writeValue(response.getWriter(), result);
                })
            )
            // URL 权限控制
            .authorizeHttpRequests(auth -> auth
                // 注册和登录 —— 匿名访问
                .requestMatchers("/api/auth/register", "/api/auth/login").permitAll()
                // 健康检查 —— 负载均衡器/K8s probe 调用，无需认证
                .requestMatchers("/api/health").permitAll()
                // Swagger UI 和 API 文档 —— 开发/测试环境需要
                .requestMatchers("/swagger-ui/**", "/api-docs/**").permitAll()
                // 测试接口 —— 仅 dev/test 环境存在，无需认证
                .requestMatchers("/api/test/**").permitAll()
                // Admin APIs require server-side administrator permissions.
                .requestMatchers("/api/admin/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
                // 其余所有接口 —— 需要认证
                .anyRequest().authenticated()
            )
            // 在 UsernamePasswordAuthenticationFilter 之前插入 JWT 过滤器
            // 执行顺序：JwtAuthenticationFilter → UsernamePasswordAuthenticationFilter → ...
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
