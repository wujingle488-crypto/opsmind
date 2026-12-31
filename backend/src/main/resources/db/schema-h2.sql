-- OpsMind H2 演示环境建表脚本（MySQL 兼容模式）
DROP TABLE IF EXISTS sys_user;
CREATE TABLE sys_user (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    username    VARCHAR(50) NOT NULL UNIQUE,
    password    VARCHAR(64) NOT NULL,
    real_name   VARCHAR(50) NOT NULL,
    role        VARCHAR(20) DEFAULT 'USER',
    dept        VARCHAR(50),
    skills      VARCHAR(200),
    phone       VARCHAR(20),
    email       VARCHAR(100),
    status      TINYINT DEFAULT 1,
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

DROP TABLE IF EXISTS ticket;
CREATE TABLE ticket (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    ticket_no     VARCHAR(32) NOT NULL UNIQUE,
    title         VARCHAR(200) NOT NULL,
    description   TEXT,
    category      VARCHAR(30) DEFAULT 'OTHER',
    priority      VARCHAR(10) DEFAULT 'MEDIUM',
    status        VARCHAR(20) DEFAULT 'PENDING',
    source        VARCHAR(20) DEFAULT 'MANUAL',
    reporter_id   BIGINT,
    reporter_name VARCHAR(50),
    engineer_id   BIGINT,
    engineer_name VARCHAR(50),
    dept          VARCHAR(50),
    ai_summary    TEXT,
    ai_solution   TEXT,
    solution      TEXT,
    ai_resolved   TINYINT DEFAULT 0,
    session_id    BIGINT,
    attachment_name VARCHAR(255),
    attachment_path VARCHAR(500),
    attachment_type VARCHAR(20),
    score         INT,
    remark        VARCHAR(500),
    create_time   TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    assign_time   TIMESTAMP,
    finish_time   TIMESTAMP,
    close_time    TIMESTAMP,
    update_time   TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    deleted       TINYINT DEFAULT 0
);

DROP TABLE IF EXISTS ticket_notice;
CREATE TABLE ticket_notice (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    ticket_id     BIGINT NOT NULL,
    ticket_no     VARCHAR(32) NOT NULL,
    title         VARCHAR(200) NOT NULL,
    priority      VARCHAR(10),
    engineer_id   BIGINT NOT NULL,
    read_flag     TINYINT DEFAULT 0,
    create_time   TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

DROP TABLE IF EXISTS ticket_record;
CREATE TABLE ticket_record (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    ticket_id     BIGINT NOT NULL,
    action        VARCHAR(30) NOT NULL,
    from_status   VARCHAR(20),
    to_status     VARCHAR(20),
    content       TEXT,
    operator_id   BIGINT,
    operator_name VARCHAR(50),
    create_time   TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

DROP TABLE IF EXISTS kb_document;
CREATE TABLE kb_document (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    title            VARCHAR(200) NOT NULL,
    kind             VARCHAR(20) DEFAULT 'FILE',
    category         VARCHAR(30) DEFAULT 'OTHER',
    file_name        VARCHAR(255),
    file_path        VARCHAR(500),
    file_type        VARCHAR(20),
    file_size        BIGINT,
    content          CLOB,
    chunk_count      INT DEFAULT 0,
    status           VARCHAR(20) DEFAULT 'PROCESSING',
    source_ticket_id BIGINT,
    uploader_id      BIGINT,
    uploader_name    VARCHAR(50),
    reviewer_id      BIGINT,
    review_comment   VARCHAR(500),
    create_time      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_time      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

DROP TABLE IF EXISTS kb_chunk;
CREATE TABLE kb_chunk (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    doc_id      BIGINT NOT NULL,
    chunk_index INT NOT NULL,
    chunk_level VARCHAR(10) DEFAULT 'CHILD',
    parent_id   BIGINT,
    section     VARCHAR(200),
    content     CLOB NOT NULL,
    token_size  INT,
    vector_id   VARCHAR(64),
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

DROP TABLE IF EXISTS user_profile;
CREATE TABLE user_profile (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id     BIGINT NOT NULL,
    content     CLOB,
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

DROP TABLE IF EXISTS chat_session;
CREATE TABLE chat_session (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id     BIGINT NOT NULL,
    title       VARCHAR(100) DEFAULT '新会话',
    ticket_id   BIGINT,
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

DROP TABLE IF EXISTS chat_message;
CREATE TABLE chat_message (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    session_id      BIGINT NOT NULL,
    role            VARCHAR(20) NOT NULL,
    content         CLOB,
    references_json CLOB,
    tool_calls      CLOB,
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

DROP TABLE IF EXISTS agent_step;
CREATE TABLE agent_step (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    session_id  BIGINT NOT NULL,
    message_id  BIGINT,
    step        VARCHAR(50) NOT NULL,
    title       VARCHAR(100) NOT NULL,
    status      VARCHAR(20) DEFAULT 'DONE',
    detail      VARCHAR(500),
    cost_ms     INT,
    seq         INT DEFAULT 0,
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
