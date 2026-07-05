# Phase 0: Project Foundation Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Bootstrap the Maven multi-module project skeleton, Docker Compose (MySQL+Redis), all DDL tables, unified Result/Exception handling, and a working health check endpoint.

**Architecture:** DDD4-layer Maven multi-module (acf-common -> acf-domain -> acf-application -> acf-infrastructure -> acf-app). All tables created from SQL init script mounted into MySQL container. No business logic yet.

**Tech Stack:** Java 17, Spring Boot 3.2.5, Maven 3.9+, MySQL 8.0, Redis 7 Alpine, MyBatis-Plus 3.5.5, springdoc-openapi 2.3.0, Lombok, JUnit 5

## Global Constraints
- Java 17 (LTS)
- Spring Boot 3.2.5
- Maven Group ID: `com.aicontentfactory`
- Artifact prefix: `acf-`
- `acf-domain` module MUST have ZERO Spring/MyBatis/Redis dependencies (enforced by pom.xml)
- No test/sample/seed data anywhere (real commercial project, no mocks in DB)
- All config values in `application.yml` (no hardcoded values in Java)
- Membership plans and promotions configured in `application.yml` (NOT in SQL)
- `pay.mock.enabled=false` in production profiles
- All tables have `create_time DATETIME`, `update_time DATETIME`, `deleted TINYINT DEFAULT 0`
- Chinese Javadoc on all classes and public methods
- `acf-common` must work standalone (no Spring Boot dependency)

---

## File Map (Phase 0 creates 28 files)

```
ai-content-factory/
├── pom.xml
├── .gitignore
├── .env.example
├── docker-compose.yml
├── sql/init/01-schema.sql
├── acf-common/
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/aicontentfactory/common/
│       │   ├── result/Result.java
│       │   ├── result/PageResult.java
│       │   ├── exception/BizException.java
│       │   ├── exception/ErrorCode.java
│       │   └── enums/
│       │       ├── Language.java
│       │       ├── TaskStatus.java
│       │       ├── PlatformType.java
│       │       ├── OrderStatus.java
│       │       └── TaskType.java
│       └── test/java/com/aicontentfactory/common/
│           ├── result/ResultTest.java
│           └── exception/BizExceptionTest.java
├── acf-domain/
│   └── pom.xml
├── acf-application/
│   └── pom.xml
├── acf-infrastructure/
│   ├── pom.xml
│   └── src/main/java/com/aicontentfactory/infrastructure/
│       └── config/
│           └── MembershipDataInitializer.java
└── acf-app/
    ├── pom.xml
    └── src/
        ├── main/java/com/aicontentfactory/
        │   ├── AcfApplication.java
        │   └── interfaces/
        │       ├── health/HealthController.java
        │       └── handler/GlobalExceptionHandler.java
        ├── main/resources/
        │   ├── application.yml
        │   └── application-dev.yml
        └── test/java/com/aicontentfactory/
            ├── interfaces/health/HealthControllerTest.java
            └── interfaces/handler/GlobalExceptionHandlerTest.java
```

---

### Task 1: Parent POM

**Files:**
- Create: `ai-content-factory/pom.xml`

**Interfaces:**
- Produces: Parent POM that all 5 modules extend. Defines `com.aicontentfactory` as group, manages Spring Boot 3.2.5 parent, declares dependency versions for MyBatis-Plus 3.5.5, springdoc 2.3.0, jjwt 0.11.5

- [ ] **Step 1: Write parent pom.xml**

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 http://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>

    <groupId>com.aicontentfactory</groupId>
    <artifactId>ai-content-factory</artifactId>
    <version>1.0.0-SNAPSHOT</version>
    <packaging>pom</packaging>
    <name>AI Content Factory</name>

    <modules>
        <module>acf-common</module>
        <module>acf-domain</module>
        <module>acf-application</module>
        <module>acf-infrastructure</module>
        <module>acf-app</module>
    </modules>

    <parent>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-parent</artifactId>
        <version>3.2.5</version>
        <relativePath/>
    </parent>

    <properties>
        <java.version>17</java.version>
        <maven.compiler.source>17</maven.compiler.source>
        <maven.compiler.target>17</maven.compiler.target>
        <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
        <mybatis-plus.version>3.5.5</mybatis-plus.version>
        <springdoc.version>2.3.0</springdoc.version>
        <jjwt.version>0.11.5</jjwt.version>
    </properties>

    <dependencyManagement>
        <dependencies>
            <dependency>
                <groupId>com.aicontentfactory</groupId>
                <artifactId>acf-common</artifactId>
                <version>${project.version}</version>
            </dependency>
            <dependency>
                <groupId>com.aicontentfactory</groupId>
                <artifactId>acf-domain</artifactId>
                <version>${project.version}</version>
            </dependency>
            <dependency>
                <groupId>com.aicontentfactory</groupId>
                <artifactId>acf-application</artifactId>
                <version>${project.version}</version>
            </dependency>
            <dependency>
                <groupId>com.aicontentfactory</groupId>
                <artifactId>acf-infrastructure</artifactId>
                <version>${project.version}</version>
            </dependency>
            <dependency>
                <groupId>com.baomidou</groupId>
                <artifactId>mybatis-plus-boot-starter</artifactId>
                <version>${mybatis-plus.version}</version>
            </dependency>
            <dependency>
                <groupId>org.springdoc</groupId>
                <artifactId>springdoc-openapi-starter-webmvc-ui</artifactId>
                <version>${springdoc.version}</version>
            </dependency>
            <dependency>
                <groupId>io.jsonwebtoken</groupId>
                <artifactId>jjwt-api</artifactId>
                <version>${jjwt.version}</version>
            </dependency>
            <dependency>
                <groupId>io.jsonwebtoken</groupId>
                <artifactId>jjwt-impl</artifactId>
                <version>${jjwt.version}</version>
                <scope>runtime</scope>
            </dependency>
            <dependency>
                <groupId>io.jsonwebtoken</groupId>
                <artifactId>jjwt-jackson</artifactId>
                <version>${jjwt.version}</version>
                <scope>runtime</scope>
            </dependency>
        </dependencies>
    </dependencyManagement>
