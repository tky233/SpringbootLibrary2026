# SpringbootLibrary2026 数据库 E-R 图

![E-R 图](ER图.png)

> 矢量图：[`ER图.svg`](ER图.svg)（可放大查看，也可直接用浏览器打开）
>
> 上图为作业三的 10 张核心表；作业四新增的 `knowledge`（AI 知识库）、`ai_chatlog`（AI 会话日志）
> 两张表以及 `book` 表的 `tags / location / embedding` 三个列已在下方 Mermaid 源码与表说明中同步更新。

---

## 一、Mermaid 版本（Gitee / GitHub 可直接渲染）

```mermaid
erDiagram
    USER ||--o{ LOAN : "借阅"
    USER ||--o{ BOOKRECOMMEND : "推荐"
    USER ||--o{ RESERVATION : "预约"
    USER ||--o{ NOTIFICATION : "接收消息"
    USER ||--o{ USER_TOKEN : "登录令牌"
    BOOK ||--o{ BOOKCOPY : "包含副本"
    BOOK ||--o{ ATTACHMENT : "封面/相关图片"
    BOOK ||--o{ RESERVATION : "被预约"
    BOOKCOPY ||--o{ LOAN : "借出记录"
    USER ||--o{ AI_CHATLOG : "AI 提问记录"

    USER {
        string id PK
        string name
        string password
        string phone
        string role "单表继承鉴别列"
        string major
        datetime loginTime
        int permissionLevel "管理员"
        date entryTime "管理员"
        string area "操作员"
        string duty "操作员"
        string grade "学生"
        string college "学生/教师"
        string title "教师"
    }

    BOOK {
        string id PK
        string title
        string author
        string type
        string publisher
        int days
        double price
        int stock "可借副本数"
        string status "正常/已废弃"
        string introduction
        string tags "AI 标签（作业四）"
        string location "书架位置（作业四）"
        string embedding "语义向量（作业四）"
    }

    BOOKCOPY {
        string id PK
        string bookId FK
        boolean isBorrowed
    }

    LOAN {
        string id PK
        string bookCopyId FK
        string userId FK
        datetime borrowDate
        datetime returnDate
        datetime dueDate
        string status "未还/已还"
    }

    BOOKRECOMMEND {
        string id PK
        string userId FK
        string bookName
        string author
        string publisher
        double price
        string status "待审核/已通过/已驳回"
        string reason
    }

    ATTACHMENT {
        string id PK
        string bizType "BOOK"
        string bizId "图书 id"
        string imageType "COVER/RELATED"
        string fileName
        string storedName
        string url
        string contentType
        bigint fileSize
        int sortNo
    }

    RESERVATION {
        string id PK
        string userId FK
        string bookId FK
        string status "等待中/已通知/已完成/已取消"
        int queueNo
        datetime notifyTime
        datetime finishTime
    }

    NOTIFICATION {
        string id PK
        string userId FK
        string title
        string content
        string type "RESERVATION/SYSTEM"
        string bizId
        boolean isRead
    }

    OPERATIONLOG {
        string id PK
        string module
        string operation
        string method
        string userId
        string username
        string role
        string params
        string result
        string errorMsg
        string ip
        bigint costMs
    }

    USER_TOKEN {
        string id PK
        string token UK
        string userId FK
        string name
        string role
        datetime loginTime
        datetime expireTime
    }

    KNOWLEDGE {
        string id PK
        string title "规则名"
        string content "规则原文"
        string keywords "同义关键词"
        string section "所属章节"
        string source "RULE"
        string embedding "语义向量"
    }

    AI_CHATLOG {
        string id PK
        string sessionId "会话标识"
        string userId FK
        string username
        string role
        string question
        string answer
        string intent "BOOK/RULE/CHAT"
        boolean grounded "是否基于资料"
        boolean usedAi "是否大模型生成"
        string mode
        double topScore
        string sources "命中资料 JSON"
        bigint costMs
        string feedback "LIKE/DISLIKE"
        datetime askTime
    }
```

---

## 二、实体（表）说明

| 表名 | 中文名 | 说明 | 主键 / 外键 |
| --- | --- | --- | --- |
| `user` | 用户表 | 四种角色共用一张表，`role` 为鉴别列（单表继承） | PK `id` |
| `book` | 图书表 | 图书基本信息、库存、状态、简介 | PK `id` |
| `bookcopy` | 图书副本表 | 一种图书有多个副本，副本是实际借阅对象 | PK `id`；FK `bookId → book.id` |
| `loan` | 借阅记录表 | 借书 / 还书 / 应还日期 / 状态 | PK `id`；FK `bookCopyId → bookcopy.id`、`userId → user.id` |
| `bookrecommend` | 推荐图书表 | 教师推荐、管理员审阅 | PK `id`；FK `userId → user.id` |
| `attachment` | 附件表 | 图书封面（COVER）与相关图片（RELATED） | PK `id`；业务关联 `bizId → book.id` |
| `reservation` | 预约表 | 无可借副本时预约、排队、到书通知 | PK `id`；FK `userId → user.id`、`bookId → book.id` |
| `notification` | 站内消息表 | 预约到书、审阅结果等消息 | PK `id`；`userId → user.id`；`bizId` 逻辑关联预约 |
| `operationlog` | 操作日志表 | AOP 记录的操作日志 | PK `id`；`userId` 记录操作人（逻辑关联） |
| `user_token` | 登录令牌表 | 前后端分离的 Token 认证 | PK `id`；FK `userId → user.id`；`token` 唯一 |
| `knowledge` | AI 知识库表（作业四） | 图书馆管理规则拆条 + 同义关键词 + 向量 | PK `id`；`source='RULE'` 标识来源 |
| `ai_chatlog` | AI 会话日志表（作业四） | 问题、回答、命中资料、相关度、是否大模型、耗时、反馈 | PK `id`；`userId → user.id`（逻辑关联） |

