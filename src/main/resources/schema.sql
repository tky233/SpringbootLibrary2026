-- ============================================================
--  SpringbootLibrary2026 —— 新增功能表结构
--  说明：
--   1. 原有表（user / book / bookcopy / loan / bookrecommend）由老师提供的
--      librarydb 数据库还原，本项目不修改其结构（JPA 只读取/写入数据）。
--   2. 以下为本项目新增的表，全部使用 CREATE TABLE IF NOT EXISTS，
--      应用启动时由 spring.sql.init 自动执行，可重复运行。
-- ============================================================

-- 附件表：图书封面与相关图片（一本图书可以有 1 张封面 + N 张相关图片）
CREATE TABLE IF NOT EXISTS attachment (
    id          CHAR(36)     NOT NULL COMMENT '主键',
    bizType     VARCHAR(20)  NOT NULL DEFAULT 'BOOK' COMMENT '业务类型：BOOK',
    bizId       CHAR(36)     NOT NULL COMMENT '业务主键（图书 id）',
    imageType   VARCHAR(10)  NOT NULL DEFAULT 'RELATED' COMMENT '图片类型：COVER 封面 / RELATED 相关图片',
    fileName    VARCHAR(255) DEFAULT NULL COMMENT '原始文件名',
    storedName  VARCHAR(255) DEFAULT NULL COMMENT '磁盘存储文件名',
    url         VARCHAR(500) DEFAULT NULL COMMENT '访问地址 /uploads/...',
    contentType VARCHAR(100) DEFAULT NULL COMMENT 'MIME 类型',
    fileSize    BIGINT       DEFAULT NULL COMMENT '文件大小（字节）',
    sortNo      INT          NOT NULL DEFAULT 0 COMMENT '同一本书图片的排序号',
    createTime  DATETIME(3)  DEFAULT NULL,
    updateTime  DATETIME(3)  DEFAULT NULL,
    PRIMARY KEY (id),
    KEY idx_attachment_biz (bizType, bizId),
    KEY idx_attachment_type (bizType, bizId, imageType)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '附件表（图书封面/相关图片）';

-- 预约表：图书无可借副本时预约，副本归还后通知用户
CREATE TABLE IF NOT EXISTS reservation (
    id          CHAR(36)    NOT NULL COMMENT '主键',
    userId      CHAR(36)    NOT NULL COMMENT '预约用户 id',
    bookId      CHAR(36)    NOT NULL COMMENT '预约图书 id',
    status      VARCHAR(10) NOT NULL DEFAULT '等待中' COMMENT '等待中 / 已通知 / 已完成 / 已取消',
    queueNo     INT         DEFAULT NULL COMMENT '预约排队序号',
    notifyTime  DATETIME(3) DEFAULT NULL COMMENT '通知时间',
    finishTime  DATETIME(3) DEFAULT NULL COMMENT '完成/取消时间',
    createTime  DATETIME(3) DEFAULT NULL,
    updateTime  DATETIME(3) DEFAULT NULL,
    PRIMARY KEY (id),
    KEY idx_reservation_book (bookId, status),
    KEY idx_reservation_user (userId, status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '图书预约表';

-- 消息表：预约到书等站内消息，配合 SSE 实时推送前端
CREATE TABLE IF NOT EXISTS notification (
    id         CHAR(36)     NOT NULL COMMENT '主键',
    userId     CHAR(36)     NOT NULL COMMENT '接收用户 id',
    title      VARCHAR(100) NOT NULL COMMENT '消息标题',
    content    VARCHAR(500) NOT NULL COMMENT '消息内容',
    type       VARCHAR(20)  DEFAULT 'SYSTEM' COMMENT '消息类型：RESERVATION/SYSTEM',
    bizId      CHAR(36)     DEFAULT NULL COMMENT '关联业务 id（如预约 id）',
    isRead     BIT(1)       NOT NULL DEFAULT b'0' COMMENT '是否已读',
    createTime DATETIME(3)  DEFAULT NULL,
    updateTime DATETIME(3)  DEFAULT NULL,
    PRIMARY KEY (id),
    KEY idx_notification_user (userId, isRead),
    KEY idx_notification_time (userId, createTime)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '站内消息表';

-- 操作日志表：AOP 切面记录每种操作
CREATE TABLE IF NOT EXISTS operationlog (
    id         CHAR(36)      NOT NULL COMMENT '主键',
    module     VARCHAR(30)   DEFAULT NULL COMMENT '模块：用户/图书/借阅/预约/推荐/统计',
    operation  VARCHAR(50)   DEFAULT NULL COMMENT '操作名称',
    method     VARCHAR(200)  DEFAULT NULL COMMENT '目标方法',
    userId     CHAR(36)      DEFAULT NULL COMMENT '操作人 id',
    username   VARCHAR(50)   DEFAULT NULL COMMENT '操作人姓名',
    role       VARCHAR(20)   DEFAULT NULL COMMENT '操作人角色',
    params     TEXT          DEFAULT NULL COMMENT '请求参数（已脱敏）',
    result     VARCHAR(10)   DEFAULT NULL COMMENT '结果：成功/失败',
    errorMsg   VARCHAR(500)  DEFAULT NULL COMMENT '失败原因',
    ip         VARCHAR(64)   DEFAULT NULL COMMENT '客户端 IP',
    costMs     BIGINT        DEFAULT NULL COMMENT '耗时（毫秒）',
    createTime DATETIME(3)   DEFAULT NULL,
    updateTime DATETIME(3)   DEFAULT NULL,
    PRIMARY KEY (id),
    KEY idx_log_time (createTime),
    KEY idx_log_module (module),
    KEY idx_log_user (username)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = 'AOP 操作日志表';

-- 登录令牌表：前后端分离后使用 Token 认证，登录拦截器校验
CREATE TABLE IF NOT EXISTS user_token (
    id         CHAR(36)    NOT NULL COMMENT '主键',
    token      VARCHAR(64) NOT NULL COMMENT '令牌',
    userId     CHAR(36)    NOT NULL COMMENT '用户 id',
    name       VARCHAR(50) DEFAULT NULL COMMENT '用户姓名（冗余，便于日志）',
    role       VARCHAR(20) DEFAULT NULL COMMENT '角色',
    loginTime  DATETIME(3) DEFAULT NULL COMMENT '登录时间',
    expireTime DATETIME(3) DEFAULT NULL COMMENT '过期时间',
    createTime DATETIME(3) DEFAULT NULL,
    updateTime DATETIME(3) DEFAULT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_token (token),
    KEY idx_token_user (userId)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '登录令牌表';

-- ============================================================
--  作业四（引入大模型实现图书馆智能化）新增结构
--  说明：
--   1. 全部使用 CREATE TABLE IF NOT EXISTS 与「存在性判断 + 动态 ALTER」，
--      可重复执行，不会破坏作业二、作业三已有的表与数据；
--   2. knowledge：图书馆管理规则知识库（规则文档拆分后的知识块 + 向量）；
--   3. ai_chatlog：AI 助手会话日志（问题、回答、命中资料、相关度、反馈）；
--   4. book 表补充 tags（AI 标签）、location（书架位置）、embedding（语义向量）三列。
-- ============================================================

-- 知识库表：一行 = 一条规则知识块，embedding 存「空间|向量」，keywords 存同义关键词
CREATE TABLE IF NOT EXISTS knowledge (
    id         CHAR(36)      NOT NULL COMMENT '主键',
    title      VARCHAR(60)   DEFAULT NULL COMMENT '知识块标题（规则名）',
    content    VARCHAR(1500) DEFAULT NULL COMMENT '规则原文',
    keywords   VARCHAR(500)  DEFAULT NULL COMMENT '同义关键词（空格分隔）',
    section    VARCHAR(80)   DEFAULT NULL COMMENT '所属章节 key|标题',
    source     VARCHAR(20)   DEFAULT 'RULE' COMMENT '来源：RULE 规则文档',
    embedding  TEXT          NULL COMMENT '语义向量',
    createTime DATETIME(3)   DEFAULT NULL,
    updateTime DATETIME(3)   DEFAULT NULL,
    PRIMARY KEY (id),
    KEY idx_knowledge_title (title),
    KEY idx_knowledge_source (source)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = 'AI 知识库（图书馆规则）';

-- AI 助手会话日志表
CREATE TABLE IF NOT EXISTS ai_chatlog (
    id           CHAR(36)      NOT NULL COMMENT '主键',
    sessionId    VARCHAR(64)   DEFAULT NULL COMMENT '会话标识',
    userId       CHAR(36)      DEFAULT NULL COMMENT '用户 id',
    username     VARCHAR(50)   DEFAULT NULL COMMENT '用户姓名',
    role         VARCHAR(20)   DEFAULT NULL COMMENT '用户角色',
    question     VARCHAR(500)  DEFAULT NULL COMMENT '用户问题',
    answer       VARCHAR(2000) DEFAULT NULL COMMENT 'AI 回答',
    intent       VARCHAR(20)   DEFAULT NULL COMMENT '意图：BOOK/RULE/CHAT/UNKNOWN',
    grounded     BIT(1)        DEFAULT b'1' COMMENT '是否基于资料回答',
    usedAi       BIT(1)        DEFAULT b'0' COMMENT '是否由大模型生成',
    mode         VARCHAR(80)   DEFAULT NULL COMMENT '运行模式',
    topScore     DOUBLE        DEFAULT NULL COMMENT '最高相关度',
    sources      VARCHAR(1500) DEFAULT NULL COMMENT '命中的资料（JSON）',
    costMs       BIGINT        DEFAULT NULL COMMENT '耗时（毫秒）',
    feedback     VARCHAR(20)   DEFAULT NULL COMMENT '反馈：LIKE/DISLIKE',
    feedbackNote VARCHAR(300)  DEFAULT NULL COMMENT '反馈备注',
    askTime      DATETIME(3)   DEFAULT NULL COMMENT '提问时间',
    createTime   DATETIME(3)   DEFAULT NULL,
    updateTime   DATETIME(3)   DEFAULT NULL,
    PRIMARY KEY (id),
    KEY idx_ai_log_session (sessionId),
    KEY idx_ai_log_time (createTime),
    KEY idx_ai_log_grounded (grounded)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = 'AI 助手会话日志';

-- ---------- book 表补充 AI 相关列（存在则跳过，可重复执行） ----------
SET @ai_ddl := (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE book ADD COLUMN tags VARCHAR(500) DEFAULT NULL COMMENT ''AI 生成的标签''',
    'SELECT 1')
    FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'book' AND column_name = 'tags');
PREPARE ai_stmt FROM @ai_ddl;
EXECUTE ai_stmt;
DEALLOCATE PREPARE ai_stmt;

SET @ai_ddl := (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE book ADD COLUMN location VARCHAR(80) DEFAULT NULL COMMENT ''存放位置（书架）''',
    'SELECT 1')
    FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'book' AND column_name = 'location');
PREPARE ai_stmt FROM @ai_ddl;
EXECUTE ai_stmt;
DEALLOCATE PREPARE ai_stmt;

SET @ai_ddl := (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE book ADD COLUMN embedding TEXT NULL COMMENT ''语义向量（空间|数值）''',
    'SELECT 1')
    FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'book' AND column_name = 'embedding');
PREPARE ai_stmt FROM @ai_ddl;
EXECUTE ai_stmt;
DEALLOCATE PREPARE ai_stmt;

-- ---------- knowledge 表兼容旧结构与字段加长（存在则跳过） ----------
SET @ai_ddl := (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE knowledge ADD COLUMN keywords VARCHAR(500) DEFAULT NULL COMMENT ''同义关键词''',
    'SELECT 1')
    FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'knowledge' AND column_name = 'keywords');
PREPARE ai_stmt FROM @ai_ddl;
EXECUTE ai_stmt;
DEALLOCATE PREPARE ai_stmt;

SET @ai_ddl := (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE knowledge ADD COLUMN section VARCHAR(80) DEFAULT NULL COMMENT ''所属章节''',
    'SELECT 1')
    FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'knowledge' AND column_name = 'section');
PREPARE ai_stmt FROM @ai_ddl;
EXECUTE ai_stmt;
DEALLOCATE PREPARE ai_stmt;

SET @ai_ddl := (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE knowledge ADD COLUMN source VARCHAR(20) DEFAULT ''RULE'' COMMENT ''来源''',
    'SELECT 1')
    FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'knowledge' AND column_name = 'source');
PREPARE ai_stmt FROM @ai_ddl;
EXECUTE ai_stmt;
DEALLOCATE PREPARE ai_stmt;

SET @ai_ddl := (SELECT IF(COALESCE(MAX(character_maximum_length), 0) < 1500,
    'ALTER TABLE knowledge MODIFY COLUMN content VARCHAR(1500) DEFAULT NULL COMMENT ''规则原文''',
    'SELECT 1')
    FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'knowledge' AND column_name = 'content');
PREPARE ai_stmt FROM @ai_ddl;
EXECUTE ai_stmt;
DEALLOCATE PREPARE ai_stmt;

SET @ai_ddl := (SELECT IF(COALESCE(MAX(character_maximum_length), 0) < 60,
    'ALTER TABLE knowledge MODIFY COLUMN title VARCHAR(60) DEFAULT NULL COMMENT ''知识块标题''',
    'SELECT 1')
    FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'knowledge' AND column_name = 'title');
PREPARE ai_stmt FROM @ai_ddl;
EXECUTE ai_stmt;
DEALLOCATE PREPARE ai_stmt;