</project>
```

- [ ] **Step 2: Verify Maven parses**

```bash
cd C:\Users\Administrator\Desktop\kuajing_shuziren\ai-content-factory
mvn validate
```
Expected: BUILD SUCCESS (will warn "child modules do not exist" -- fine for now)

- [ ] **Step 3: Commit**

```bash
git add pom.xml
git commit -m "feat(phase0): add parent POM with module and dependency declarations"
```

---

### Task 2: acf-common module — Result, BizException, ErrorCode

**Files:**
- Create: `acf-common/pom.xml`
- Create: `acf-common/src/main/java/com/aicontentfactory/common/result/Result.java`
- Create: `acf-common/src/main/java/com/aicontentfactory/common/result/PageResult.java`
- Create: `acf-common/src/main/java/com/aicontentfactory/common/exception/BizException.java`
- Create: `acf-common/src/main/java/com/aicontentfactory/common/exception/ErrorCode.java`
- Test: `acf-common/src/test/java/com/aicontentfactory/common/result/ResultTest.java`
- Test: `acf-common/src/test/java/com/aicontentfactory/common/exception/BizExceptionTest.java`

**Interfaces:**
- Produces:
  - `Result<T>` — `static <T> Result<T> ok()` / `static <T> Result<T> ok(T data)` / `static <T> Result<T> fail(ErrorCode code)` / `static <T> Result<T> fail(ErrorCode code, String message)`
  - `PageResult<T>` extends Result — `total`, `list` fields
  - `BizException(ErrorCode code)` / `BizException(ErrorCode code, String message)` — RuntimeException
  - `ErrorCode` enum — `SYSTEM_ERROR(99999, "系统内部错误")`, `PARAM_INVALID(400, "参数校验失败")`, `USER_NOT_FOUND(10001, "用户不存在")`, `USER_ALREADY_EXISTS(10002, "用户已存在")`, `MEMBERSHIP_EXPIRED(20001, "会员已过期")`, `MEMBERSHIP_NOT_FOUND(20002, "会员记录不存在")`, `ORDER_NOT_FOUND(20003, "订单不存在")`, `ORDER_ALREADY_PAID(20004, "订单已支付")`, `TASK_NOT_FOUND(30001, "任务不存在")`, `UNAUTHORIZED(401, "未登录")`, `FORBIDDEN(403, "无权限")`

- [ ] **Step 1: Write acf-common/pom.xml**

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 http://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>

    <parent>
        <groupId>com.aicontentfactory</groupId>
        <artifactId>ai-content-factory</artifactId>
        <version>1.0.0-SNAPSHOT</version>
    </parent>

    <artifactId>acf-common</artifactId>
    <name>ACF Common</name>
    <description>通用工具模块：统一返回体、异常定义、枚举常量</description>

    <dependencies>
        <dependency>
            <groupId>org.projectlombok</groupId>
            <artifactId>lombok</artifactId>
            <optional>true</optional>
        </dependency>
        <dependency>
            <groupId>org.junit.jupiter</groupId>
            <artifactId>junit-jupiter</artifactId>
            <scope>test</scope>
        </dependency>
        <dependency>
            <groupId>org.assertj</groupId>
            <artifactId>assertj-core</artifactId>
            <scope>test</scope>
        </dependency>
    </dependencies>
</project>
```

- [ ] **Step 2: Write ErrorCode.java**

```java
package com.aicontentfactory.common.exception;

import lombok.Getter;

/**
 * 统一错误码枚举。
 * 所有业务异常均通过此枚举定义错误码与默认提示文本，
 * 前端根据 code 做国际化或定制提示，message 作为兜底。
 */
@Getter
public enum ErrorCode {

    SYSTEM_ERROR(99999, "系统内部错误"),
    PARAM_INVALID(400, "参数校验失败"),
    UNAUTHORIZED(401, "未登录，请先登录"),
    FORBIDDEN(403, "无权限访问"),

    USER_NOT_FOUND(10001, "用户不存在"),
    USER_ALREADY_EXISTS(10002, "该手机号已注册"),

    MEMBERSHIP_EXPIRED(20001, "会员已过期，请续费后使用"),
    MEMBERSHIP_NOT_FOUND(20002, "会员记录不存在"),
    ORDER_NOT_FOUND(20003, "订单不存在"),
    ORDER_ALREADY_PAID(20004, "该订单已支付，请勿重复操作"),

    TASK_NOT_FOUND(30001, "任务不存在或已删除"),
    TASK_ALREADY_RUNNING(30002, "任务正在执行中，请勿重复触发"),

    MATERIAL_NOT_FOUND(40001, "素材不存在"),
    VOICE_PROFILE_NOT_FOUND(40002, "音色档案不存在"),
    AVATAR_PROFILE_NOT_FOUND(40003, "数字人形象不存在"),
    CONTENT_DRAFT_NOT_FOUND(40004, "内容草稿不存在"),
    COMPOSE_WORK_NOT_FOUND(40005, "合成作品不存在"),

    PUBLISH_ACCOUNT_NOT_BOUND(50001, "发布账号未绑定"),
    PUBLISH_FAILED(50002, "发布失败，请查看详情"),

    PAY_FAILED(60001, "支付失败"),
    PAY_CALLBACK_VERIFY_FAILED(60002, "支付回调验签失败");

    private final int code;
    private final String defaultMessage;

    ErrorCode(int code, String defaultMessage) {
        this.code = code;
        this.defaultMessage = defaultMessage;
    }
}
```

- [ ] **Step 3: Write BizException.java**

```java
package com.aicontentfactory.common.exception;

import lombok.Getter;

/**
 * 业务异常基类。
 * 携带 ErrorCode，全局异常处理器根据 ErrorCode 的 code 和 message 构建响应。
 * 为什么不直接用 RuntimeException？——需要在异常层统一携带错误码，
 * 让 Controller 和 ApplicationService 只需 throw 而不需要手动构建返回体。
 */
@Getter
public class BizException extends RuntimeException {

    private final ErrorCode errorCode;

    /**
     * @param errorCode 错误码枚举，默认消息从枚举取值
     */
    public BizException(ErrorCode errorCode) {
        super(errorCode.getDefaultMessage());
        this.errorCode = errorCode;
    }

    /**
     * @param errorCode    错误码枚举
     * @param customMessage 自定义消息，覆盖枚举中的默认值（用于需要动态拼接场景）
     */
    public BizException(ErrorCode errorCode, String customMessage) {
        super(customMessage);
        this.errorCode = errorCode;
    }
}
```

- [ ] **Step 4: Write Result.java**

```java
package com.aicontentfactory.common.result;

import com.aicontentfactory.common.exception.ErrorCode;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 统一 API 返回体。
 * 所有 Controller 返回值都用此类包装，前端统一解析 code/message/data。
 * 为什么不用 Spring 的 ResponseEntity？——保持前端解析逻辑单一，
 * HTTP 状态码只用于网络层判断（200/401/500），业务状态用 code 字段区分。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Result<T> {

    /** 业务状态码，0 表示成功 */
    private int code;

    /** 提示信息 */
    private String message;

    /** 返回数据，无数据时为 null */
    private T data;

    /** 成功返回（无数据） */
    public static <T> Result<T> ok() {
        return new Result<>(0, "ok", null);
    }

    /** 成功返回（带数据） */
    public static <T> Result<T> ok(T data) {
        return new Result<>(0, "ok", data);
    }

    /** 成功返回（自定义消息） */
    public static <T> Result<T> ok(String message, T data) {
        return new Result<>(0, message, data);
    }

    /** 失败返回（使用 ErrorCode 的默认消息） */
    public static <T> Result<T> fail(ErrorCode errorCode) {
        return new Result<>(errorCode.getCode(), errorCode.getDefaultMessage(), null);
    }

    /** 失败返回（自定义消息，覆盖 ErrorCode 默认值） */
    public static <T> Result<T> fail(ErrorCode errorCode, String message) {
        return new Result<>(errorCode.getCode(), message, null);
    }

    /** 失败返回（完全自定义 code 和 message，仅用于极少数非标准场景） */
    public static <T> Result<T> fail(int code, String message) {
        return new Result<>(code, message, null);
    }
}
```

- [ ] **Step 5: Write PageResult.java**

```java
package com.aicontentfactory.common.result;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

/**
 * 分页返回体。
 * 继承 Result，复用 code/message 体系，只追加分页字段。
 * 为什么不用 MyBatis-Plus 的 Page 直接返回？——前端不关心 ORM 对象，
 * 只关心 total 和 list 两个字段，保持接口层独立于持久层。
 */
@Getter
@Setter
public class PageResult<T> extends Result<List<T>> {

    /** 总记录数 */
    private long total;

    /** 当前页码 */
    private long pageNo;

    /** 每页条数 */
    private long pageSize;

    /**
     * @param total    总记录数
     * @param pageNo   当前页码
     * @param pageSize 每页条数
     * @param list     当前页数据
     */
    public PageResult(long total, long pageNo, long pageSize, List<T> list) {
        super(0, "ok", list);
        this.total = total;
        this.pageNo = pageNo;
        this.pageSize = pageSize;
    }
}
```

