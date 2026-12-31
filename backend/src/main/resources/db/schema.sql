-- ==========================================================
--  OpsMind 智能 IT 运维工单管理系统  MySQL 8 建表脚本
--  作者：第 X 组
-- ==========================================================
CREATE DATABASE IF NOT EXISTS opsmind DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE opsmind;

-- 1. 用户表
DROP TABLE IF EXISTS sys_user;
CREATE TABLE sys_user (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    username    VARCHAR(50)  NOT NULL COMMENT '登录账号',
    password    VARCHAR(64)  NOT NULL COMMENT '密码(MD5)',
    real_name   VARCHAR(50)  NOT NULL COMMENT '姓名',
    role        VARCHAR(20)  NOT NULL DEFAULT 'USER' COMMENT '角色 ADMIN/ENGINEER/USER',
    dept        VARCHAR(50)           DEFAULT NULL COMMENT '所属部门',
    skills      VARCHAR(200)          DEFAULT NULL COMMENT '技能标签(运维人员)',
    phone       VARCHAR(20)           DEFAULT NULL COMMENT '手机号',
    email       VARCHAR(100)          DEFAULT NULL COMMENT '邮箱',
    status      TINYINT      NOT NULL DEFAULT 1 COMMENT '1启用 0禁用',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_username (username)
) ENGINE = InnoDB COMMENT '用户表';

-- 2. 工单表
DROP TABLE IF EXISTS ticket;
CREATE TABLE ticket (
    id            BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    ticket_no     VARCHAR(32) NOT NULL COMMENT '工单编号',
    title         VARCHAR(200) NOT NULL COMMENT '工单标题',
    description   TEXT COMMENT '故障描述',
    category      VARCHAR(30)          DEFAULT 'OTHER' COMMENT '故障类型 NETWORK/PRINTER/SOFTWARE/ACCOUNT/HARDWARE/OTHER',
    priority      VARCHAR(10)          DEFAULT 'MEDIUM' COMMENT '优先级 HIGH/MEDIUM/LOW',
    status        VARCHAR(20)          DEFAULT 'PENDING' COMMENT '状态 PENDING/ASSIGNED/RESOLVED/CLOSED/CANCELED',
    source        VARCHAR(20)          DEFAULT 'MANUAL' COMMENT '来源 AI/MANUAL',
    reporter_id   BIGINT COMMENT '报障人ID',
    reporter_name VARCHAR(50) COMMENT '报障人',
    engineer_id   BIGINT COMMENT '处理人ID',
    engineer_name VARCHAR(50) COMMENT '处理人',
    dept          VARCHAR(50) COMMENT '处理部门',
    ai_summary    TEXT COMMENT 'AI 故障摘要',
    ai_solution   TEXT COMMENT 'AI 建议方案',
    solution      TEXT COMMENT '人工解决方案',
    ai_resolved   TINYINT     NOT NULL DEFAULT 0 COMMENT 'AI 是否自助解决 1是',
    session_id    BIGINT COMMENT '来源会话ID',
    attachment_name VARCHAR(255) COMMENT '附件原始文件名',
    attachment_path VARCHAR(500) COMMENT '附件相对路径 ticket/xxx',
    attachment_type VARCHAR(20) COMMENT 'IMAGE 图片 / FILE 文档',
    score         INT COMMENT '满意度评分 1-5',
    remark        VARCHAR(500) COMMENT '评价内容',
    create_time   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    assign_time   DATETIME COMMENT '派单时间',
    finish_time   DATETIME COMMENT '解决时间',
    close_time    DATETIME COMMENT '关闭时间',
    update_time   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted       TINYINT     NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_ticket_no (ticket_no),
    KEY idx_status (status),
    KEY idx_reporter (reporter_id),
    KEY idx_engineer (engineer_id)
) ENGINE = InnoDB COMMENT '工单表';

-- 3. 工单流转记录表
DROP TABLE IF EXISTS ticket_record;
CREATE TABLE ticket_record (
    id            BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    ticket_id     BIGINT      NOT NULL COMMENT '工单ID',
    action        VARCHAR(30) NOT NULL COMMENT '动作 CREATE/ASSIGN/ACCEPT/RESOLVE/CLOSE/CANCEL/COMMENT/EVALUATE',
    from_status   VARCHAR(20) COMMENT '原状态',
    to_status     VARCHAR(20) COMMENT '新状态',
    content       TEXT COMMENT '处理说明',
    operator_id   BIGINT COMMENT '操作人ID',
    operator_name VARCHAR(50) COMMENT '操作人',
    create_time   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
    PRIMARY KEY (id),
    KEY idx_ticket (ticket_id)
) ENGINE = InnoDB COMMENT '工单流转记录';

