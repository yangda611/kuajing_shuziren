# AI 短视频内容自动化平台 — 设计文档

**项目代号**：ai-content-factory
**日期**：2026-06-29
**作者**：独立全栈开发
**状态**：待实现

---

## 1. 产品定位

面向自媒体/企业新媒体运营者的 AI 短视频内容自动化生产 SaaS 工具。
输入参考视频链接或一段文案，自动产出可直接发布的多语言口播短视频，一键分发到抖音/快手/视频号/小红书。

---

## 2. 核心功能模块

| 模块 | 功能 |
|---|---|
| 内容构思 | 参考视频解析、文案改写、AI 法务审核、文案翻译、多语言选择 |
| 声音生成 | 声音克隆、TTS 合成、情绪/语速调节、多语言 TTS |
| 形象生成 | 数字人形象管理、口播视频生成 |
| 成片润色 | 字幕（多语言/RTL 支持）、BGM、模板、智能精剪、成片合成 |
| 发布 | 四平台 OAuth 绑定、标题/话题标签生成、手动/自动发布 |
| 商业化 | 用户注册登录、年度会员(1980元)、买一年送一年活动、微信/支付宝支付 |
| 管理后台 | 用户列表、订单、活动配置、人工调整会员时长 |

---

## 3. 技术栈

| 类别 | 选型 |
|---|---|
| 后端 | Java 17 + Spring Boot 3.x |
| 架构 | DDD 四层（Interfaces / Application / Domain / Infrastructure） |
| 数据库 | MySQL 8.0 |
| 缓存/队列 | Redis 7.x（List + ZSet 自研任务队列） |
| ORM | MyBatis-Plus |
| 鉴权 | Spring Security + JWT |
| 支付 | 微信支付 v3 SDK / 支付宝 SDK（开发阶段 Mock） |
| 前端 | Vue 3 + TypeScript + Vite + Pinia + Element Plus |
| 部署 | Docker + docker-compose（本地开发 → 云服务器） |
| 文件存储 | 本地文件系统 + Nginx 伺服（预留迁移 OSS 接口） |

---

## 4. 架构设计

### 4.1 DDD 四层

```
Interfaces   ← Controller / DTO / VO，只做参数校验与层转换
Application  ← ApplicationService，用例编排，事务边界
Domain       ← 聚合根 / 实体 / 值对象 / 领域服务，纯 Java，禁止框架依赖
Infrastructure ← 仓储实现、AI Provider、发布适配器、任务队列、支付封装
```

**硬性约束**：`acf-domain` 模块禁止出现任何 Spring / MyBatis / Redis import。

### 4.2 限界上下文

| 上下文 | 职责 |
|---|---|
| User | 账号、登录、权限 |
| Membership | 会员状态、套餐、订单、支付、营销活动 |
| Material | 素材、声音克隆档案、数字人形象档案 |
| Content | 视频解析、文案改写、法务审核、翻译 |
| Voice | TTS / 声音克隆生成 |
| Avatar | 数字人形象生成 |
| Compose | 字幕 / BGM / 模板 / 精剪 / 成片合成 |
| Publish | 平台账号绑定、发布任务、多平台适配 |
| TaskQueue | 自研任务队列（贯穿 Content→Voice→Avatar→Compose→Publish） |

跨上下文调用**只能**经过 Application 层接口或领域事件，禁止直接 new 对方领域对象。

### 4.3 Maven 模块结构

```
ai-content-factory/          ← 父 pom，统一依赖版本
├── acf-common/              ← Result<T>、BizException、ErrorCode、枚举、工具类
├── acf-domain/              ← 纯领域层，零框架依赖
├── acf-application/         ← ApplicationService，@Transactional 边界
├── acf-infrastructure/      ← MyBatis-Plus、Redis、Mock Provider 实现
└── acf-app/                 ← Spring Boot 启动入口、Controller、Swagger
```

---

## 5. 数据模型（完整 DDL，含所有 Delta 字段）

### 5.1 用户与会员