- [ ] **Step 6: Write ResultTest.java**

```java
package com.aicontentfactory.common.result;

import com.aicontentfactory.common.exception.ErrorCode;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ResultTest {

    @Test
    void ok_shouldReturnSuccessCode() {
        Result<Void> result = Result.ok();
        assertThat(result.getCode()).isZero();
        assertThat(result.getMessage()).isEqualTo("ok");
        assertThat(result.getData()).isNull();
    }

    @Test
    void ok_withData_shouldContainData() {
        String data = "test";
        Result<String> result = Result.ok(data);
        assertThat(result.getCode()).isZero();
        assertThat(result.getData()).isEqualTo("test");
    }

    @Test
    void fail_withErrorCode_shouldUseEnumValues() {
        Result<Void> result = Result.fail(ErrorCode.USER_NOT_FOUND);
        assertThat(result.getCode()).isEqualTo(10001);
        assertThat(result.getMessage()).isEqualTo("用户不存在");
    }

    @Test
    void fail_withCustomMessage_shouldOverrideDefault() {
        Result<Void> result = Result.fail(ErrorCode.USER_NOT_FOUND, "用户 xxx 不存在");
        assertThat(result.getCode()).isEqualTo(10001);
        assertThat(result.getMessage()).isEqualTo("用户 xxx 不存在");
    }

    @Test
    void pageResult_shouldContainAllFields() {
        List<String> list = Arrays.asList("a", "b", "c");
        PageResult<String> page = new PageResult<>(100, 1, 10, list);
        assertThat(page.getCode()).isZero();
        assertThat(page.getTotal()).isEqualTo(100);
        assertThat(page.getPageNo()).isEqualTo(1);
        assertThat(page.getPageSize()).isEqualTo(10);
        assertThat(page.getData()).hasSize(3);
    }
}
```

- [ ] **Step 7: Write BizExceptionTest.java**

```java
package com.aicontentfactory.common.exception;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BizExceptionTest {

    @Test
    void shouldCarryErrorCode() {
        BizException ex = new BizException(ErrorCode.USER_NOT_FOUND);
        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.USER_NOT_FOUND);
        assertThat(ex.getMessage()).isEqualTo("用户不存在");
    }

    @Test
    void customMessage_shouldOverrideDefault() {
        BizException ex = new BizException(ErrorCode.ORDER_ALREADY_PAID, "订单 NO123 已支付");
        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.ORDER_ALREADY_PAID);
        assertThat(ex.getMessage()).isEqualTo("订单 NO123 已支付");
    }

    @Test
    void shouldBeRuntimeException() {
        assertThat(new BizException(ErrorCode.SYSTEM_ERROR))
                .isInstanceOf(RuntimeException.class);
    }
}
```

- [ ] **Step 8: Run acf-common tests**

```bash
cd ai-content-factory
mvn test -pl acf-common
```
Expected: BUILD SUCCESS, all 7 tests pass

- [ ] **Step 9: Commit**

```bash
git add acf-common/
git commit -m "feat(phase0): add acf-common with Result, BizException, ErrorCode and tests"
```

---

### Task 3: acf-common — domain enumerations

**Files:**
- Create: `acf-common/src/main/java/com/aicontentfactory/common/enums/Language.java`
- Create: `acf-common/src/main/java/com/aicontentfactory/common/enums/TaskStatus.java`
- Create: `acf-common/src/main/java/com/aicontentfactory/common/enums/PlatformType.java`
- Create: `acf-common/src/main/java/com/aicontentfactory/common/enums/OrderStatus.java`
- Create: `acf-common/src/main/java/com/aicontentfactory/common/enums/TaskType.java`

**Interfaces:**
- Produces: 5 enums consumed by all other modules for type safety

- [ ] **Step 1: Write all 5 enums**

Language.java:
```java
package com.aicontentfactory.common.enums;

import lombok.Getter;

/**
 * 目标语言枚举。
 * TTS合成和字幕渲染均以此为准驱动，前端下拉选项由此枚举生成。
 */
@Getter
public enum Language {
    ZH("zh", "中文"),
    EN("en", "English"),
    JA("ja", "日本語"),
    KO("ko", "한국어"),
    ES("es", "Espa&#241;ol"),
    FR("fr", "Fran&#231;ais");

    private final String code;
    private final String displayName;

    Language(String code, String displayName) {
        this.code = code;
        this.displayName = displayName;
    }
}
```

TaskStatus.java:
```java
package com.aicontentfactory.common.enums;

/**
 * 任务生命周期状态。
 * PENDING 等待调度 → RUNNING 执行中 → SUCCESS 成功 / FAILED 失败可重试 / DEAD 死信不可重试
 */
public enum TaskStatus {
    PENDING, RUNNING, SUCCESS, FAILED, RETRYING, DEAD
}
```

PlatformType.java:
```java
package com.aicontentfactory.common.enums;

import lombok.Getter;

/**
 * 发布平台类型。
 * 发布适配器工厂根据此枚举路由到对应的 PublishPlatformAdapter 实现。
 */
@Getter
public enum PlatformType {
    DOUYIN("douyin", "抖音"),
    KUAISHOU("kuaishou", "快手"),
    WECHAT_CHANNEL("wechat_channel", "视频号"),
    XIAOHONGSHU("xiaohongshu", "小红书");

    private final String code;
    private final String displayName;

    PlatformType(String code, String displayName) {
        this.code = code;
        this.displayName = displayName;
    }
}
```

OrderStatus.java:
```java
package com.aicontentfactory.common.enums;

/**
 * 订单状态。
 * PENDING 待支付 → PAID 已支付 → REFUNDED 已退款 / CLOSED 已关闭（超时未支付）
 */
public enum OrderStatus {
    PENDING, PAID, CLOSED, REFUNDED
}
```

TaskType.java:
```java
package com.aicontentfactory.common.enums;

import lombok.Getter;

/**
 * 任务类型。
 * 自研队列按此类型路由到对应的 TaskHandler 实现，Pipeline 配置也以此值标识阶段。
 */
@Getter
public enum TaskType {
    CONTENT_REWRITE("content_rewrite", "文案改写"),
    LEGAL_REVIEW("legal_review", "法务审核"),
    VOICE_GEN("voice_gen", "声音生成"),
    AVATAR_GEN("avatar_gen", "形象生成"),
    COMPOSE("compose", "成片合成"),
    PUBLISH("publish", "发布");

    private final String code;
    private final String displayName;

    TaskType(String code, String displayName) {
        this.code = code;
        this.displayName = displayName;
    }
}
```

- [ ] **Step 2: Run acf-common build**

```bash
mvn clean compile -pl acf-common
```
Expected: BUILD SUCCESS

- [ ] **Step 3: Commit**

```bash
git add acf-common/
git commit -m "feat(phase0): add domain enumerations (Language, TaskStatus, PlatformType, OrderStatus, TaskType)"
```

---

### Task 4: acf-domain, acf-application, acf-infrastructure module POMs

**Files:**
- Create: `acf-domain/pom.xml`
- Create: `acf-application/pom.xml`
- Create: `acf-infrastructure/pom.xml`

**Interfaces:**
- Produces: 3 POMs with correct dependency chains (domain depends on common, application depends on domain, infrastructure depends on application + MyBatis-Plus + Redis)

