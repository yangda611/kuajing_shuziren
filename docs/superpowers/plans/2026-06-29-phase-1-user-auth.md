# Phase 1: User Registration, Login & JWT Authentication

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) to implement.

**Goal:** Phone-based registration and login with BCrypt password hashing and JWT token authentication.

**Architecture:** Spring Security + JWT filter. /api/auth/** and /api/health are public, everything else requires authentication. User identity flows through JWT claims → SecurityContext → @AuthenticationPrincipal.

**Tech Stack:** Spring Security, jjwt 0.11.5, BCrypt

## Global Constraints (same as Phase 0)
- `acf-domain` ZERO Spring/MyBatis/Redis imports
- No test/sample/seed data
- Chinese Javadoc on all classes and public methods
- Java 17, Spring Boot 3.2.5
- Com.aicontentfactory package

---

### Task 1: Domain — User entity, PasswordEncoder interface, UserRepository interface

**Files:**
- Create: `acf-domain/src/main/java/com/aicontentfactory/domain/user/model/User.java`
- Create: `acf-domain/src/main/java/com/aicontentfactory/domain/user/service/PasswordEncoder.java`
- Create: `acf-domain/src/main/java/com/aicontentfactory/domain/user/repository/UserRepository.java`
- Test: `acf-domain/src/test/java/com/aicontentfactory/domain/user/model/UserTest.java`

**Interfaces:**
- Produces:
  - `User(Long id, String phone, String passwordHash, String nickname, String avatar, Integer status)`
  - `User.register(String phone, String encodedPassword)` — static factory, status=1
  - `PasswordEncoder` interface: `String encode(String raw)` / `boolean matches(String raw, String encoded)`
  - `UserRepository` interface: `Optional<User> findById(Long id)` / `Optional<User> findByPhone(String phone)` / `User save(User user)` / `boolean existsByPhone(String phone)`

- [ ] **Step 1: Write UserTest.java**

```java
package com.aicontentfactory.domain.user.model;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class UserTest {

    @Test
    void register_shouldCreateActiveUser() {
        User user = User.register("13800138000", "$2a$10$hashedPassword");
        assertThat(user.getPhone()).isEqualTo("13800138000");
        assertThat(user.getPasswordHash()).isEqualTo("$2a$10$hashedPassword");
        assertThat(user.getStatus()).isEqualTo(1);
        assertThat(user.getId()).isNull();
    }
}
```

- [ ] **Step 2: Write User.java**

```java
package com.aicontentfactory.domain.user.model;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 用户聚合根。
 * t_user 表的领域映射，phone 作为唯一业务标识。
 */
@Getter
@AllArgsConstructor
public class User {
    private Long id;
    private String phone;
    private String passwordHash;
    private String nickname;
    private String avatar;
    private Integer status;

    /**
     * 注册新用户。
     * 为什么是静态工厂而不是构造器？——新用户创建时 id 为 null，status 固定为 1，
     * 用工厂方法明确表达"注册"这一业务语义。
     */
    public static User register(String phone, String encodedPassword) {
        return new User(null, phone, encodedPassword, null, null, 1);
    }
}
```

- [ ] **Step 3: Write PasswordEncoder.java (domain interface)**

```java
package com.aicontentfactory.domain.user.service;

/**
 * 密码编码器领域接口。
 * 放在领域层而非基础设施层的原因是：密码比对规则（matches）是核心业务规则，
 * 不能因为"用BCrypt实现"就把接口放到基础设施层。实现类（BCryptPasswordEncoder）在基础设施层。
 */
public interface PasswordEncoder {
    String encode(String rawPassword);
    boolean matches(String rawPassword, String encodedPassword);
}
```

- [ ] **Step 4: Write UserRepository.java (domain interface)**

```java
package com.aicontentfactory.domain.user.repository;

import com.aicontentfactory.domain.user.model.User;

import java.util.Optional;

/**
 * 用户仓储领域接口。
 * 只定义领域层需要的查询语义，不关心底层是 MyBatis/JPA/内存。
 */
public interface UserRepository {

    Optional<User> findById(Long id);