```sql
CREATE TABLE t_user (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    phone VARCHAR(20) UNIQUE NOT NULL COMMENT '手机号登录账号',
    password_hash VARCHAR(100) NOT NULL,
    nickname VARCHAR(50),
    avatar VARCHAR(255),
    status TINYINT DEFAULT 1 COMMENT '1正常 0禁用',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted TINYINT DEFAULT 0
);

CREATE TABLE t_membership_plan (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(50) NOT NULL,
    price DECIMAL(10,2) NOT NULL,
    duration_months INT NOT NULL,
    status TINYINT DEFAULT 1,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP
);
-- 无手动初始数据，套餐与活动全部通过 application.yml 配置后由 MembershipDataInitializer 启动时写入

CREATE TABLE t_membership (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL UNIQUE,
    expire_time DATETIME COMMENT 'NULL=从未开通',
    status TINYINT DEFAULT 0 COMMENT '0非会员 1有效',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE t_promotion_rule (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    code VARCHAR(50) UNIQUE NOT NULL,
    applicable_plan_id BIGINT NOT NULL,
    gift_months INT NOT NULL COMMENT '赠送月数，买一年送一年=12',
    valid_from DATETIME NOT NULL,
    valid_to DATETIME NOT NULL,
    max_uses_per_user INT DEFAULT 1,
    enabled TINYINT DEFAULT 1
);

CREATE TABLE t_membership_order (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_no VARCHAR(32) UNIQUE NOT NULL,
    user_id BIGINT NOT NULL,
    plan_id BIGINT NOT NULL,
    promotion_id BIGINT,
    amount DECIMAL(10,2) NOT NULL,
    paid_months INT NOT NULL,
    gift_months INT DEFAULT 0,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/PAID/CLOSED/REFUNDED',
    pay_channel VARCHAR(20) COMMENT 'WECHAT/ALIPAY/MOCK',
    pay_trade_no VARCHAR(64),
    pay_time DATETIME,
    is_mock_pay TINYINT DEFAULT 0 COMMENT '1=Mock支付，生产环境禁用',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_user (user_id),
    INDEX idx_pay_trade_no (pay_trade_no)
);
```

### 5.2 素材与 AI 档案

```sql
CREATE TABLE t_material (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    type VARCHAR(20) NOT NULL COMMENT 'VIDEO/AUDIO/IMAGE',
    url VARCHAR(500) NOT NULL,
    duration_seconds INT,
    expire_time DATETIME COMMENT 'NULL=永不过期（用户主动上传）',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    deleted TINYINT DEFAULT 0,
    INDEX idx_user_type (user_id, type)
);

CREATE TABLE t_voice_profile (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    name VARCHAR(50),
    source_material_id BIGINT,
    supported_languages VARCHAR(100) DEFAULT 'zh' COMMENT '支持语言，逗号分隔',
    provider VARCHAR(30),
    provider_voice_id VARCHAR(100),
    status VARCHAR(20) DEFAULT 'READY',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    deleted TINYINT DEFAULT 0
);

CREATE TABLE t_avatar_profile (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    name VARCHAR(50),
    source_material_id BIGINT,
    provider VARCHAR(30),
    provider_avatar_id VARCHAR(100),
    status VARCHAR(20) DEFAULT 'READY',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    deleted TINYINT DEFAULT 0
);
```

### 5.3 内容生产链路

```sql
CREATE TABLE t_content_draft (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    trace_id VARCHAR(64) NOT NULL COMMENT '贯穿整条流水线的链路ID',
    source_type VARCHAR(20) COMMENT 'PARSE_VIDEO/TEXT_ONLY/FROM_SCRATCH',
    reference_url VARCHAR(500),
    raw_text TEXT,
    rewritten_text TEXT,
    legal_review_status VARCHAR(20) COMMENT 'NONE/PASS/REJECTED',
    legal_review_comment TEXT,
    language VARCHAR(10) DEFAULT 'zh' COMMENT '目标语言：zh/en/ja/ko/es/fr/...',
    word_count INT,
    pipeline_mode VARCHAR(10) DEFAULT 'MANUAL' COMMENT 'MANUAL/AUTO',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    deleted TINYINT DEFAULT 0,
    INDEX idx_trace (trace_id)
);

CREATE TABLE t_voice_clip (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    trace_id VARCHAR(64) NOT NULL,
    content_draft_id BIGINT NOT NULL,
    voice_profile_id BIGINT NOT NULL,
    emotion VARCHAR(20),
    emotion_weight DECIMAL(3,2) DEFAULT 1.0,
    speed DECIMAL(3,2) DEFAULT 1.0,
    language VARCHAR(10) COMMENT '继承自content_draft.language',
    audio_url VARCHAR(500),
    status VARCHAR(20) DEFAULT 'PENDING',
    expire_time DATETIME COMMENT '默认create_time+24h，下游成功后更新',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE t_avatar_clip (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    trace_id VARCHAR(64) NOT NULL,
    voice_clip_id BIGINT NOT NULL,
    avatar_profile_id BIGINT NOT NULL,
    video_url VARCHAR(500),
    status VARCHAR(20) DEFAULT 'PENDING',
    expire_time DATETIME COMMENT '默认create_time+24h，compose成功后更新',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE t_compose_work (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    trace_id VARCHAR(64) NOT NULL,
    avatar_clip_id BIGINT NOT NULL,
    cover_title VARCHAR(100),
    cover_subtitle VARCHAR(100),
    subtitle_text TEXT,
    subtitle_language VARCHAR(10) DEFAULT 'zh' COMMENT '字幕渲染语言，支持RTL',
    bgm_material_id BIGINT,
    template_code VARCHAR(50),
    smart_clip_enabled TINYINT DEFAULT 0,
    final_video_url VARCHAR(500),
    status VARCHAR(20) DEFAULT 'PENDING',
    expire_time DATETIME COMMENT '默认create_time+72h，用户下载后更新为now()+1h',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP
);
```