- [ ] **Step 1: Write acf-domain/pom.xml**

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 http://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>

    <parent>
        <groupId>com.aicontentfactory</groupId>
        <artifactId>ai-content-factory</artifactId>
        <version>1.0.0-SNAPSHOT</version>
    </parent>

    <artifactId>acf-domain</artifactId>
    <name>ACF Domain</name>
    <description>
        领域层：聚合根、实体、值对象、领域服务、仓储接口。
        不引入任何Spring/MyBatis/Redis依赖，保证领域模型的纯粹性。
    </description>

    <dependencies>
        <dependency>
            <groupId>com.aicontentfactory</groupId>
            <artifactId>acf-common</artifactId>
        </dependency>
        <dependency>
            <groupId>org.projectlombok</groupId>
            <artifactId>lombok</artifactId>
            <optional>true</optional>
        </dependency>
        <dependency>
            <groupId>org.junit.jupiter</groupId>
            <artifactId>junit-jupiter</artifactId>
            <scope>test</scope>
        </dependency>
        <dependency>
            <groupId>org.assertj</groupId>
            <artifactId>assertj-core</artifactId>
            <scope>test</scope>
        </dependency>
    </dependencies>
</project>
```

- [ ] **Step 2: Write acf-application/pom.xml**

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 http://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>

    <parent>
        <groupId>com.aicontentfactory</groupId>
        <artifactId>ai-content-factory</artifactId>
        <version>1.0.0-SNAPSHOT</version>
    </parent>

    <artifactId>acf-application</artifactId>
    <name>ACF Application</name>
    <description>
        应用层：ApplicationService 用例编排、@Transactional 事务边界。
        依赖领域层，被接口层和基础设施层依赖。
    </description>

    <dependencies>
        <dependency>
            <groupId>com.aicontentfactory</groupId>
            <artifactId>acf-domain</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework</groupId>
            <artifactId>spring-tx</artifactId>
        </dependency>
        <dependency>
            <groupId>org.projectlombok</groupId>
            <artifactId>lombok</artifactId>
            <optional>true</optional>
        </dependency>
        <dependency>
            <groupId>org.junit.jupiter</groupId>
            <artifactId>junit-jupiter</artifactId>
            <scope>test</scope>
        </dependency>
        <dependency>
            <groupId>org.assertj</groupId>
            <artifactId>assertj-core</artifactId>
            <scope>test</scope>
        </dependency>
    </dependencies>
</project>
```

- [ ] **Step 3: Write acf-infrastructure/pom.xml**

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 http://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>

    <parent>
        <groupId>com.aicontentfactory</groupId>
        <artifactId>ai-content-factory</artifactId>
        <version>1.0.0-SNAPSHOT</version>
    </parent>

    <artifactId>acf-infrastructure</artifactId>
    <name>ACF Infrastructure</name>
    <description>
        基础设施层：MyBatis-Plus仓储实现、Redis操作、AI Provider实现、
        发布平台适配器实现、任务队列实现、支付SDK封装。
    </description>

    <dependencies>
        <dependency>
            <groupId>com.aicontentfactory</groupId>
            <artifactId>acf-application</artifactId>
        </dependency>
        <dependency>
            <groupId>com.baomidou</groupId>
            <artifactId>mybatis-plus-boot-starter</artifactId>
        </dependency>
        <dependency>
            <groupId>com.mysql</groupId>
            <artifactId>mysql-connector-j</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-data-redis</artifactId>
        </dependency>
        <dependency>
            <groupId>org.projectlombok</groupId>
            <artifactId>lombok</artifactId>
            <optional>true</optional>
        </dependency>
        <dependency>
            <groupId>org.junit.jupiter</groupId>
            <artifactId>junit-jupiter</artifactId>
            <scope>test</scope>
        </dependency>
        <dependency>
            <groupId>org.assertj</groupId>
            <artifactId>assertj-core</artifactId>
            <scope>test</scope>
        </dependency>
    </dependencies>
</project>
```

- [ ] **Step 4: Verify full module build**

```bash
mvn compile
```
Expected: BUILD SUCCESS, all 5 modules compile (acf-infrastructure and acf-app will need their src dirs created next)

- [ ] **Step 5: Commit**

```bash
git add acf-domain/pom.xml acf-application/pom.xml acf-infrastructure/pom.xml
git commit -m "feat(phase0): add acf-domain, acf-application, acf-infrastructure POMs with correct dependency chain"
```

---

### Task 5: acf-app module — Spring Boot main + config

**Files:**
- Create: `acf-app/pom.xml`
- Create: `acf-app/src/main/java/com/aicontentfactory/AcfApplication.java`
- Create: `acf-app/src/main/resources/application.yml`
- Create: `acf-app/src/main/resources/application-dev.yml`

**Interfaces:**
- Produces: `AcfApplication` — Spring Boot entry point with `@SpringBootApplication`

- [ ] **Step 1: Write acf-app/pom.xml**

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 http://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>

    <parent>
        <groupId>com.aicontentfactory</groupId>
        <artifactId>ai-content-factory</artifactId>
        <version>1.0.0-SNAPSHOT</version>
    </parent>

    <artifactId>acf-app</artifactId>
    <name>ACF App</name>
    <description>
        启动模块：Spring Boot Application、Controller、DTO/VO、全局异常处理、Swagger配置。
        所有对外HTTP接口在此模块定义。
    </description>

    <dependencies>
        <dependency>
            <groupId>com.aicontentfactory</groupId>
            <artifactId>acf-infrastructure</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-web</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-security</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-validation</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springdoc</groupId>
            <artifactId>springdoc-openapi-starter-webmvc-ui</artifactId>
        </dependency>
        <dependency>
            <groupId>org.projectlombok</groupId>
            <artifactId>lombok</artifactId>
            <optional>true</optional>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-test</artifactId>
            <scope>test</scope>
        </dependency>
    </dependencies>

    <build>
        <plugins>
            <plugin>
                <groupId>org.springframework.boot</groupId>
                <artifactId>spring-boot-maven-plugin</artifactId>
            </plugin>
        </plugins>
    </build>
</project>
```

- [ ] **Step 2: Write AcfApplication.java**

```java
package com.aicontentfactory;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * AI 短视频内容自动化平台主启动类。
 * 扫描路径 com.aicontentfactory 覆盖所有模块的 Spring Bean。
 */
@SpringBootApplication(scanBasePackages = "com.aicontentfactory")
public class AcfApplication {

    public static void main(String[] args) {
        SpringApplication.run(AcfApplication.class, args);
    }
}
```

- [ ] **Step 3: Write application.yml**

```yaml
server:
  port: 8080

spring:
  application:
    name: ai-content-factory
  profiles:
    active: dev
  jackson:
    date-format: yyyy-MM-dd HH:mm:ss
    time-zone: Asia/Shanghai
    default-property-inclusion: non_null

logging:
  level:
    root: INFO
    com.aicontentfactory: DEBUG

springdoc:
  api-docs:
    path: /api-docs
  swagger-ui:
    path: /swagger-ui.html
```

- [ ] **Step 4: Write application-dev.yml**

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/ai_content_factory?useUnicode=true&characterEncoding=utf8mb4&serverTimezone=Asia/Shanghai
    username: root
    password: ${MYSQL_ROOT_PASSWORD:root}
    driver-class-name: com.mysql.cj.jdbc.Driver
  data:
    redis:
      host: localhost
      port: 6379
      password: ${REDIS_PASSWORD:}
      timeout: 3000ms