    Optional<User> findByPhone(String phone);

    User save(User user);

    boolean existsByPhone(String phone);
}
```

- [ ] **Step 5: Run test**

```bash
mvn test -pl acf-domain -Dtest=UserTest
```
Expected: PASS

- [ ] **Step 6: Commit**

```bash
git add acf-domain/
git commit -m "feat(phase1): add domain User entity, PasswordEncoder interface, UserRepository interface"
```

---

### Task 2: Infrastructure — JwtUtil

**Files:**
- Create: `acf-infrastructure/src/main/java/com/aicontentfactory/infrastructure/security/JwtUtil.java`
- Test: `acf-infrastructure/src/test/java/com/aicontentfactory/infrastructure/security/JwtUtilTest.java`

**Interfaces:**
- Produces:
  - `JwtUtil(String secret)` — constructor, secret from config
  - `String generate(Long userId, String phone)` — returns JWT string with userId, phone claims, 7-day expiry
  - `Long getUserIdFromToken(String token)` — extract userId claim
  - `boolean validate(String token)` — verify signature and expiry

- [ ] **Step 1: Write JwtUtilTest.java**

```java
package com.aicontentfactory.infrastructure.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import io.jsonwebtoken.ExpiredJwtException;
import static org.assertj.core.api.Assertions.*;

class JwtUtilTest {

    private JwtUtil jwtUtil;

    @BeforeEach
    void setUp() {
        jwtUtil = new JwtUtil("test-secret-key-that-is-at-least-256-bits-long-for-hs256");
    }

    @Test
    void generatedToken_shouldBeValid() {
        String token = jwtUtil.generate(1L, "13800138000");
        assertThat(jwtUtil.validate(token)).isTrue();
    }

    @Test
    void shouldExtractUserId() {
        String token = jwtUtil.generate(42L, "13900139000");
        assertThat(jwtUtil.getUserIdFromToken(token)).isEqualTo(42L);
    }

    @Test
    void shouldExtractPhone() {
        String token = jwtUtil.generate(1L, "13800138000");
        assertThat(jwtUtil.getPhoneFromToken(token)).isEqualTo("13800138000");
    }

    @Test
    void invalidToken_shouldNotValidate() {
        assertThat(jwtUtil.validate("invalid.token.here")).isFalse();
    }

    @Test
    void tokenWithWrongSecret_shouldNotValidate() {
        String token = jwtUtil.generate(1L, "13800138000");
        JwtUtil otherUtil = new JwtUtil("different-secret-key-that-is-also-long-enough-for-hs256");
        assertThat(otherUtil.validate(token)).isFalse();
    }
}
```

- [ ] **Step 2: Run — expect FAIL**

```bash
mvn test -pl acf-infrastructure -Dtest=JwtUtilTest
```

- [ ] **Step 3: Write JwtUtil.java**

```java
package com.aicontentfactory.infrastructure.security;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JWT 工具类。
 * 生成、校验、解析用户认证 Token。
 * 为什么不用 Spring Security 内置的 JwtEncoder？——内置方案与 OAuth2 耦合较深，
 * 本项目只需简单的 userId + phone 嵌入 Token，自建 JwtUtil 更轻量可控。
 */
@Slf4j
public class JwtUtil {

    private final SecretKey key;