### 5.4 发布

```sql
CREATE TABLE t_publish_account (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    platform VARCHAR(20) NOT NULL COMMENT 'DOUYIN/KUAISHOU/WECHAT_CHANNEL/XIAOHONGSHU',
    platform_account_id VARCHAR(100),
    access_token VARCHAR(500),
    refresh_token VARCHAR(500),
    token_expire_time DATETIME,
    status VARCHAR(20) DEFAULT 'ACTIVE',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_user_platform_account (user_id, platform, platform_account_id)
);

CREATE TABLE t_publish_task (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    trace_id VARCHAR(64) NOT NULL,
    compose_work_id BIGINT NOT NULL,
    publish_account_id BIGINT NOT NULL,
    publish_title VARCHAR(200),
    hashtags VARCHAR(300),
    publish_mode VARCHAR(10) COMMENT 'MANUAL/AUTO',
    platform_post_id VARCHAR(100),
    status VARCHAR(20) DEFAULT 'PENDING' COMMENT 'PENDING/PUBLISHING/REVIEWING/SUCCESS/FAILED',
    fail_reason VARCHAR(500),
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP
);
```

### 5.5 任务队列

```sql
CREATE TABLE t_task_job (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    task_type VARCHAR(30) NOT NULL,
    biz_id VARCHAR(64) NOT NULL,
    trace_id VARCHAR(64) NOT NULL,
    payload_json TEXT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    priority INT DEFAULT 5,
    retry_count INT DEFAULT 0,
    max_retry INT DEFAULT 3,
    next_retry_time DATETIME,
    worker_id VARCHAR(50),
    version INT DEFAULT 0 COMMENT '乐观锁，防重复消费',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_status_type (status, task_type),
    INDEX idx_trace (trace_id)
);

CREATE TABLE t_task_log (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    task_id BIGINT NOT NULL,
    attempt_no INT NOT NULL,
    result VARCHAR(20),
    error_message TEXT,
    cost_ms INT,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_task (task_id)
);
```

---

## 6. 自研任务队列设计

### 6.1 核心模型

本地消息表（MySQL）+ Redis 即时队列 + Redis ZSet 延迟队列，三层保障任务不丢失。

```
业务 Service（同一DB事务内）
  → 写 t_task_job(PENDING) + 写业务表
  → 事务提交后（TransactionSynchronizationManager 回调）
  → LPUSH jobId 到 Redis task:queue:{taskType}

Worker（BRPOP 阻塞拉取）
  → CAS UPDATE status='RUNNING' WHERE status='PENDING' AND version=?
  → 执行 TaskHandler.execute()（必须幂等）
  → 成功：markSuccess → 自动模式下级联 enqueue 下一阶段
  → 失败：指数退避写入 task:delay ZSet

DelayScheduler（每秒扫描）
  → ZRANGEBYSCORE task:delay:{taskType} 0 now()
  → 到期任务 LPUSH 回即时队列

TaskSweeperJob（每分钟兜底）
  → 扫描 PENDING/RUNNING 超过阈值但无心跳的任务 → 重新入队
```

### 6.2 关键接口

```java
public interface TaskQueueService {
    void enqueue(TaskJob job);
    void markSuccess(Long jobId, String resultJson);
    void markFailed(Long jobId, String errorMessage);
}

public interface TaskHandler {
    boolean supports(String taskType);
    String execute(TaskJob job) throws TaskExecutionException;
}
```