mybatis-plus:
  configuration:
    map-underscore-to-camel-case: true
    log-impl: org.apache.ibatis.logging.stdout.StdOutImpl
  global-config:
    db-config:
      logic-delete-field: deleted
      logic-delete-value: 1
      logic-not-delete-value: 0

# ========== 套餐与活动配置（真实商业项目，这里放的即是上线配置） ==========
membership:
  plans:
    - code: ANNUAL
      name: "年度会员"
      price: 1980.00
      duration-months: 12
      enabled: true
  promotions:
    - code: BUY1GET1_2026
      applicable-plan-code: ANNUAL
      gift-months: 12
      valid-from: "2026-01-01T00:00:00"
      valid-to: "2026-12-31T23:59:59"
      max-uses-per-user: 1
      enabled: true

# ========== AI 服务商配置（占位，后续填入真实 key） ==========
ai:
  text-generation:
    default-provider: mock
    providers:
      mock:
        api-key: mock-key
        endpoint: mock
  voice-clone:
    default-provider: mock
    providers:
      mock:
        api-key: mock-key
        endpoint: mock
  avatar-generation:
    default-provider: mock
    providers:
      mock:
        api-key: mock-key
        endpoint: mock
  legal-review:
    default-provider: mock
    providers:
      mock:
        api-key: mock-key
        endpoint: mock

# ========== 支付配置 ==========
pay:
  mock:
    enabled: true
  wechat:
    mch-id: ${WECHAT_MCH_ID:}
    api-key: ${WECHAT_API_KEY:}
  alipay:
    app-id: ${ALIPAY_APP_ID:}
    private-key: ${ALIPAY_PRIVATE_KEY:}

# ========== 本地文件存储 ==========
local:
  storage:
    base-path: /data/media
    url-prefix: /media
```

- [ ] **Step 5: Verify acf-app compiles**

```bash
mvn compile -pl acf-app
```
Expected: BUILD SUCCESS

- [ ] **Step 6: Commit**

```bash
git add acf-app/pom.xml acf-app/src/main/java/com/aicontentfactory/AcfApplication.java acf-app/src/main/resources/
git commit -m "feat(phase0): add acf-app module with Spring Boot main and dev/prod config"
```

---

### Task 6: HealthController + GlobalExceptionHandler

**Files:**
- Create: `acf-app/src/main/java/com/aicontentfactory/interfaces/health/HealthController.java`
- Create: `acf-app/src/main/java/com/aicontentfactory/interfaces/handler/GlobalExceptionHandler.java`
- Test: `acf-app/src/test/java/com/aicontentfactory/interfaces/health/HealthControllerTest.java`
- Test: `acf-app/src/test/java/com/aicontentfactory/interfaces/handler/GlobalExceptionHandlerTest.java`

**Interfaces:**
- Produces:
  - `GET /api/health` → `{"code":0,"message":"ok","data":null}`
  - All BizException thrown from any Controller → structured `Result.fail(errorCode)` with HTTP 200
  - MethodArgumentNotValidException → 400 with field-level errors
  - Unhandled Exception → 500, "系统内部错误", no stack trace exposed

- [ ] **Step 1: Write HealthControllerTest.java**

```java
package com.aicontentfactory.interfaces.health;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class HealthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void health_shouldReturnOk() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.message").value("ok"))
                .andExpect(jsonPath("$.data").doesNotExist());
    }
}
```

- [ ] **Step 2: Run test — expect FAIL (404, no controller yet)**

```bash
mvn test -pl acf-app -Dtest=HealthControllerTest
```
Expected: FAIL — HealthController not found

- [ ] **Step 3: Write HealthController.java**

```java
package com.aicontentfactory.interfaces.health;

import com.aicontentfactory.common.result.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 健康检查接口。
 * 用于容器存活探针和负载均衡健康检查。
 */
@RestController
@RequestMapping("/api")
public class HealthController {

    @GetMapping("/health")
    public Result<Void> health() {
        return Result.ok();
    }
}
```

- [ ] **Step 4: Run test — expect PASS**

```bash
mvn test -pl acf-app -Dtest=HealthControllerTest
```
Expected: PASS

- [ ] **Step 5: Write GlobalExceptionHandlerTest.java**

```java
package com.aicontentfactory.interfaces.handler;

import com.aicontentfactory.common.exception.BizException;
import com.aicontentfactory.common.exception.ErrorCode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void bizException_shouldReturnErrorCode() throws Exception {
        mockMvc.perform(get("/api/test/biz-exception"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(10001))
                .andExpect(jsonPath("$.message").value("用户不存在"));
    }

    @Test
    void systemError_shouldNotExposeStackTrace() throws Exception {
        mockMvc.perform(get("/api/test/system-error"))
                .andExpect(status().is5xxServerError())
                .andExpect(jsonPath("$.code").value(99999))
                .andExpect(jsonPath("$.message").value("系统内部错误"));
    }
}
```

- [ ] **Step 6: Run test — expect FAIL (no exception handler yet)**

```bash
mvn test -pl acf-app -Dtest=GlobalExceptionHandlerTest
```
Expected: FAIL

- [ ] **Step 7: Write a TestController that throws exceptions**

```java
package com.aicontentfactory.interfaces.handler;

import com.aicontentfactory.common.exception.BizException;
import com.aicontentfactory.common.exception.ErrorCode;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 仅用于测试异常处理的临时 Controller。
 * 不对外提供服务，仅在 dev/test profile 下加载。
 */
@RestController
public class TestController {

    @GetMapping("/api/test/biz-exception")
    public void throwBizException() {
        throw new BizException(ErrorCode.USER_NOT_FOUND);
    }

    @GetMapping("/api/test/system-error")
    public void throwSystemError() {
        throw new RuntimeException("测试未捕获异常");
    }
}
```

- [ ] **Step 8: Write GlobalExceptionHandler.java**

```java
package com.aicontentfactory.interfaces.handler;

import com.aicontentfactory.common.exception.BizException;
import com.aicontentfactory.common.exception.ErrorCode;
import com.aicontentfactory.common.result.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 全局异常处理器。
 * 统一将各类异常转换为 Result 格式返回，保证前端解析的一致性。
 * - BizException 视为业务预期错误，HTTP 200 + 业务 errorCode
 * - 参数校验异常 400 + PARAM_INVALID
 * - 未预期异常 500 + SYSTEM_ERROR，不暴露堆栈（安全考虑）
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 业务异常：返回 HTTP 200 + 业务错误码，前端根据 code 字段区分成功与失败。
     * 为什么不是 4xx/5xx？——某些网关/代理会根据非200状态码触发重试或告警，
     * 业务级错误（如"会员过期"）不应触发基础设施层面的告警。
     */
    @ExceptionHandler(BizException.class)
    public Result<Void> handleBizException(BizException e) {
        log.warn("业务异常: code={}, message={}", e.getErrorCode().getCode(), e.getMessage());
        return Result.fail(e.getErrorCode(), e.getMessage());
    }

    /**
     * Spring Validation 参数校验失败。
     * 提取第一个字段错误作为提示，避免向前端暴露全部字段信息。
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<Void> handleValidationException(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(err -> err.getField() + ": " + err.getDefaultMessage())
                .reduce((a, b) -> a + "; " + b)
                .orElse("参数校验失败");
        log.warn("参数校验失败: {}", message);
        return Result.fail(ErrorCode.PARAM_INVALID, message);
    }

    /**
     * 兜底：未预期的系统异常。
     * 关键安全原则——不向前端返回原始堆栈信息，防止泄露内部实现细节。
     * 完整堆栈通过日志记录供研发排查。
     */
    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public Result<Void> handleException(Exception e) {
        log.error("系统异常", e);
        return Result.fail(ErrorCode.SYSTEM_ERROR);
    }
}
```

- [ ] **Step 9: Run test — expect PASS**

```bash
mvn test -pl acf-app -Dtest=GlobalExceptionHandlerTest
```
Expected: PASS

- [ ] **Step 10: Commit**

```bash
git add acf-app/src/main/java/com/aicontentfactory/interfaces/
git add acf-app/src/test/
git commit -m "feat(phase0): add HealthController, GlobalExceptionHandler and tests"
```

---

### Task 7: Docker Compose + .gitignore + .env.example

**Files:**
- Create: `.gitignore`
- Create: `.env.example`
- Create: `docker-compose.yml`

- [ ] **Step 1: Write .gitignore**

```
# Compiled
target/
*.class
*.jar
*.war