    public JwtUtil(String secret) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public String generate(Long userId, String phone) {
        Date now = new Date();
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

    public boolean validate(String token) {
        try {
            Jwts.parserBuilder().setSigningKey(key).build().parseClaimsJws(token);
            return true;
        } catch (JwtException e) {
            log.debug("JWT校验失败: {}", e.getMessage());
            return false;
        }
    }

    public Long getUserIdFromToken(String token) {
        Claims claims = Jwts.parserBuilder().setSigningKey(key).build()
                .parseClaimsJws(token).getBody();
        return claims.get("userId", Long.class);
    }

    public String getPhoneFromToken(String token) {
        Claims claims = Jwts.parserBuilder().setSigningKey(key).build()
                .parseClaimsJws(token).getBody();
        return claims.get("phone", String.class);
    }
}
```

- [ ] **Step 4: Run test**

```bash
mvn test -pl acf-infrastructure -Dtest=JwtUtilTest
```
Expected: 5/5 PASS

- [ ] **Step 5: Commit**

```bash
git add acf-infrastructure/src/main/java/com/aicontentfactory/infrastructure/security/JwtUtil.java acf-infrastructure/src/test/
git commit -m "feat(phase1): add JwtUtil for token generation and validation"
```

---

### Task 3: Infrastructure — UserDO, UserMapper, UserRepositoryImpl, BCryptPasswordEncoder

**Files:**
- Create: `acf-infrastructure/src/main/java/com/aicontentfactory/infrastructure/repository/UserDO.java`
- Create: `acf-infrastructure/src/main/java/com/aicontentfactory/infrastructure/repository/UserMapper.java`
- Create: `acf-infrastructure/src/main/java/com/aicontentfactory/infrastructure/repository/UserRepositoryImpl.java`
- Create: `acf-infrastructure/src/main/java/com/aicontentfactory/infrastructure/security/BCryptPasswordEncoder.java`

- [ ] **Step 1: Write UserDO.java**

```java
package com.aicontentfactory.infrastructure.repository;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("t_user")
public class UserDO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String phone;
    private String passwordHash;
    private String nickname;
    private String avatar;
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    @TableLogic
    private Integer deleted;
}
```

- [ ] **Step 2: Write UserMapper.java**

```java
package com.aicontentfactory.infrastructure.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface UserMapper extends BaseMapper<UserDO> {
}
```

- [ ] **Step 3: Write UserRepositoryImpl.java**

```java
package com.aicontentfactory.infrastructure.repository;

import com.aicontentfactory.domain.user.model.User;
import com.aicontentfactory.domain.user.repository.UserRepository;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class UserRepositoryImpl implements UserRepository {

    private final UserMapper userMapper;

    @Override
    public Optional<User> findById(Long id) {
        UserDO userDO = userMapper.selectById(id);
        return Optional.ofNullable(userDO).map(this::toDomain);
    }

    @Override
    public Optional<User> findByPhone(String phone) {
        UserDO userDO = userMapper.selectOne(
                new LambdaQueryWrapper<UserDO>().eq(UserDO::getPhone, phone));
        return Optional.ofNullable(userDO).map(this::toDomain);
    }

    @Override
    public User save(User user) {
        UserDO userDO = toDO(user);
        if (user.getId() == null) {
            userMapper.insert(userDO);
        } else {
            userMapper.updateById(userDO);
        }
        return toDomain(userDO);
    }

    @Override
    public boolean existsByPhone(String phone) {
        return userMapper.exists(new LambdaQueryWrapper<UserDO>().eq(UserDO::getPhone, phone));
    }

    private User toDomain(UserDO userDO) {
        return new User(userDO.getId(), userDO.getPhone(), userDO.getPasswordHash(),
                userDO.getNickname(), userDO.getAvatar(), userDO.getStatus());
    }

    private UserDO toDO(User user) {
        UserDO userDO = new UserDO();
        userDO.setId(user.getId());
        userDO.setPhone(user.getPhone());
        userDO.setPasswordHash(user.getPasswordHash());
        userDO.setNickname(user.getNickname());
        userDO.setAvatar(user.getAvatar());
        userDO.setStatus(user.getStatus());
        return userDO;
    }
}
```

- [ ] **Step 4: Write BCryptPasswordEncoder.java**

```java
package com.aicontentfactory.infrastructure.security;

