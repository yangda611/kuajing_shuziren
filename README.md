# AI 短视频内容自动化平台

面向自媒体/企业新媒体运营者的 AI 短视频内容自动化生产 SaaS 工具。输入参考视频链接或一段文案，自动产出可直接发布的口播短视频，一键分发到抖音/快手/视频号/小红书。

## 技术栈

| 层 | 技术 |
|---|---|
| 后端 | Java 17 + Spring Boot 3.2.5 + DDD 分层架构 |
| 数据库 | MySQL 8.0 |
| 缓存/队列 | Redis 7（自研任务队列） |
| ORM | MyBatis-Plus 3.5.5 |
| 鉴权 | Spring Security + JWT |
| 前端 | Vue 3 + TypeScript + Vite + Pinia + Element Plus + GSAP |
| 部署 | Docker Compose |

## 快速开始

### 前置要求

- Docker & Docker Compose
- Node.js 20+（仅前端构建时需要）

### 1. 配置环境变量

```bash
cp .env.example .env
```

编辑 `.env`，填入你的密钥：

```bash
MYSQL_ROOT_PASSWORD=your_mysql_password
REDIS_PASSWORD=your_redis_password
JWT_SECRET=your_256_bit_random_string    # openssl rand -base64 32

# AI 服务商密钥（文本生成/法务审核使用 Agnes AI）
AGNES_API_KEY=sk-xxxxxxxx
AGNES_MODEL_ID=agnes-2.0-flash
AGNES_ENDPOINT=https://apihub.agnes-ai.com/v1/chat/completions
VEO_API_KEY=sk-xxxxxxxx
```

### 2. 构建并启动

```bash
# 构建前端（首次或修改前端后需要）
cd frontend && npm install && npm run build && cd ..

# 一键启动全部服务
docker compose up -d
```

### 3. 访问

打开 `http://localhost`，注册账号即可使用。

管理员账号：`15656561521`（注册时使用此手机号即可获得管理后台权限）

## 架构

### 容器拓扑

```
浏览器 → nginx(:80)
           ├── /api/*     → backend-api:8080    (Spring Boot REST API)
           ├── /swagger-ui → backend-api:8080   (API 文档)
           └── /*         → frontend:80         (Vue3 SPA)

backend-api ──→ mysql(:3306)
             ──→ redis(:6379)

backend-worker ──→ mysql, redis  (异步任务消费)
```

### DDD 分层

```
acf-app/           接口层：Controller、DTO、全局异常处理
acf-application/   应用层：用例编排、事务边界
acf-domain/        领域层：聚合根、实体、领域服务（零框架依赖）
acf-infrastructure/基础设施层：MyBatis-Plus、Redis、AI Provider、任务队列
acf-common/        通用：统一返回体、异常、枚举
```

### 核心业务流程

```
用户提交内容 → Content(文案解析/AI改写) → Voice(TTS配音)
→ Avatar(数字人视频) → Compose(字幕/BGM/合成) → Publish(多平台发布)
                                      ↓
                              TaskQueue(自研任务队列贯穿全流程)
```

## 配置说明

### AI 服务商配置

所有 AI 服务商配置在 `acf-app/src/main/resources/application-dev.yml` 的 `ai:` 段。

```yaml
ai:
  text-generation:          # 文案改写（Agnes AI）
    default-provider: agnes
    providers:
      agnes:
        model-id: agnes-2.0-flash
        api-key: ${AGNES_API_KEY:}
        endpoint: https://apihub.agnes-ai.com/v1/chat/completions

  voice-clone:              # TTS 配音（当前 Mock，待接入真实服务商）
    default-provider: mock

  avatar-generation:        # 数字人生成（当前 Veo 3.1）
    default-provider: mock
    providers:
      veo:
        model-id: veo3.1-1080p-portrait
        api-key: ${VEO_API_KEY:}
        endpoint: https://openclawroot.com

  legal-review:             # AI 法务审核（Agnes AI）
    default-provider: agnes

  video-parse:              # 视频文案解析（Dify Workflow）
    default-provider: dify
    providers:
      dify:
        model-id: video-to-text
        endpoint: https://api.dify.ai/v1
```

- 将 `default-provider` 从 `mock` 改为真实服务商名即切换
- `api-key` 建议通过环境变量注入，避免写死在配置文件中
- 每类 AI 可配置多个备选服务商，修改 `default-provider` 即可切换