### 6.3 自动模式级联

`t_content_draft.pipeline_mode = AUTO` 时，每个 TaskHandler 成功后读取 Pipeline 配置自动派生下一阶段任务：

```
CONTENT_REWRITE → VOICE_GEN → AVATAR_GEN → COMPOSE → PUBLISH
```

---

## 7. 第三方解耦设计

### 7.1 AI 能力网关（全部占位，等配置）

```java
public interface TextGenerationProvider { String rewrite(String text, String language, int wordCount); }
public interface LegalReviewProvider    { LegalReviewResult review(String text); }
public interface VoiceCloneProvider     { String cloneVoice(String audioUrl); String synthesize(String voiceId, String text, String emotion, double speed, String language); }
public interface AvatarGenerationProvider { String generate(String avatarId, String audioUrl); }
```

开发阶段全部由 `MockXxxProvider` 实现，返回固定假数据。
配置示例（每个 AI 单独一组，统一占位）：

```yaml
ai:
  text-generation:
    default-provider: mock
    providers:
      mock:
        api-key: mock-key
        endpoint: mock
      qwen:          # 等账号就绪后填入
        api-key: ${QWEN_API_KEY:}
        endpoint: ${QWEN_ENDPOINT:}
  voice-clone:
    default-provider: mock
    providers:
      mock:
        api-key: mock-key
        endpoint: mock
      provider-a:    # 等账号就绪后填入
        api-key: ${TTS_API_KEY:}
        endpoint: ${TTS_ENDPOINT:}
  avatar-generation:
    default-provider: mock
    providers:
      mock:
        api-key: mock-key
        endpoint: mock
      provider-b:
        api-key: ${AVATAR_API_KEY:}
        endpoint: ${AVATAR_ENDPOINT:}
  legal-review:
    default-provider: mock
    providers:
      mock:
        api-key: mock-key
        endpoint: mock
```

### 7.2 发布平台适配器

```java
public interface PublishPlatformAdapter {
    PlatformType getPlatformType();
    String authorize(String authCode);
    void refreshTokenIfNeeded(PublishAccount account);
    String uploadVideo(PublishAccount account, String videoUrl);
    String publish(PublishAccount account, PublishContent content);
    PublishStatus queryStatus(PublishAccount account, String platformPostId);
}
```

四平台各一个实现类，Phase 9 先实现一个真实平台，其余 `MockPublishAdapter` 占位。

### 7.3 套餐与活动配置（application.yml）

所有套餐价格和营销活动在配置文件中维护，不写死在代码或数据库初始脚本里。
应用启动时由 `MembershipDataInitializer`（`ApplicationRunner`）读取配置，**按 code 做 upsert**（存在则更新，不存在则插入），保证配置与数据库始终同步。

```yaml
membership:
  plans:
    - code: ANNUAL              # 唯一标识，程序内用此值关联，不用自增ID
      name: 年度会员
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
```

修改价格或新增套餐只需改配置文件重启服务，无需改代码或手动执行 SQL。

### 7.4 支付封装

```java
public interface PaymentProvider {
    PayOrderResult createOrder(PayOrderRequest request);
    boolean verifyCallback(Map<String, String> params);
}
```

- `MockPaymentProvider`：回调接口直接返回支付成功，`is_mock_pay=1`
- `WechatPaymentProvider` / `AlipayPaymentProvider`：账号就绪后接入
- 配置项 `pay.mock.enabled=false` 全局禁用 Mock，生产环境必须关闭

---

## 8. 文件存储与清理

### 8.1 本地存储配置

```yaml
local:
  storage:
    base-path: /data/media          # 云服务器挂载目录
    url-prefix: /media              # Nginx 伺服前缀
```

### 8.2 TTL 清理策略

| 文件类型 | expire_time 规则 | 备注 |
|---|---|---|
| 中间文件（voice_clip / avatar_clip） | create_time + 24h，下游成功后重置 | 合成完成后中间产物无用 |
| 成片（compose_work） | create_time + 72h | 给用户足够下载窗口 |
| 用户触发下载 | now() + 1h | 提前回收 |
| 用户主动上传素材 | NULL（永不过期） | 用户资产不自动删 |

`MediaCleanupJob`（`@Scheduled(fixedDelay = 3600000)`）每小时扫描 expire_time < now() 的记录，删除本地文件后逻辑删除记录。

---

## 9. 多语言支持