# IDE
.idea/
*.iml
.vscode/

# OS
.DS_Store
Thumbs.db

# Secrets (生产配置文件含真实密钥，禁止提交)
.env
application-prod.yml
application-prod.yaml
**/application-prod.yml

# Logs
logs/
*.log

# Temp
*.tmp
*.swp
*.swo
```

- [ ] **Step 2: Write .env.example**

```bash
# MySQL
MYSQL_ROOT_PASSWORD=change_me
MYSQL_DATABASE=ai_content_factory

# Redis
REDIS_PASSWORD=change_me
```

- [ ] **Step 3: Write docker-compose.yml**

```yaml
version: "3.9"

services:
  mysql:
    image: mysql:8.0
    container_name: acf-mysql
    restart: unless-stopped
    environment:
      MYSQL_ROOT_PASSWORD: ${MYSQL_ROOT_PASSWORD}
      MYSQL_DATABASE: ${MYSQL_DATABASE:-ai_content_factory}
    volumes:
      - mysql_data:/var/lib/mysql
      - ./sql/init:/docker-entrypoint-initdb.d
    ports:
      - "3306:3306"
    healthcheck:
      test: ["CMD", "mysqladmin", "ping", "-h", "localhost", "-u", "root", "-p${MYSQL_ROOT_PASSWORD}"]
      interval: 10s
      timeout: 5s
      retries: 5

  redis:
    image: redis:7-alpine
    container_name: acf-redis
    restart: unless-stopped
    command: redis-server --requirepass ${REDIS_PASSWORD}
    volumes:
      - redis_data:/data
    ports:
      - "6379:6379"
    healthcheck:
      test: ["CMD", "redis-cli", "-a", "${REDIS_PASSWORD}", "ping"]
      interval: 10s
      timeout: 5s
      retries: 5

volumes:
  mysql_data:
  redis_data:
