CREATE TABLE IF NOT EXISTS t_user (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    phone VARCHAR(20) UNIQUE NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    nickname VARCHAR(50),
    avatar VARCHAR(255),
    status TINYINT DEFAULT 1,
    role VARCHAR(20) NOT NULL DEFAULT 'USER',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    deleted TINYINT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS t_membership_plan (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    code VARCHAR(50) UNIQUE NOT NULL,
    name VARCHAR(50) NOT NULL,
    price DECIMAL(10,2) NOT NULL,
    duration_months INT NOT NULL,
    status TINYINT DEFAULT 1,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS t_membership (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL UNIQUE,
    expire_time DATETIME,
    status TINYINT DEFAULT 0,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS t_membership_order (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_no VARCHAR(32) UNIQUE NOT NULL,
    user_id BIGINT NOT NULL,
    plan_id BIGINT,
    promotion_id BIGINT,
    amount DECIMAL(10,2) NOT NULL,
    paid_months INT NOT NULL,
    gift_months INT DEFAULT 0,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    pay_channel VARCHAR(20),
    pay_trade_no VARCHAR(64),
    pay_time DATETIME,
    is_mock_pay TINYINT DEFAULT 0,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_user (user_id),
    UNIQUE INDEX idx_pay_trade_no (pay_trade_no)
);

CREATE TABLE IF NOT EXISTS t_promotion_rule (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    code VARCHAR(50) UNIQUE NOT NULL,
    applicable_plan_code VARCHAR(50) NOT NULL,
    gift_months INT NOT NULL,
    valid_from DATETIME NOT NULL,
    valid_to DATETIME NOT NULL,
    max_uses_per_user INT DEFAULT 1,
    enabled TINYINT DEFAULT 1,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP
);

MERGE INTO t_membership_plan (code, name, price, duration_months, status) KEY(code) VALUES ('ANNUAL', '年度会员', 1980.00, 12, 1);

MERGE INTO t_promotion_rule (code, applicable_plan_code, gift_months, valid_from, valid_to, max_uses_per_user, enabled) KEY(code) VALUES ('BUY1GET1_2026', 'ANNUAL', 12, '2026-01-01T00:00:00', '2026-12-31T23:59:59', 1, 1);

CREATE TABLE IF NOT EXISTS t_task_job (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT,
    task_type VARCHAR(30) NOT NULL,
    biz_id VARCHAR(64) NOT NULL,
    trace_id VARCHAR(64) NOT NULL,
    payload_json TEXT NOT NULL,
    result_json TEXT,
    error_message TEXT,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    priority INT DEFAULT 5,
    retry_count INT DEFAULT 0,
    max_retry INT DEFAULT 3,
    next_retry_time DATETIME,
    worker_id VARCHAR(50),
    version INT DEFAULT 0,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_task_user_type_status (user_id, task_type, status)
);

CREATE TABLE IF NOT EXISTS t_task_log (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    task_id BIGINT NOT NULL,
    attempt_no INT NOT NULL,
    result VARCHAR(20),
    error_message TEXT,
    cost_ms INT,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS t_content_draft (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    trace_id VARCHAR(64) NOT NULL,
    source_type VARCHAR(20),
    reference_url VARCHAR(500),
    video_title VARCHAR(500),
    author VARCHAR(255),
    raw_text TEXT,
    rewritten_text TEXT,
    optimization_platform VARCHAR(30),
    legal_review_status VARCHAR(20),
    legal_review_comment TEXT,
    language VARCHAR(10) DEFAULT 'zh',
    word_count INT,
    pipeline_mode VARCHAR(10) DEFAULT 'MANUAL',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    deleted TINYINT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS t_material (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    owner_user_id BIGINT,
    type VARCHAR(20) NOT NULL,
    scope VARCHAR(20) NOT NULL DEFAULT 'USER',
    category VARCHAR(80),
    display_name VARCHAR(100),
    url VARCHAR(500) NOT NULL,
    storage_key VARCHAR(500),
    bucket VARCHAR(100),
    size_bytes BIGINT,
    etag VARCHAR(120),
    mime_type VARCHAR(100),
    thumbnail_url VARCHAR(500),
    status VARCHAR(20) NOT NULL DEFAULT 'ONLINE',
    sort_order INT DEFAULT 0,
    tags VARCHAR(500),
    duration_seconds INT,
    expire_time DATETIME,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    deleted TINYINT DEFAULT 0,
    INDEX idx_user_type (user_id, type),
    INDEX idx_storage_key_scope (storage_key, scope)
);

CREATE TABLE IF NOT EXISTS t_material_quota (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL UNIQUE,
    avatar_video_limit INT NOT NULL DEFAULT 1,
    audio_limit INT NOT NULL DEFAULT 3,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS t_voice_profile (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    name VARCHAR(50),
    source_material_id BIGINT,
    supported_languages VARCHAR(100) DEFAULT 'zh',
    provider VARCHAR(30),
    provider_voice_id VARCHAR(500),
    status VARCHAR(20) DEFAULT 'READY',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    deleted TINYINT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS t_voice_clip (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    trace_id VARCHAR(64) NOT NULL,
    content_draft_id BIGINT NOT NULL,
    voice_profile_id BIGINT NOT NULL,
    emotion VARCHAR(20),
    emotion_weight DECIMAL(3,2) DEFAULT 1.0,
    speed DECIMAL(3,2) DEFAULT 1.0,
    language VARCHAR(10),
    audio_url VARCHAR(500),
    status VARCHAR(20) DEFAULT 'PENDING',
    expire_time DATETIME,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS t_avatar_profile (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    name VARCHAR(50),
    source_material_id BIGINT,
    provider VARCHAR(30),
    provider_avatar_id VARCHAR(100),
    status VARCHAR(20) DEFAULT 'READY',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    deleted TINYINT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS t_avatar_clip (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    trace_id VARCHAR(64) NOT NULL,
    voice_clip_id BIGINT NOT NULL,
    avatar_profile_id BIGINT NOT NULL,
    video_url VARCHAR(500),
    status VARCHAR(20) DEFAULT 'PENDING',
    expire_time DATETIME,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS t_compose_work (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    trace_id VARCHAR(64) NOT NULL,
    avatar_clip_id BIGINT NOT NULL,
    cover_title VARCHAR(100),
    cover_subtitle VARCHAR(100),
    subtitle_text TEXT,
    subtitle_language VARCHAR(10) DEFAULT 'zh',
    bgm_material_id BIGINT,
    template_code VARCHAR(50),
    smart_clip_enabled TINYINT DEFAULT 0,
    final_video_url VARCHAR(500),
    status VARCHAR(20) DEFAULT 'PENDING',
    expire_time DATETIME,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS t_publish_account (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    platform VARCHAR(20) NOT NULL,
    platform_account_id VARCHAR(100),
    access_token VARCHAR(500),
    refresh_token VARCHAR(500),
    token_expire_time DATETIME,
    cookies_json TEXT,
    status VARCHAR(20) DEFAULT 'ACTIVE',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_user_platform_account (user_id, platform, platform_account_id)
);

CREATE TABLE IF NOT EXISTS t_publish_task (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    trace_id VARCHAR(64) NOT NULL,
    compose_work_id BIGINT NOT NULL,
    publish_account_id BIGINT NOT NULL,
    publish_title VARCHAR(200),
    hashtags VARCHAR(300),
    publish_mode VARCHAR(10),
    platform_post_id VARCHAR(100),
    status VARCHAR(20) DEFAULT 'PENDING',
    fail_reason VARCHAR(500),
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_trace (trace_id)
);

INSERT INTO t_avatar_profile (user_id, name, provider, provider_avatar_id, status) VALUES (1, '测试数字人形象', 'MOCK', 'MOCK_AVATAR_ID_SEED', 'READY');