| 层次 | 实现 |
|---|---|
| 内容层 | `t_content_draft.language` 驱动文案改写 prompt 语言 |
| 声音层 | `VoiceCloneProvider.synthesize()` 传入 language，音色需声明 supported_languages |
| 字幕层 | `t_compose_work.subtitle_language`，渲染引擎支持 RTL（阿拉伯语/希伯来语） |
| 前端 | 工作台内容构思步骤加"目标语言"下拉（zh/en/ja/ko/es/fr 等） |

---

## 10. 会员与订单核心规则

```
Membership.extend(totalMonths):
  base = expireTime > now() ? expireTime : now()
  expireTime = base + totalMonths 个月

下单流程:
  1. 查询命中的有效 PromotionRule（validFrom <= now <= validTo，enabled=1，用户未超限）
  2. 创建订单：paidMonths=12，giftMonths=命中?12:0，amount=套餐价（不打折）
  3. 调支付 → 回调验签（pay_trade_no 唯一索引幂等）→ extend(12+giftMonths)
  4. 失效 cache:membership:{userId}
```

---

## 11. API 概览

```
认证：     POST /api/auth/register  /api/auth/login   GET /api/auth/me
会员订单： GET /api/membership/plans  POST /api/membership/orders
支付回调： POST /api/pay/notify/wechat  /api/pay/notify/alipay  /api/pay/notify/mock
素材：     POST /api/material/upload  GET /api/material/list
AI档案：   POST /api/voice-profile/clone  POST /api/avatar-profile/create
内容链路： POST /api/content/parse  /{id}/rewrite  /{id}/legal-review
生成链路： POST /api/voice/{contentId}/generate  /api/avatar/{voiceClipId}/generate
合成发布： POST /api/compose/{avatarClipId}/generate  POST /api/publish/tasks
任务中心： GET /api/task/trace/{traceId}
管理后台： GET/PUT /api/admin/users  /api/admin/orders  GET/POST /api/admin/promotions
```

---

## 12. 代码规范（硬性约束）

1. **注释**：每个类、每个 public 方法写中文 Javadoc，说明"做什么 + 为什么"
2. **解耦**：相同逻辑模式出现 ≥3 次必须抽接口 + 工厂/策略模式
3. **分层**：`acf-domain` 禁止任何 Spring/MyBatis/Redis import
4. **配置**：所有第三方 Key 在 `application-{profile}.yml` 按 provider 分组，不进 git
5. **幂等**：所有 TaskHandler 和支付回调必须显式处理重复调用
6. **稳定性**：全局异常不暴露堆栈，所有外部调用设超时，重试有退避

---

## 13. 开发 Phase 计划

| Phase | 内容 | 验收标准 |
|---|---|---|
| 0 | Maven 骨架 + Docker Compose(mysql+redis) + 全部 DDL + 统一响应/异常 | docker-compose up 后所有表建好，/api/health 返回正常 |
| 1 | 用户注册/登录/JWT | 注册登录，带 token 访问受保护接口 |
| 2 | 会员订单：套餐查询、下单、Mock 支付回调、Membership.extend、活动引擎 | Mock 支付后会员时长正确叠加，买一送一可配置验证 |
| 3 | 管理后台：用户列表、订单列表、活动 CRUD、人工调整时长 | 管理员可完整操作 |
| 4 | 任务队列：TaskQueueService + Worker + DelayScheduler + Sweeper + 任务中心接口 | 模拟任务跑通 PENDING→RUNNING→SUCCESS/FAILED，自动重试与死信可验证 |
| 5 | 内容模块：视频解析 + 文案改写 + 法务审核（全 Mock Provider），多语言参数传递 | 提交文案异步产出改写结果 |
| 6 | 声音模块：声音克隆档案 + TTS 合成（Mock Provider），language 参数 | 克隆音色，生成配音，在线试听 |
| 7 | 形象模块：数字人档案 + 口播视频生成（Mock Provider） | 选形象+配音生成视频 |
| 8 | 成片模块：字幕/BGM/模板合成（FFmpeg 封装）+ 多语言字幕 + 发布文案生成 | 合成带字幕 BGM 的成片并预览 |
| 9 | 发布模块：四平台适配器（一个真实 + 三个 Mock）+ 发布任务流转 | 至少一平台真实发布成功 |
| 10 | 前端 PC 工作台 + 移动端会员/任务页 + MediaCleanupJob + Nginx + HTTPS | 全流程 PC 端走通，移动端会员购买走通 |