### 会员与套餐配置

```yaml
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
      gift-months: 12             # 买一年送一年
      valid-from: "2026-01-01T00:00:00"
      valid-to: "2026-12-31T23:59:59"
      max-uses-per-user: 1
      enabled: true
```

修改套餐价格只需改配置文件，重启生效，无需改代码。

### 支付配置

```yaml
pay:
  mock:
    enabled: true               # 开发环境启用 Mock 支付，生产环境改为 false
  wechat:
    mch-id: ${WECHAT_MCH_ID:}   # 微信支付商户号
    api-key: ${WECHAT_API_KEY:}
  alipay:
    app-id: ${ALIPAY_APP_ID:}   # 支付宝应用 ID
    private-key: ${ALIPAY_PRIVATE_KEY:}
```

## API 概览

| 模块 | 端点 | 说明 |
|---|---|---|
| 认证 | `POST /api/auth/register` | 手机号注册 |
| | `POST /api/auth/login` | 登录获取 JWT |
| | `GET /api/auth/me` | 当前用户信息 |
| 会员 | `GET /api/membership/plans` | 套餐列表 |
| | `POST /api/membership/orders` | 创建订单 |
| | `GET /api/membership/me` | 我的会员状态 |
| 内容 | `POST /api/content/parse` | 解析视频/输入文案 |
| 声音 | `POST /api/voice/{draftId}/generate` | 生成配音 |
| 形象 | `POST /api/avatar/{clipId}/generate` | 生成数字人视频 |
| 合成 | `POST /api/compose/{clipId}/generate` | 合成成片 |
| 发布 | `POST /api/publish/tasks` | 创建发布任务 |
| 任务 | `GET /api/task/trace/{traceId}` | 查询流水线进度 |
| 管理 | `GET /api/admin/users` | 用户管理 |
| | `GET /api/admin/orders` | 订单管理 |

Swagger 文档：`http://localhost/swagger-ui.html`

## 开发指南

### 本地开发

```bash
# 启动基础设施
docker compose up -d mysql redis

# 启动后端（开发 profile，热重载）
cd acf-app && mvn spring-boot:run -Dspring-boot.run.profiles=dev

# 启动前端（Vite 开发服务器）
cd frontend && npm run dev
```

### 运行测试

```bash
mvn test     # 84 个测试，全部通过
```

### 目录结构

```
├── acf-app/                  # 启动模块 + Controller
├── acf-application/          # 应用服务层
├── acf-domain/               # 领域层（纯 Java，零框架依赖）
├── acf-infrastructure/       # 基础设施层（MyBatis-Plus、Redis、AI Provider）
├── acf-common/               # 通用模块（Result、异常、枚举）
├── frontend/                 # Vue3 前端
│   └── src/
│       ├── views/            # 页面组件
│       │   ├── workbench/    # 工作台 5 步流水线
│       │   ├── admin/        # 管理后台
│       │   └── ...
│       ├── api/              # API 封装
│       ├── store/            # Pinia 状态管理
│       └── styles/           # 主题 + 全局样式
├── nginx/                    # Nginx 反向代理配置
├── sql/init/                 # DDL 初始化脚本（16 张表）
├── docker-compose.yml        # 7 容器编排
└── .env.example              # 环境变量模板
```

## 发布平台配置

支持 4 个平台的浏览器自动化发布（Playwright + Cookie 认证）：

1. 在浏览器登录抖音/快手/视频号/小红书
2. F12 → Application → Cookies → 导出 JSON
3. 调用 `POST /api/publish/accounts/{id}/cookies` 导入
4. 创建发布任务，后端自动用 Playwright 完成发布

## 文件生命周期

| 文件类型 | 保留时长 | 说明 |
|---|---|---|
| 中间文件（配音、口播片段） | 下一阶段成功后 24h | 合成完成后自动清理 |
| 成片（最终视频） | 创建后 72h | 给用户足够下载窗口 |
| 用户下载后 | 1h 后清理 | 提前回收空间 |
| 用户上传素材 | 永不过期 | 用户资产 |

清理由 `MediaCleanupJob`（每小时执行）自动完成，适配 40GB 云服务器硬盘。

## License

Private — All rights reserved.
