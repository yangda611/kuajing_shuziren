-- ============================================================
-- AI Content Factory — 完整 DDL（17 张表，t_publish_account 含 cookies_json）
-- 设计要求：
--   - 引擎 InnoDB
--   - 字符集 utf8mb4
--   - CREATE TABLE IF NOT EXISTS (幂等可重复执行)
--   - 逻辑删除字段 deleted
--   - create_time / update_time 审计字段
--   - t_membership_plan 按 code 关联，非自增 id
-- ============================================================

-- ========== 1. 用户与会员（5 表） ==========

CREATE TABLE IF NOT EXISTS t_user (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    phone VARCHAR(20) UNIQUE NOT NULL COMMENT '手机号登录账号',
    password_hash VARCHAR(100) NOT NULL COMMENT 'BCrypt加密密码',
    nickname VARCHAR(50),
    avatar VARCHAR(255),
    status TINYINT DEFAULT 1 COMMENT '1正常 0禁用',
    role VARCHAR(20) NOT NULL DEFAULT 'USER' COMMENT 'USER/ADMIN/SUPER_ADMIN',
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

-- ========== 2. 素材与AI档案（3 表） ==========

CREATE TABLE IF NOT EXISTS t_material (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    owner_user_id BIGINT,
    type VARCHAR(20) NOT NULL COMMENT 'VIDEO/AUDIO/IMAGE',
    scope VARCHAR(20) NOT NULL DEFAULT 'USER' COMMENT 'OFFICIAL/USER',
    category VARCHAR(80) COMMENT '素材分类',
    display_name VARCHAR(100) COMMENT '展示名称',
    url VARCHAR(500) NOT NULL COMMENT '文件相对路径或CDN地址',
    storage_key VARCHAR(500) COMMENT '对象存储Key',
    bucket VARCHAR(100) COMMENT '存储桶',
    size_bytes BIGINT COMMENT '文件大小',
    etag VARCHAR(120) COMMENT '对象ETag',
    mime_type VARCHAR(100) COMMENT 'MIME类型',
    thumbnail_url VARCHAR(500) COMMENT '预览封面URL',
    status VARCHAR(20) NOT NULL DEFAULT 'ONLINE' COMMENT 'DRAFT/ONLINE/OFFLINE',
    sort_order INT DEFAULT 0,
    tags VARCHAR(500),
    duration_seconds INT,
    expire_time DATETIME COMMENT 'NULL=永不过期（用户主动上传的素材）',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted TINYINT DEFAULT 0,
    INDEX idx_user_type (user_id, type),
    INDEX idx_owner_scope_type (owner_user_id, scope, type),
    INDEX idx_scope_status_type (scope, status, type),
    INDEX idx_etag_scope (etag, scope),
    INDEX idx_storage_key_scope (storage_key, scope)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='素材表';

CREATE TABLE IF NOT EXISTS t_material_quota (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL UNIQUE,
    avatar_video_limit INT NOT NULL DEFAULT 1 COMMENT '自定义数字人视频额度',
    audio_limit INT NOT NULL DEFAULT 3 COMMENT '声音克隆音频额度',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户素材额度表';

CREATE TABLE IF NOT EXISTS t_voice_profile (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    name VARCHAR(50) COMMENT '音色名称',
    source_material_id BIGINT COMMENT '克隆来源素材ID',
    supported_languages VARCHAR(100) DEFAULT 'zh' COMMENT '支持语言，逗号分隔',
    provider VARCHAR(30) COMMENT 'TTS服务商标识',
    provider_voice_id VARCHAR(500) COMMENT '服务商侧音色ID',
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

-- ========== 3. 内容流水线（5 表） ==========

CREATE TABLE IF NOT EXISTS t_content_draft (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    trace_id VARCHAR(64) NOT NULL COMMENT '贯穿整条流水线的链路ID',
    source_type VARCHAR(20) COMMENT 'PARSE_VIDEO/TEXT_ONLY/FROM_SCRATCH',
    reference_url VARCHAR(500) COMMENT '参考视频链接',
    video_title VARCHAR(500) COMMENT '视频标题',
    author VARCHAR(255) COMMENT '视频作者',
    raw_text TEXT COMMENT '原始或解析出的文案',
    rewritten_text TEXT COMMENT 'AI改写后的文案',
    optimization_platform VARCHAR(30) COMMENT '文案优化使用的平台专家',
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

-- ========== 4. 发布与任务队列（4 表） ==========

CREATE TABLE IF NOT EXISTS t_publish_account (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    platform VARCHAR(20) NOT NULL COMMENT 'DOUYIN/KUAISHOU/WECHAT_CHANNEL/XIAOHONGSHU',
    platform_account_id VARCHAR(100) COMMENT '平台侧账号ID',
    access_token VARCHAR(500),
    refresh_token VARCHAR(500),
    token_expire_time DATETIME,
    cookies_json TEXT COMMENT '浏览器Cookie JSON数组，用于Playwright自动化登录发布',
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
    user_id BIGINT COMMENT '任务归属用户ID',
    task_type VARCHAR(30) NOT NULL COMMENT 'CONTENT_REWRITE/LEGAL_REVIEW/VOICE_GEN/AVATAR_GEN/COMPOSE/PUBLISH',
    biz_id VARCHAR(64) NOT NULL COMMENT '关联业务对象主键（如content_draft.id）',
    trace_id VARCHAR(64) NOT NULL COMMENT 'Pipeline链路追踪ID',
    payload_json TEXT NOT NULL COMMENT '任务入参JSON',
    result_json TEXT COMMENT '任务成功结果JSON',
    error_message TEXT COMMENT '任务失败原因',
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
    INDEX idx_trace (trace_id),
    INDEX idx_task_user_type_status (user_id, task_type, status)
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