> 作业四另外给 `book` 表增加了 3 个列：`tags`（AI 标签）、`location`（书架位置）、
> `embedding`（语义向量）。这三列由 `schema.sql` 中的「存在性判断 + 动态 ALTER」自动补齐，
> 原有列与数据不变。

---

## 三、主要关系

| 关系 | 基数 | 关联字段 |
| --- | --- | --- |
| 用户 — 借阅记录 | 1 : N | `loan.userId → user.id` |
| 图书 — 副本 | 1 : N | `bookcopy.bookId → book.id` |
| 副本 — 借阅记录 | 1 : N | `loan.bookCopyId → bookcopy.id` |
| 用户 — 推荐 | 1 : N | `bookrecommend.userId → user.id` |
| 用户 — 预约 | 1 : N | `reservation.userId → user.id` |
| 图书 — 预约 | 1 : N | `reservation.bookId → book.id` |
| 用户 — 消息 | 1 : N | `notification.userId → user.id` |
| 用户 — 令牌 | 1 : N | `user_token.userId → user.id` |
| 图书 — 附件 | 1 : N | `attachment.bizId → book.id`（`bizType='BOOK'`） |
| 预约 — 消息 | 1 : 0..1 | `notification.bizId → reservation.id`（逻辑关联） |
| 用户 — AI 会话 | 1 : N | `ai_chatlog.userId → user.id`（逻辑关联） |
| 规则知识 — 图书 | 0..N : 0..N | 语义关联：提问时同时检索 `knowledge` 与 `book`，由 `book.embedding` 支撑 |

---

## 四、附件表设计说明（作业要求 9）

1. **为什么单独建表**：一本书需要 1 张封面和多张相关图片，如果把图片地址都塞进 `book` 表，
   会出现字段冗余、扩展困难；用附件表可以按行保存任意数量图片，且便于单独删除、排序。
2. **字段设计**：
   - `bizType` + `bizId`：通用业务定位，当前为 `BOOK` + 图书 id，将来可扩展到用户头像等；
   - `imageType`：`COVER` 表示封面（每本最多一张），`RELATED` 表示相关图片（可多张）；
   - `storedName`：磁盘相对路径（`books/202611/uuid.png`），`url` 为前端访问地址；
   - `fileName` / `contentType` / `fileSize`：保留原始文件元数据，便于展示与排查；
   - `sortNo`：同一本书图片的展示顺序。
3. **索引**：`idx_attachment_biz (bizType, bizId)` 支持按图书批量查询；
   `idx_attachment_type (bizType, bizId, imageType)` 支持封面单独查询。
4. **文件与数据库的一致性**：上传时先生成磁盘文件，再保存附件记录；
   删除时先删记录再删文件，文件删除失败只记日志，不影响业务。

## 五、预约与消息表设计说明（作业要求 10）

- `reservation.status` 的流转：`等待中 → 已通知 → 已完成`，或 `等待中/已通知 → 已取消`；
- `queueNo` 记录预约时的排队序号（同一本书等待人数 + 1）；
- 归还 / 新增副本时，取该书最早的一条「等待中」预约改为「已通知」，同时写入 `notification`，
  由 SSE 推到前端；
- 用户借到书后，`reservation.status` 自动改为「已完成」；
- `notification.isRead` 支持未读数量统计，`type` 区分预约通知与系统消息。

## 六、AOP 日志表设计说明（作业要求 11）

`operationlog` 由切面自动写入，包含：模块、操作名称、目标方法、操作人 id / 姓名 / 角色、
请求参数（`password`、`captcha` 脱敏）、结果、失败原因、IP、耗时。
日志使用独立事务保存（`REQUIRES_NEW`），即使业务失败或回滚，日志仍然保留。

---

## 七、数据库还原与新增表

1. 使用作业二提供的 `librarydb` 数据库（`user / book / bookcopy / loan / bookrecommend` 等表）；
2. 本项目**不修改原有表结构**；
3. 启动时由 `src/main/resources/schema.sql` 自动创建 5 张新表：
   `attachment`、`reservation`、`notification`、`operationlog`、`user_token`；
4. 也可以手动执行 [`../sql/schema-springboot2026.sql`](../sql/schema-springboot2026.sql)（内容相同）。