-- 4. 知识文档表（上传文档 + AI 沉淀知识）
DROP TABLE IF EXISTS kb_document;
CREATE TABLE kb_document (
    id               BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    title            VARCHAR(200) NOT NULL COMMENT '知识标题',
    kind             VARCHAR(20)  NOT NULL DEFAULT 'FILE' COMMENT 'FILE上传文件 DIGEST沉淀知识',
    category         VARCHAR(30)           DEFAULT 'OTHER' COMMENT '知识分类',
    file_name        VARCHAR(255) COMMENT '原始文件名',
    file_path        VARCHAR(500) COMMENT '存储路径',
    file_type        VARCHAR(20) COMMENT '文件类型',
    file_size        BIGINT COMMENT '文件大小(字节)',
    content          MEDIUMTEXT COMMENT '解析后的全文',
    chunk_count      INT          NOT NULL DEFAULT 0 COMMENT '分块数量',
    status           VARCHAR(20)  NOT NULL DEFAULT 'PROCESSING' COMMENT 'PROCESSING/ONLINE/REVIEWING/REJECTED/FAILED',
    source_ticket_id BIGINT COMMENT '来源工单ID(知识沉淀)',
    uploader_id      BIGINT COMMENT '上传人',
    uploader_name    VARCHAR(50) COMMENT '上传人姓名',
    reviewer_id      BIGINT COMMENT '审核人',
    review_comment   VARCHAR(500) COMMENT '审核意见',
    create_time      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_status (status)
) ENGINE = InnoDB COMMENT '知识库文档表';

-- 5. 知识分块表（与向量库一一对应）
DROP TABLE IF EXISTS kb_chunk;
CREATE TABLE kb_chunk (
    id          BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键',
    doc_id      BIGINT   NOT NULL COMMENT '文档ID',
    chunk_index INT      NOT NULL COMMENT '块序号',
    chunk_level VARCHAR(10)       DEFAULT 'CHILD' COMMENT 'PARENT父块 / CHILD子块',
    parent_id   BIGINT COMMENT '子块所属父块ID',
    section     VARCHAR(200) COMMENT '章节或页标题',
    content     TEXT     NOT NULL COMMENT '块内容',
    token_size  INT COMMENT '字符数',
    vector_id   VARCHAR(64) COMMENT '向量库主键',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_doc (doc_id),
    KEY idx_parent (parent_id)
) ENGINE = InnoDB COMMENT '知识分块表';

-- 9. 用户画像表（跨会话长记忆）
DROP TABLE IF EXISTS user_profile;
CREATE TABLE user_profile (
    id          BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id     BIGINT   NOT NULL COMMENT '用户ID',
    content     TEXT COMMENT '画像内容',
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user (user_id)
) ENGINE = InnoDB COMMENT '用户画像表';

-- 6. 会话表
DROP TABLE IF EXISTS chat_session;
CREATE TABLE chat_session (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id     BIGINT       NOT NULL COMMENT '用户ID',
    title       VARCHAR(100) NOT NULL DEFAULT '新会话' COMMENT '会话标题',
    ticket_id   BIGINT COMMENT '关联工单',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_user (user_id)
) ENGINE = InnoDB COMMENT 'AI 会话表';

-- 7. 会话消息表
DROP TABLE IF EXISTS chat_message;
CREATE TABLE chat_message (
    id           BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    session_id   BIGINT      NOT NULL COMMENT '会话ID',
    role         VARCHAR(20) NOT NULL COMMENT 'user/assistant',
    content      TEXT COMMENT '消息内容',
    references_json TEXT COMMENT '引用的知识来源(JSON)',
    tool_calls   TEXT COMMENT '工具调用记录(JSON)',
    create_time  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_session (session_id)
) ENGINE = InnoDB COMMENT 'AI 会话消息表';

-- 工单派单通知（RabbitMQ 消费后落库，供运维端红点与弹窗）
DROP TABLE IF EXISTS ticket_notice;
CREATE TABLE ticket_notice (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    ticket_id     BIGINT       NOT NULL COMMENT '工单ID',
    ticket_no     VARCHAR(32)  NOT NULL COMMENT '工单编号',
    title         VARCHAR(200) NOT NULL COMMENT '工单标题',
    priority      VARCHAR(10)           DEFAULT NULL COMMENT '优先级',
    engineer_id   BIGINT       NOT NULL COMMENT '接收运维人员ID',
    read_flag     TINYINT      NOT NULL DEFAULT 0 COMMENT '0未读 1已读',
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_engineer_read (engineer_id, read_flag)
) ENGINE = InnoDB COMMENT '工单派单通知';

-- 8. Agent 执行步骤表（用于前端展示执行进度）
DROP TABLE IF EXISTS agent_step;
CREATE TABLE agent_step (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    session_id  BIGINT      NOT NULL COMMENT '会话ID',
    message_id  BIGINT COMMENT '所属回答消息ID',
    step        VARCHAR(50) NOT NULL COMMENT '步骤编码',
    title       VARCHAR(100) NOT NULL COMMENT '步骤名称',
    status      VARCHAR(20) NOT NULL DEFAULT 'DONE' COMMENT 'RUNNING/DONE/FAILED',
    detail      VARCHAR(500) COMMENT '步骤说明',
    cost_ms     INT COMMENT '耗时(毫秒)',
    seq         INT         NOT NULL DEFAULT 0 COMMENT '顺序',
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_session (session_id)
) ENGINE = InnoDB COMMENT 'Agent 执行步骤';