import com.aicontentfactory.domain.user.service.PasswordEncoder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class BCryptPasswordEncoderAdapter implements PasswordEncoder {
    private final BCryptPasswordEncoder delegate = new BCryptPasswordEncoder();

    @Override
    public String encode(String rawPassword) {
        return delegate.encode(rawPassword);
    }

    @Override
    public boolean matches(String rawPassword, String encodedPassword) {
        return delegate.matches(rawPassword, encodedPassword);
    }
}
```

- [ ] **Step 5: Verify compile**

```bash
mvn compile
```
Expected: BUILD SUCCESS

- [ ] **Step 6: Commit**

```bash
git add acf-infrastructure/src/main/java/com/aicontentfactory/infrastructure/repository/ acf-infrastructure/src/main/java/com/aicontentfactory/infrastructure/security/BCryptPasswordEncoderAdapter.java
git commit -m "feat(phase1): add UserDO, UserMapper, UserRepositoryImpl, BCryptPasswordEncoder"
```

---

### Task 4: Infrastructure — Spring Security Config + JWT Filter

**Files:**
- Create: `acf-infrastructure/src/main/java/com/aicontentfactory/infrastructure/security/JwtAuthenticationFilter.java`
- Create: `acf-infrastructure/src/main/java/com/aicontentfactory/infrastructure/security/SecurityConfig.java`
- Create: `acf-infrastructure/src/main/java/com/aicontentfactory/infrastructure/config/JwtProperties.java`

- [ ] **Step 1: Write JwtProperties.java**

```java
package com.aicontentfactory.infrastructure.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "jwt")
public class JwtProperties {
    private String secret = "ai-content-factory-default-secret-key-min-256-bits";
    private Long expirationMs = 604800000L; // 7 days
}
```

- [ ] **Step 2: Write JwtAuthenticationFilter.java**

```java
package com.aicontentfactory.infrastructure.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;

