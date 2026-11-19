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