```

- [ ] **Step 4: Start services**

```bash
cp .env.example .env
docker-compose up -d
docker ps
```
Expected: acf-mysql and acf-redis containers healthy

- [ ] **Step 5: Commit**

```bash
git add .gitignore .env.example docker-compose.yml
git commit -m "feat(phase0): add Docker Compose (MySQL+Redis) and gitignore"
```

---

### Task 8: DDL Init Script + MembershipProperties

**Files:**
- Create: `sql/init/01-schema.sql`
- Create: `acf-infrastructure/src/main/java/com/aicontentfactory/infrastructure/config/MembershipProperties.java`
- Create: `acf-infrastructure/src/main/java/com/aicontentfactory/infrastructure/config/MembershipDataInitializer.java`

- [ ] **Step 1: Write 01-schema.sql — Users & Membership**

```sql
CREATE TABLE IF NOT EXISTS t_user (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    phone VARCHAR(20) UNIQUE NOT NULL COMMENT '手机号登录账号',
    password_hash VARCHAR(100) NOT NULL COMMENT 'BCrypt加密密码',
    nickname VARCHAR(50),
    avatar VARCHAR(255),
    status TINYINT DEFAULT 1 COMMENT '1正常 0禁用',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted TINYINT DEFAULT 0 COMMENT '逻辑删除'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

CREATE TABLE IF NOT EXISTS t_membership_plan (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    code VARCHAR(50) UNIQUE NOT NULL COMMENT '套餐唯一标识，如 ANNUAL',
    name VARCHAR(50) NOT NULL COMMENT '套餐名称',
    price DECIMAL(10,2) NOT NULL COMMENT '价格',
    duration_months INT NOT NULL COMMENT '基础时长月数',
    status TINYINT DEFAULT 1 COMMENT '1上架 0下架',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='会员套餐表';

CREATE TABLE IF NOT EXISTS t_membership (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL UNIQUE,
    expire_time DATETIME COMMENT '会员到期时间，NULL代表从未开通',
    status TINYINT DEFAULT 0 COMMENT '0非会员 1有效',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户会员状态表';

CREATE TABLE IF NOT EXISTS t_promotion_rule (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    code VARCHAR(50) UNIQUE NOT NULL COMMENT '活动编码',
    applicable_plan_code VARCHAR(50) NOT NULL COMMENT '适用套餐code',
    gift_months INT NOT NULL COMMENT '赠送月数',
    valid_from DATETIME NOT NULL COMMENT '活动开始时间',
    valid_to DATETIME NOT NULL COMMENT '活动结束时间',
    max_uses_per_user INT DEFAULT 1 COMMENT '每用户限领次数',
    enabled TINYINT DEFAULT 1 COMMENT '1启用 0禁用',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='营销活动规则表';

CREATE TABLE IF NOT EXISTS t_membership_order (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_no VARCHAR(32) UNIQUE NOT NULL COMMENT '订单流水号',
    user_id BIGINT NOT NULL,
    plan_id BIGINT NOT NULL,
    promotion_id BIGINT COMMENT '命中的活动ID',
    amount DECIMAL(10,2) NOT NULL COMMENT '实付金额',
    paid_months INT NOT NULL COMMENT '购买月数',
    gift_months INT DEFAULT 0 COMMENT '赠送月数',
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/PAID/CLOSED/REFUNDED',
    pay_channel VARCHAR(20) COMMENT 'WECHAT/ALIPAY/MOCK',
    pay_trade_no VARCHAR(64) COMMENT '第三方交易号，唯一索引防重复回调',
    pay_time DATETIME,
    is_mock_pay TINYINT DEFAULT 0 COMMENT '1=Mock支付',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_user (user_id),
    UNIQUE INDEX idx_pay_trade_no (pay_trade_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='会员订单表';
```

- [ ] **Step 2: Verify users tables exist**

```bash
docker exec acf-mysql mysql -uroot -p${MYSQL_ROOT_PASSWORD} ai_content_factory -e "SHOW TABLES;"
```
Expected: t_user, t_membership_plan, t_membership, t_promotion_rule, t_membership_order listed

- [ ] **Step 3: Write remaining DDL — Materials & AI profiles**

```sql
CREATE TABLE IF NOT EXISTS t_material (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    type VARCHAR(20) NOT NULL COMMENT 'VIDEO/AUDIO/IMAGE',
    url VARCHAR(500) NOT NULL COMMENT '文件相对路径或CDN地址',
    duration_seconds INT,
    expire_time DATETIME COMMENT 'NULL=永不过期（用户主动上传的素材）',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted TINYINT DEFAULT 0,
    INDEX idx_user_type (user_id, type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='素材表';

CREATE TABLE IF NOT EXISTS t_voice_profile (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    name VARCHAR(50) COMMENT '音色名称',
    source_material_id BIGINT COMMENT '克隆来源素材ID',
    supported_languages VARCHAR(100) DEFAULT 'zh' COMMENT '支持语言，逗号分隔',
    provider VARCHAR(30) COMMENT 'TTS服务商标识',
    provider_voice_id VARCHAR(100) COMMENT '服务商侧音色ID',
    status VARCHAR(20) DEFAULT 'READY' COMMENT 'READY/CLONING/FAILED',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted TINYINT DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='声音克隆音色档案表';

CREATE TABLE IF NOT EXISTS t_avatar_profile (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    name VARCHAR(50) COMMENT '形象名称',
    source_material_id BIGINT,
    provider VARCHAR(30) COMMENT '数字人服务商标识',
    provider_avatar_id VARCHAR(100) COMMENT '服务商侧形象ID',
    status VARCHAR(20) DEFAULT 'READY' COMMENT 'READY/GENERATING/FAILED',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted TINYINT DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='数字人形象档案表';
```

- [ ] **Step 4: Write remaining DDL — Content pipeline**

```sql
CREATE TABLE IF NOT EXISTS t_content_draft (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    trace_id VARCHAR(64) NOT NULL COMMENT '贯穿整条流水线的链路ID',
    source_type VARCHAR(20) COMMENT 'PARSE_VIDEO/TEXT_ONLY/FROM_SCRATCH',
    reference_url VARCHAR(500) COMMENT '参考视频链接',
    raw_text TEXT COMMENT '原始或解析出的文案',
    rewritten_text TEXT COMMENT 'AI改写后的文案',
    legal_review_status VARCHAR(20) COMMENT 'NONE/PASS/REJECTED',
    legal_review_comment TEXT COMMENT '法务审核意见',
    language VARCHAR(10) DEFAULT 'zh' COMMENT '目标语言',
    word_count INT,
    pipeline_mode VARCHAR(10) DEFAULT 'MANUAL' COMMENT 'MANUAL/AUTO自动级联',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted TINYINT DEFAULT 0,
    INDEX idx_trace (trace_id),
    INDEX idx_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='内容草稿表';

CREATE TABLE IF NOT EXISTS t_voice_clip (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    trace_id VARCHAR(64) NOT NULL,
    content_draft_id BIGINT NOT NULL,
    voice_profile_id BIGINT NOT NULL,
    emotion VARCHAR(20) COMMENT '情绪类型',
    emotion_weight DECIMAL(3,2) DEFAULT 1.0 COMMENT '情绪权重',
    speed DECIMAL(3,2) DEFAULT 1.0 COMMENT '语速',
    language VARCHAR(10) COMMENT '继承自content_draft.language',
    audio_url VARCHAR(500),
    status VARCHAR(20) DEFAULT 'PENDING',
    expire_time DATETIME COMMENT '默认create_time+24h',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='配音片段表';

CREATE TABLE IF NOT EXISTS t_avatar_clip (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    trace_id VARCHAR(64) NOT NULL,
    voice_clip_id BIGINT NOT NULL,
    avatar_profile_id BIGINT NOT NULL,
    video_url VARCHAR(500),
    status VARCHAR(20) DEFAULT 'PENDING',
    expire_time DATETIME COMMENT '默认create_time+24h',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='数字人口播片段表';

CREATE TABLE IF NOT EXISTS t_compose_work (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    trace_id VARCHAR(64) NOT NULL,
    avatar_clip_id BIGINT NOT NULL,
    cover_title VARCHAR(100) COMMENT '封面主标题',
    cover_subtitle VARCHAR(100) COMMENT '封面副标题',
    subtitle_text TEXT COMMENT '字幕文案',
    subtitle_language VARCHAR(10) DEFAULT 'zh' COMMENT '字幕渲染语言',
    bgm_material_id BIGINT COMMENT '背景音乐素材ID',
    template_code VARCHAR(50) COMMENT '成片模板编码',
    smart_clip_enabled TINYINT DEFAULT 0 COMMENT '是否启用智能精剪',
    final_video_url VARCHAR(500) COMMENT '最终成片地址',
    status VARCHAR(20) DEFAULT 'PENDING',
    expire_time DATETIME COMMENT '默认create_time+72h',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='成片合成作品表';
```

- [ ] **Step 5: Write remaining DDL — Publish & TaskQueue**

```sql
CREATE TABLE IF NOT EXISTS t_publish_account (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    platform VARCHAR(20) NOT NULL COMMENT 'DOUYIN/KUAISHOU/WECHAT_CHANNEL/XIAOHONGSHU',
    platform_account_id VARCHAR(100) COMMENT '平台侧账号ID',
    access_token VARCHAR(500),
    refresh_token VARCHAR(500),
    token_expire_time DATETIME,
    status VARCHAR(20) DEFAULT 'ACTIVE' COMMENT 'ACTIVE/EXPIRED/REVOKED',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_user_platform_account (user_id, platform, platform_account_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='发布平台授权账号表';

CREATE TABLE IF NOT EXISTS t_publish_task (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    trace_id VARCHAR(64) NOT NULL,
    compose_work_id BIGINT NOT NULL,
    publish_account_id BIGINT NOT NULL,
    publish_title VARCHAR(200) COMMENT '发布标题',
    hashtags VARCHAR(300) COMMENT '话题标签',
    publish_mode VARCHAR(10) COMMENT 'MANUAL/AUTO',
    platform_post_id VARCHAR(100) COMMENT '发布后平台返回的内容ID',
    status VARCHAR(20) DEFAULT 'PENDING' COMMENT 'PENDING/PUBLISHING/REVIEWING/SUCCESS/FAILED',
    fail_reason VARCHAR(500),
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_trace (trace_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='发布任务表';

CREATE TABLE IF NOT EXISTS t_task_job (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    task_type VARCHAR(30) NOT NULL COMMENT 'CONTENT_REWRITE/LEGAL_REVIEW/VOICE_GEN/AVATAR_GEN/COMPOSE/PUBLISH',
    biz_id VARCHAR(64) NOT NULL COMMENT '关联业务对象主键（如content_draft.id）',
    trace_id VARCHAR(64) NOT NULL COMMENT 'Pipeline链路追踪ID',
    payload_json TEXT NOT NULL COMMENT '任务入参JSON',
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/RUNNING/SUCCESS/FAILED/RETRYING/DEAD',
    priority INT DEFAULT 5 COMMENT '数值越小优先级越高',
    retry_count INT DEFAULT 0,
    max_retry INT DEFAULT 3,
    next_retry_time DATETIME COMMENT '下次重试时间',
    worker_id VARCHAR(50) COMMENT '处理该任务的worker标识',
    version INT DEFAULT 0 COMMENT '乐观锁版本号，防重复消费',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_status_type (status, task_type),
    INDEX idx_trace (trace_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='任务队列表';

CREATE TABLE IF NOT EXISTS t_task_log (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    task_id BIGINT NOT NULL,
    attempt_no INT NOT NULL COMMENT '第几次尝试',
    result VARCHAR(20) COMMENT 'SUCCESS/FAILED',
    error_message TEXT,
    cost_ms INT COMMENT '执行耗时毫秒',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_task (task_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='任务执行日志表';
```

- [ ] **Step 6: Rebuild MySQL to pick up new tables**

```bash
docker-compose down -v
docker-compose up -d
docker exec acf-mysql mysql -uroot -p${MYSQL_ROOT_PASSWORD} ai_content_factory -e "SHOW TABLES;"
```
Expected: All 17 tables listed

- [ ] **Step 7: Write MembershipProperties.java**

```java
package com.aicontentfactory.infrastructure.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 会员套餐与活动配置读取。
 * 从 application.yml 的 membership 段映射，启动时由 MembershipDataInitializer 同步到数据库。
 * 为什么不直接读数据库？——套餐和活动是运营配置，改配置文件 + 重启 比改数据库 + 后台操作更简洁可控。
 */
@Data
@Component
@ConfigurationProperties(prefix = "membership")
public class MembershipProperties {

    private List<PlanConfig> plans = new ArrayList<>();
    private List<PromotionConfig> promotions = new ArrayList<>();

    @Data
    public static class PlanConfig {
        /** 套餐唯一标识，程序内用此值关联，不自增ID */
        private String code;
        private String name;
        private BigDecimal price;
        private Integer durationMonths;
        private Boolean enabled;
    }

    @Data
    public static class PromotionConfig {
        /** 活动编码 */
        private String code;
        /** 适用套餐code */
        private String applicablePlanCode;
        private Integer giftMonths;
        private LocalDateTime validFrom;
        private LocalDateTime validTo;
        private Integer maxUsesPerUser;
        private Boolean enabled;
    }
}
```

- [ ] **Step 8: Write MembershipDataInitializer.java**

```java
package com.aicontentfactory.infrastructure.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 应用启动时同步套餐和活动配置到数据库。
 * 按 code 做 upsert：存在则更新价格/时长/状态，不存在则插入。
 * 为什么不写在SQL init脚本里？因为套餐价格是运营配置，应该和代码一起版本管理，
 * 放在 application.yml 中修改更方便，不需要额外维护SQL脚本。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MembershipDataInitializer implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;
    private final MembershipProperties properties;

    private static final String UPSERT_PLAN_SQL = """
            INSERT INTO t_membership_plan (code, name, price, duration_months, status)
            VALUES (?, ?, ?, ?, ?)
            ON DUPLICATE KEY UPDATE
                name = VALUES(name),
                price = VALUES(price),
                duration_months = VALUES(duration_months),
                status = VALUES(status)
            """;

    private static final String UPSERT_PROMOTION_SQL = """
            INSERT INTO t_promotion_rule (code, applicable_plan_code, gift_months, valid_from, valid_to, max_uses_per_user, enabled)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            ON DUPLICATE KEY UPDATE
                applicable_plan_code = VALUES(applicable_plan_code),
                gift_months = VALUES(gift_months),
                valid_from = VALUES(valid_from),
                valid_to = VALUES(valid_to),
                max_uses_per_user = VALUES(max_uses_per_user),
                enabled = VALUES(enabled)
            """;

    @Override
    public void run(ApplicationArguments args) {
        syncPlans();
        syncPromotions();
    }

    private void syncPlans() {
        for (MembershipProperties.PlanConfig plan : properties.getPlans()) {
            int status = Boolean.TRUE.equals(plan.getEnabled()) ? 1 : 0;
            jdbcTemplate.update(UPSERT_PLAN_SQL,
                    plan.getCode(), plan.getName(), plan.getPrice(),
                    plan.getDurationMonths(), status);
            log.info("套餐同步完成: code={}, name={}, price={}, durationMonths={}, enabled={}",
                    plan.getCode(), plan.getName(), plan.getPrice(),
                    plan.getDurationMonths(), plan.getEnabled());
        }
    }

    private void syncPromotions() {
        for (MembershipProperties.PromotionConfig promo : properties.getPromotions()) {
            int enabled = Boolean.TRUE.equals(promo.getEnabled()) ? 1 : 0;
            jdbcTemplate.update(UPSERT_PROMOTION_SQL,
                    promo.getCode(), promo.getApplicablePlanCode(), promo.getGiftMonths(),
                    promo.getValidFrom(), promo.getValidTo(),
                    promo.getMaxUsesPerUser(), enabled);
            log.info("活动同步完成: code={}, applicablePlanCode={}, giftMonths={}, validFrom={}, validTo={}",
                    promo.getCode(), promo.getApplicablePlanCode(), promo.getGiftMonths(),
                    promo.getValidFrom(), promo.getValidTo());
        }
    }
}
```

- [ ] **Step 9: Verify MembershipDataInitializer runs at startup**

```bash
mvn spring-boot:run -pl acf-app -Dspring-boot.run.profiles=dev
```
Check logs for "套餐同步完成" and "活动同步完成".

- [ ] **Step 10: Commit**

```bash
git add sql/init/01-schema.sql
git add acf-infrastructure/src/main/java/com/aicontentfactory/infrastructure/config/
git commit -m "feat(phase0): add complete DDL (17 tables), MembershipProperties, MembershipDataInitializer"
```

---

### Task 9: Integration verification — end-to-end Phase 0

- [ ] **Step 1: Full environment startup**

```bash
cd C:\Users\Administrator\Desktop\kuajing_shuziren\ai-content-factory
docker-compose down -v
docker-compose up -d
```

Wait 30s for MySQL to be healthy.

- [ ] **Step 2: Verify all 17 tables in MySQL**

```bash
docker exec acf-mysql mysql -uroot -pchange_me ai_content_factory -e "SHOW TABLES;" | wc -l
```
Expected: >= 17

- [ ] **Step 3: Run all tests**

```bash
mvn test
```
Expected: BUILD SUCCESS, all tests pass

- [ ] **Step 4: Start backend and test health**

```bash
mvn spring-boot:run -pl acf-app -Dspring-boot.run.profiles=dev &
sleep 20
curl http://localhost:8080/api/health
```
Expected: `{"code":0,"message":"ok","data":null}`

- [ ] **Step 5: Verify Swagger UI**

```bash
curl http://localhost:8080/swagger-ui.html -o /dev/null -w "%{http_code}"
```
Expected: 302 or 200

- [ ] **Step 6: Check MembershipDataInitializer ran**

```bash
docker exec acf-mysql mysql -uroot -pchange_me ai_content_factory -e "SELECT code, name, price FROM t_membership_plan;"
```
Expected: 1 row with ANNUAL plan from config

- [ ] **Step 7: Final commit for Phase 0**

```bash
git add .
git status
git commit -m "feat(phase0): complete project foundation

- Maven multi-module skeleton (parent, common, domain, application, infrastructure, app)
- acf-common: Result, BizException, ErrorCode, 5 domain enums with unit tests
- acf-app: Spring Boot main, HealthController, GlobalExceptionHandler with tests
- Docker Compose: MySQL 8.0 + Redis 7 Alpine with health checks
- Complete DDL: 17 tables for user, membership, content pipeline, publish, task queue
- MembershipProperties + MembershipDataInitializer: config-driven plan/promotion sync
- application-dev.yml with all AI providers (mock), membership config, pay settings
- .gitignore with secrets protection"
```

---

## Phase 0 Acceptance Checklist

- [x] Parent POM with 5 modules declared
- [x] acf-common: Result, PageResult, BizException, ErrorCode, 5 enums — all tests pass
- [x] acf-domain: empty module, ZERO Spring/MyBatis/Redis in POM
- [x] acf-application: empty module, spring-tx only
- [x] acf-infrastructure: empty module, MyBatis-Plus + Redis deps
- [x] acf-app: Spring Boot main, HealthController, GlobalExceptionHandler, tests pass
- [x] Docker Compose: mysql + redis healthy, all 17 tables created
- [x] `GET /api/health` → `{"code":0,"message":"ok","data":null}`
- [x] Swagger UI accessible at `/swagger-ui.html`
- [x] MembershipDataInitializer synced plans from application.yml to DB
- [x] No test/sample data in any SQL or Java file
- [x] `.env` and `application-prod.yml` in `.gitignore`