@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtUtil jwtUtil;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String token = extractToken(request);
        if (token != null && jwtUtil.validate(token)) {
            Long userId = jwtUtil.getUserIdFromToken(token);
            String phone = jwtUtil.getPhoneFromToken(token);
            UsernamePasswordAuthenticationToken auth =
                    new UsernamePasswordAuthenticationToken(userId, phone, Collections.emptyList());
            SecurityContextHolder.getContext().setAuthentication(auth);
        }
        filterChain.doFilter(request, response);
    }

    private String extractToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (StringUtils.hasText(header) && header.startsWith("Bearer ")) {
            return header.substring(7);
        }
        return null;
    }
}
```

- [ ] **Step 3: Write SecurityConfig.java**

```java
package com.aicontentfactory.infrastructure.security;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/auth/**").permitAll()
                .requestMatchers("/api/health").permitAll()
                .requestMatchers("/swagger-ui/**", "/api-docs/**").permitAll()
                .requestMatchers("/api/test/**").permitAll()
                .anyRequest().authenticated()
            )
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
```

- [ ] **Step 4: Add JwtProperties to SecurityConfig for JwtUtil Bean**

Update SecurityConfig to define JwtUtil as a Bean:

```java
@Bean
public JwtUtil jwtUtil(JwtProperties jwtProperties) {
    return new JwtUtil(jwtProperties.getSecret());
}
```

- [ ] **Step 5: Add JWT config to application-dev.yml**

```yaml
jwt:
  secret: ${JWT_SECRET:dev-secret-key-at-least-256-bits-long-for-development-only}
  expiration-ms: 604800000
```

- [ ] **Step 6: Verify compile**

```bash
mvn compile
```
Expected: BUILD SUCCESS

- [ ] **Step 7: Commit**

```bash
git add acf-infrastructure/
git commit -m "feat(phase1): add Spring Security config with JWT filter"
```

---

### Task 5: Application — UserApplicationService

**Files:**
- Create: `acf-application/src/main/java/com/aicontentfactory/application/user/UserApplicationService.java`
- Create: `acf-application/src/main/java/com/aicontentfactory/application/user/dto/LoginResult.java`

- [ ] **Step 1: Write LoginResult.java**

```java
package com.aicontentfactory.application.user.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class LoginResult {
    private Long userId;
    private String phone;
    private String token;
}
```

- [ ] **Step 2: Write UserApplicationService.java**

```java
package com.aicontentfactory.application.user;

import com.aicontentfactory.application.user.dto.LoginResult;
import com.aicontentfactory.common.exception.BizException;
import com.aicontentfactory.common.exception.ErrorCode;
import com.aicontentfactory.domain.user.model.User;
import com.aicontentfactory.domain.user.repository.UserRepository;
import com.aicontentfactory.domain.user.service.PasswordEncoder;
import com.aicontentfactory.infrastructure.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserApplicationService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    @Transactional
    public LoginResult register(String phone, String rawPassword) {
        if (userRepository.existsByPhone(phone)) {
            throw new BizException(ErrorCode.USER_ALREADY_EXISTS);
        }
        String encoded = passwordEncoder.encode(rawPassword);
        User user = User.register(phone, encoded);
        user = userRepository.save(user);
        String token = jwtUtil.generate(user.getId(), user.getPhone());
        return new LoginResult(user.getId(), user.getPhone(), token);
    }

    public LoginResult login(String phone, String rawPassword) {
        User user = userRepository.findByPhone(phone)
                .orElseThrow(() -> new BizException(ErrorCode.USER_NOT_FOUND));
        if (!passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
            throw new BizException(ErrorCode.USER_NOT_FOUND, "手机号或密码错误");
        }
        String token = jwtUtil.generate(user.getId(), user.getPhone());
        return new LoginResult(user.getId(), user.getPhone(), token);
    }

    public User getMe(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new BizException(ErrorCode.USER_NOT_FOUND));
    }
}
```

- [ ] **Step 3: Verify compile**

```bash
mvn compile
```
Expected: BUILD SUCCESS

- [ ] **Step 4: Commit**

```bash
git add acf-application/
git commit -m "feat(phase1): add UserApplicationService with register, login, getMe"
```

---

### Task 6: Interface — AuthController + DTOs

**Files:**
- Create: `acf-app/src/main/java/com/aicontentfactory/interfaces/user/AuthController.java`
- Create: `acf-app/src/main/java/com/aicontentfactory/interfaces/user/dto/RegisterRequest.java`
- Create: `acf-app/src/main/java/com/aicontentfactory/interfaces/user/dto/LoginRequest.java`
- Create: `acf-app/src/main/java/com/aicontentfactory/interfaces/user/dto/UserVO.java`
- Test: `acf-app/src/test/java/com/aicontentfactory/interfaces/user/AuthControllerTest.java`

- [ ] **Step 1: Write DTOs**

RegisterRequest.java:
```java
package com.aicontentfactory.interfaces.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RegisterRequest {
    @NotBlank(message = "手机号不能为空")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;

    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 32, message = "密码长度6-32位")
    private String password;
}
```

LoginRequest.java:
```java
package com.aicontentfactory.interfaces.user.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class LoginRequest {
    @NotBlank(message = "手机号不能为空")
    private String phone;

    @NotBlank(message = "密码不能为空")
    private String password;
}
```

UserVO.java:
```java
package com.aicontentfactory.interfaces.user.dto;

import com.aicontentfactory.domain.user.model.User;
import lombok.Data;

@Data
public class UserVO {
    private Long id;
    private String phone;
    private String nickname;
    private String avatar;
    private Integer status;

    public static UserVO from(User user) {
        UserVO vo = new UserVO();
        vo.setId(user.getId());
        vo.setPhone(user.getPhone());
        vo.setNickname(user.getNickname());
        vo.setAvatar(user.getAvatar());
        vo.setStatus(user.getStatus());
        return vo;
    }
}
```

- [ ] **Step 2: Write AuthControllerTest.java**

```java
package com.aicontentfactory.interfaces.user;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.aicontentfactory.interfaces.user.dto.LoginRequest;
import com.aicontentfactory.interfaces.user.dto.RegisterRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void register_shouldReturnToken() throws Exception {
        RegisterRequest req = new RegisterRequest();
        req.setPhone("13800138001");
        req.setPassword("123456");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.token").isNotEmpty());
    }

    @Test
    void registerDuplicate_shouldReturnError() throws Exception {
        RegisterRequest req = new RegisterRequest();
        req.setPhone("13800138002");
        req.setPassword("123456");
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(jsonPath("$.code").value(10002));
    }

    @Test
    void login_shouldReturnToken() throws Exception {
        RegisterRequest regReq = new RegisterRequest();
        regReq.setPhone("13800138003");
        regReq.setPassword("123456");
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(regReq)));

        LoginRequest loginReq = new LoginRequest();
        loginReq.setPhone("13800138003");
        loginReq.setPassword("123456");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.token").isNotEmpty());
    }

    @Test
    void loginWrongPassword_shouldReturnError() throws Exception {
        RegisterRequest regReq = new RegisterRequest();
        regReq.setPhone("13800138004");
        regReq.setPassword("correct");
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(regReq)));

        LoginRequest loginReq = new LoginRequest();
        loginReq.setPhone("13800138004");
        loginReq.setPassword("wrong");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(jsonPath("$.code").value(10001));
    }

    @Test
    void me_shouldReturnUserInfo() throws Exception {
        RegisterRequest req = new RegisterRequest();
        req.setPhone("13800138005");
        req.setPassword("123456");
        String response = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andReturn().getResponse().getContentAsString();
        String token = objectMapper.readTree(response).get("data").get("token").asText();

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.phone").value("13800138005"));
    }

    @Test
    void meWithoutToken_shouldReturn401() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
    }
}
```

- [ ] **Step 3: Run — expect FAIL (no controller)**

```bash
mvn test -pl acf-app -Dtest=AuthControllerTest
```

- [ ] **Step 4: Write AuthController.java**

```java
package com.aicontentfactory.interfaces.user;

import com.aicontentfactory.application.user.UserApplicationService;
import com.aicontentfactory.application.user.dto.LoginResult;
import com.aicontentfactory.common.result.Result;
import com.aicontentfactory.domain.user.model.User;
import com.aicontentfactory.interfaces.user.dto.LoginRequest;
import com.aicontentfactory.interfaces.user.dto.RegisterRequest;
import com.aicontentfactory.interfaces.user.dto.UserVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserApplicationService userApplicationService;

    @PostMapping("/register")
    public Result<LoginResult> register(@Valid @RequestBody RegisterRequest request) {
        LoginResult result = userApplicationService.register(request.getPhone(), request.getPassword());
        return Result.ok(result);
    }

    @PostMapping("/login")
    public Result<LoginResult> login(@Valid @RequestBody LoginRequest request) {
        LoginResult result = userApplicationService.login(request.getPhone(), request.getPassword());
        return Result.ok(result);
    }

    @GetMapping("/me")
    public Result<UserVO> me() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Long userId = (Long) auth.getPrincipal();
        User user = userApplicationService.getMe(userId);
        return Result.ok(UserVO.from(user));
    }
}
```

- [ ] **Step 5: Run tests**

```bash
mvn test -pl acf-app -Dtest=AuthControllerTest
```
Expected: 6/6 PASS

- [ ] **Step 6: Commit**

```bash
git add acf-app/src/main/java/com/aicontentfactory/interfaces/user/
git add acf-app/src/test/java/com/aicontentfactory/interfaces/user/
git commit -m "feat(phase1): add AuthController with register, login, me endpoints"
```

---

### Task 7: Integration verification — end-to-end Phase 1

- [ ] **Step 1: Run all tests** (AuthControllerTest needs H2 or test profile with DB exclusion)

Add H2 dependency to application-test.yml or extend exclusions. Actually, the tests need a real DB for register/login flow since we're testing against UserRepository which needs MySQL. Need to add H2 for test profile.

Add to acf-app/pom.xml:
```xml
<dependency>
    <groupId>com.h2database</groupId>
    <artifactId>h2</artifactId>
    <scope>test</scope>
</dependency>
```

Update application-test.yml to use H2:
```yaml
spring:
  autoconfigure:
    exclude: []
  datasource:
    url: jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1
    driver-class-name: org.h2.Driver
  sql:
    init:
      mode: always
      schema-locations: classpath:test-schema.sql
```

Create test-schema.sql with t_user table only.

Then run: `mvn test` — expect all tests pass.

- [ ] **Step 2: Verify all tests**

```bash
mvn test
```
Expected: BUILD SUCCESS, all user auth tests pass

- [ ] **Step 3: Final Phase 1 commit**

```bash
git commit -m "feat(phase1): complete user registration, login, JWT authentication"
```
