# SpringbootLibrary2026 图书馆借阅管理系统

> Java Web 课程作业（**作业三 + 作业四**）：**Spring Boot 3 + Spring Data JPA + MySQL** 实现图书馆借阅管理系统。
> 采用 **前后端分离**：后端只提供 REST 接口（JSON + Token），前端为纯静态站点（Vue 3 + Axios + jQuery），
> 可独立部署到 Tomcat / Nginx，也可由 jar 内置静态资源直接演示。
> 项目中没有使用 JSP。
>
> **作业四在此基础上引入大模型（OpenAI 兼容协议）实现智能化**：
> ① 图书自然语言语义搜索；② 新增图书 AI 自动分类与打标签；
> ③ 右下角悬浮 AI 助手（基于自写的图书馆管理规则 + 图书信息表做 RAG 问答，7×24 自助服务）。
> 未配置大模型密钥时自动降级为**本地语义引擎**，三个功能仍可完整演示。
> 详见 [`docs/作业四答案.md`](docs/作业四答案.md) 与 [`docs/图书馆管理规则.md`](docs/图书馆管理规则.md)。

---

## 一、技术栈

| 分类 | 技术 |
| --- | --- |
| 构建 | Maven 3.9+，JDK 17（本机 JDK 24 运行，编译目标 17） |
| 后端 | Spring Boot 3.5.16、Spring MVC、Spring Data JPA（Hibernate 6.6） |
| 数据库 | MySQL 8.4，数据库 `librarydb`（沿用作业二的数据库与表结构） |
| 认证 | Token 认证 + Spring MVC 登录拦截器（HandlerInterceptor），无 Session |
| 操作日志 | Spring AOP 切面 + `@OpLog` 注解 |
| 实时消息 | Server-Sent Events（SSE），未读消息轮询兜底 |
| 文件上传 | MultipartFile，图片保存到 `uploads/`，通过 `/uploads/**` 访问 |
| 前端 | HTML5 + CSS3 + Vue 3 + Axios + jQuery（本地 lib，无 CDN 依赖） |
| 分页/查询 | 服务端分页（Spring Data `Pageable` + `Specification` 多条件组合查询） |
| 打包 | `jar` + `lib/` 目录（依赖与代码分离），`java -jar` 启动 |
| 大模型 | OpenAI 兼容协议（`/chat/completions` + `/embeddings`），JDK `HttpClient` 直连，无额外 SDK |
| 智能检索 | 向量语义相似度 + 关键词覆盖 + 类型/难度/库存加权的混合检索（Hybrid + RAG） |
| 兜底方案 | 无密钥/接口异常时自动使用本地语义引擎（字符 n-gram 哈希向量 + 领域概念维度） |

---

## 二、快速开始

### 1. 环境要求

- JDK 17 及以上
- Maven 3.9+
- MySQL 8.x（默认 `localhost:3306`，账号 `root` / `123456`）
- 数据库：作业二使用的 `librarydb`

### 2. 数据库配置

连接信息在 `src/main/resources/application.yml`：

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/librarydb?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true
    username: root
    password: "123456"
```

> 原始表（user / book / bookcopy / loan / bookrecommend）直接复用，**不修改原有列与数据**。
> 作业三所需的 5 张表（attachment / reservation / notification / operationlog / user_token）
> 与作业四新增的 2 张表（knowledge / ai_chatlog）、`book` 表的 3 个新列
> （tags / location / embedding）都由 `src/main/resources/schema.sql` 在启动时自动补齐
> （`CREATE TABLE IF NOT EXISTS` + 「存在性判断 + 动态 ALTER」，可重复执行）。
>
> 大模型配置在同一个 `application.yml` 的 `library.ai.*`，密钥用环境变量 `LIBRARY_AI_API_KEY` 注入，
> **不要写进仓库**；不配置密钥也能运行（自动使用本地语义引擎）。

### 3. 构建

```bash
mvn clean package -DskipTests
```

构建结果（依赖与代码分离）：

```
target/
├── SpringbootLibrary2026.jar       # 只有本项目代码，约 0.3 MB
└── lib/                            # 66 个运行时依赖，约 53 MB
    ├── spring-boot-3.5.16.jar
    ├── spring-data-jpa-...
    ├── mysql-connector-j-...
    └── ...
```

### 4. 运行

```bash
# 在项目根目录执行
java -jar target/SpringbootLibrary2026.jar

# 或直接双击 / 执行
run.bat        # Windows
./run.sh       # Linux / macOS
```

> `java -jar` 会按照 jar 内 `META-INF/MANIFEST.MF` 的 `Class-Path: lib/...` 加载依赖，
> 因此 **target/lib 必须与 jar 保持相对位置**，也可以整体复制到其他目录运行。

访问地址：

| 用途 | 地址 |
| --- | --- |
| 前端首页（jar 内置） | http://localhost:8080/app/index.html |
| 后端接口 | http://localhost:8080/api |
| 局域网访问 | http://10.161.81.208:8080/app/index.html（以 `ipconfig` 实际 IPv4 为准） |
| 上传图片 | http://localhost:8080/uploads/... |

### 5. 测试账号（数据库中已有）

| 角色 | 用户名 | 密码 | 说明 |
| --- | --- | --- | --- |
| 管理员 | `admin` | `admin123` | 用户查询、借阅查询、统计、审阅、日志 |
| 管理员 | `admin2` | `admin456` | |
| 操作员 | `operator` | `operator123` | 图书增删改查、副本、预约记录 |
| 学生 | `student1` / `student2` | `student123` | 借书、还书、我的借阅、预约 |
| 教师 | `teacher` | `teacher123` | 借书、还书、推荐图书、预约 |
| 学生 | `李四` | `123` | |

---

## 三、目录结构

```
SpringbootLibrary2026
├── pom.xml                          Maven 配置（jar + 依赖分离打包）
├── run.bat / run.sh                 启动脚本
├── README.md
├── frontend/                        前端（独立静态站点，可单独部署）
│   ├── index.html                   登录
│   ├── register.html                注册
│   ├── home.html                    首页（角色功能卡）
│   ├── users.html                   用户信息查询（分页 + 多条件）
│   ├── books.html                   图书管理（封面上传、图片画廊、副本）
│   ├── borrow.html                  借书 / 预约
│   ├── return.html                  还书
│   ├── myLoans.html                 个人借阅查询
│   ├── loanQuery.html               借阅记录查询
│   ├── stats.html                   借阅数据统计
│   ├── reservations.html            我的预约 / 预约记录管理
│   ├── notifications.html           消息中心（SSE 推送）
│   ├── recommend.html               推荐图书（教师）
│   ├── review.html                  审阅推荐（管理员）
│   ├── logs.html                    AOP 操作日志
│   ├── css/app.css, extra.css
│   ├── js/config.js, common.js
│   └── lib/                         vue / axios / jquery 本地依赖
├── sql/
│   ├── schema-springboot2026.sql    新增 5 张表的建表脚本（与 resources/schema.sql 一致）
│   └── README.md
├── docs/
│   ├── 作业说明.md                  交作业用的完成说明（含 GitHub 仓库地址）
│   ├── ER图.md                      E-R 图（Mermaid + SVG）
│   ├── ER图.svg
│   ├── 接口文档.md                  全部 REST 接口
│   ├── 测试报告.md                  接口 / 页面测试记录
│   ├── 部署运行与视频录制指引.md
│   └── 截图/                        界面截图
└── src/main
    ├── java/com/example/library
    │   ├── LibraryApplication.java
    │   ├── annotation/              @RequirePermission、@OpLog
    │   ├── aspect/                  OperationLogAspect（AOP 日志）
    │   ├── common/                  Result、PageResult、异常处理、UserContext、分页
    │   ├── config/                  WebMvcConfig、JacksonConfig、上传配置
    │   ├── controller/              Auth/User/Book/Loan/Reservation/Notification/Recommend/Stats/Log
    │   ├── dto/                     请求与响应对象
    │   ├── entity/                  User 及 4 个子类、Book、BookCopy、Loan、Attachment 等
    │   ├── interceptor/             AuthInterceptor（登录拦截 + 权限校验）
    │   ├── repository/              Spring Data JPA Repository
    │   ├── service/                 业务层
    │   └── util/                    CaptchaUtil、MenuConfig
    └── resources/
        ├── application.yml
        ├── schema.sql               新增表自动建表
        ├── logback-spring.xml
        └── static/                  favicon
```

---

## 四、功能清单

### 用户功能

- **注册**：姓名、密码、手机号（11 位校验）、专业、角色；
  管理员 / 操作员 / 学生 / 教师 四种角色填写不同的扩展信息；
  同名账号、手机号不能重复。
- **登录**：用户名 + 密码 + 图片验证码；验证码存放在服务端内存（5 分钟有效），
  前后端分离不依赖 Session；登录成功后签发 Token（`user_token` 表，24 小时有效）。
- **首页**：显示姓名、角色、手机号、专业、角色专属信息、上次登录时间；
  按角色显示功能卡（由 `User.hasPermission()` 决定）。
- **用户信息查询（管理员）**：服务端分页（默认 10 条）+ 姓名 / 角色 / 专业 / 手机号 / 创建时间范围
  多条件组合查询，按创建时间倒序，可查看用户详情（字段随角色变化）。

### 图书功能

- **添加书籍**：可反复添加；添加后立即显示在第一行；按库存自动生成副本；
  **上传 1 张封面 + 多张相关图片**。
- **查询书籍**：关键字（书名 / 作者 / 类型 / 出版社）+ 类型 + 状态 + 是否可借
  多条件组合查询，服务端分页，默认 10 条。
- **图书详情**：封面、简介、相关图片画廊、副本列表、预约人数；点击图片可查看大图。
- **编辑图书**：只修改 title / author / type / publisher / days / price / introduction；
  可替换封面、追加或删除相关图片；库存与副本状态不在此修改。
- **副本编辑**：新增副本库存 +1；删除副本库存 -1；借阅中 / 有借阅历史的副本不能删除。
- **废弃图书**：有外借副本（未还）时不能废弃；废弃后状态为「已废弃」，保留借阅记录。

### 借阅与预约

- **借书**：选择图书借阅（按图书 id），事务内完成 借阅记录 → 副本标记 → 库存 -1；
  借阅后立即出现在个人借阅记录中，可多次借阅。
- **还书**：按副本 id 归还自己的图书，归还后从未还列表消失，库存 +1。
- **预约**：图书无可借副本时可以预约（`stock = 0` 才允许）；同一用户同一本书不能重复预约；
  按时间排队。
- **到书通知**：有副本归还（或新增副本）时，系统按预约顺序把最早一位预约状态改为「已通知」，
  写入 `notification` 表，并通过 **SSE 实时推送**到前端；顶部铃铛显示未读数量，消息中心可查看。
- **我的预约 / 预约记录管理**：查看排队序号、状态、通知时间；可取消预约；管理员/操作员可查看全部预约。

### 查询与统计

- **借阅记录查询（管理员）**：关键字（用户名 / 书名）+ 状态 + 仅超期 + 借阅日期范围，
  多条件组合 + 服务端分页。
- **个人借阅查询**：全部 / 未还 / 已还 / 超期 + 借阅日期范围 + 分页。
- **借阅数据统计**：按图书类型、按用户专业统计借阅次数；没有借阅记录的类型 / 专业也显示（次数 0）。
- **推荐图书 / 审阅**：教师推荐（已有同名图书时直接返回该书信息），管理员审阅通过（补充类型 / 期限 / 库存）
  或驳回（填写理由）；审阅结果给推荐人发站内消息。
- **操作日志（管理员）**：AOP 记录每种操作（模块、操作、操作人、角色、方法、参数脱敏、结果、IP、耗时），
  支持模块 / 操作 / 操作人 / 结果 / 日期组合查询与分页。

---

## 五、前后端分离说明

1. **前端是独立静态站点**：`frontend/` 下全部是 HTML/CSS/JS，无服务端模板；
   接口地址在 `frontend/js/config.js` 中自动识别：
   - 通过 `http://IP:8080/app/` 访问（jar 内置静态资源）→ 接口同源；
   - 前端部署在 Tomcat / Nginx 的 8081 端口 → 自动请求同主机 `8080` 的接口；
   - 也可以通过 `?api=http://192.168.1.10:8080` 或 `localStorage.setItem('library.apiBase', '...')` 覆盖。

2. **认证不依赖 Session**：登录返回 Token，前端保存到 `localStorage`，
   每次请求带 `Authorization: Bearer <token>`；后端 `AuthInterceptor` 校验 Token 与权限。

3. **CORS**：后端对所有来源开放跨域（`allowedOriginPatterns("*")`），
   前端可独立部署在 Tomcat / Nginx，浏览器直接跨域调用接口。

4. **前端独立部署到 Tomcat**：

   ```bash
   # 把 frontend 目录复制到 Tomcat 的 webapps/library 下
   xcopy frontend %CATALINA_HOME%\webapps\library\ /E /I
   # 修改 Tomcat 端口为 8081（避免与后端 8080 冲突），启动 Tomcat
   # 浏览器访问：
   # http://localhost:8081/library/index.html
   # 接口自动请求 http://localhost:8080/api
   ```

   jar 内置的 `/app` 只是为演示方便，不影响前后端分离结构。

---

## 六、数据库设计（新增表）

| 表 | 作用 | 关键字段 |
| --- | --- | --- |
| `attachment` | 图书附件（封面 / 相关图片） | `bizType`、`bizId`、`imageType`、`url`、`storedName`、`sortNo` |
| `reservation` | 图书预约 | `userId`、`bookId`、`status`、`queueNo`、`notifyTime` |
| `notification` | 站内消息（预约到书等） | `userId`、`title`、`content`、`type`、`isRead` |
| `operationlog` | AOP 操作日志 | `module`、`operation`、`username`、`params`、`result`、`costMs` |
| `user_token` | 登录令牌 | `token`、`userId`、`role`、`expireTime` |

### 附件表设计说明

- 采用「业务类型 + 业务主键」的通用附件模型：`bizType='BOOK'`、`bizId=图书 id`；
- `imageType` 区分 `COVER`（封面）与 `RELATED`（相关图片），一本书可有 1 张封面 + N 张相关图片；
- 文件本身存放在 `uploads/books/年月/`，数据库只存 URL 与元数据（原始文件名、大小、类型、排序）；
- 删除图片只删附件记录与磁盘文件，不影响图书；
- 列表页批量查询当前页图书的封面，避免 N+1 查询。

完整 E-R 图见 [`docs/ER图.md`](docs/ER图.md) 与 [`docs/ER图.svg`](docs/ER图.svg)。

---

## 七、REST 接口一览

统一响应格式：

```json
{ "success": true, "msg": "提示信息", "data": { } }
```

| 方法 | 路径 | 说明 | 权限 |
| --- | --- | --- | --- |
| GET | `/api/auth/captcha` | 图片验证码（captchaId + base64） | 公开 |
| POST | `/api/auth/login` | 登录（返回 Token） | 公开 |
| POST | `/api/auth/register` | 注册 | 公开 |
| POST | `/api/auth/logout` | 退出 | 登录 |
| GET | `/api/auth/me` | 当前用户 + 权限 + 功能卡 | 登录 |
| GET | `/api/users/page` | 用户分页 + 多条件查询 | `user:query` |
| GET | `/api/users/{id}` | 用户详情 | `user:query` |
| GET | `/api/books/page` | 图书分页 + 多条件查询 | 登录 |
| GET | `/api/books/types` | 全部图书类型 | 登录 |
| GET | `/api/books/{id}` | 图书详情（含图片、副本） | 登录 |
| POST | `/api/books` | 新增图书（multipart：字段 + cover + images） | `book:add` |
| PUT | `/api/books/{id}` | 编辑图书（multipart） | `book:edit` |
| POST | `/api/books/{id}/scrap` | 废弃图书 | `book:scrap` |
| GET | `/api/books/{id}/copies` | 副本列表 | `book:copy` |
| POST | `/api/books/{id}/copies` | 新增副本 | `book:copy` |
| DELETE | `/api/books/copies/{copyId}` | 删除副本 | `book:copy` |
| DELETE | `/api/books/{bookId}/images/{attachmentId}` | 删除图书图片 | `book:edit` |
| POST | `/api/loans/borrow` | 借书 `{bookId}` | `borrow` |
| POST | `/api/loans/return` | 还书 `{copyId}` | `return` |
| GET | `/api/loans/mine` | 个人借阅（分页 + 状态 + 日期） | 登录 |
| GET | `/api/loans/page` | 借阅记录查询（分页 + 多条件） | `loan:query` |
| GET | `/api/loans/summary` | 个人借阅汇总 | 登录 |
| GET | `/api/loans/stats/type` | 按类型统计 | `stats` |
| GET | `/api/loans/stats/major` | 按专业统计 | `stats` |
| GET | `/api/loans/dashboard` | 首页统计 | 登录 |
| POST | `/api/reservations` | 预约 `{bookId}` | `myReservations` |
| GET | `/api/reservations/mine` | 我的预约（分页） | `myReservations` |
| GET | `/api/reservations/page` | 预约记录（分页 + 多条件） | `reservation:manage` |
| POST | `/api/reservations/{id}/cancel` | 取消预约 | `myReservations` |
| GET | `/api/notifications/stream?token=` | SSE 实时消息 | 登录 |
| GET | `/api/notifications/page` | 消息分页 | 登录 |
| GET | `/api/notifications/latest` | 最新消息 | 登录 |
| GET | `/api/notifications/unreadCount` | 未读数量 | 登录 |
| POST | `/api/notifications/{id}/read` | 标记已读 | 登录 |
| POST | `/api/notifications/readAll` | 全部已读 | 登录 |
| POST | `/api/recommendations` | 推荐图书 | `recommend` |
| GET | `/api/recommendations/mine` | 我的推荐 | `recommend` |
| GET | `/api/recommendations/page` | 推荐列表（分页 + 状态 + 关键字） | `review` |
| POST | `/api/recommendations/{id}/approve` | 审阅通过 | `review` |
| POST | `/api/recommendations/{id}/reject` | 驳回 | `review` |
| GET | `/api/logs/page` | AOP 操作日志（分页 + 多条件） | `log:query` |

更详细的参数说明见 [`docs/接口文档.md`](docs/接口文档.md)。

---

## 八、实现要点

### 1. Spring Data JPA 实体映射

- 表名、列名采用驼峰形式（`bookId`、`createTime`），
  配置 `PhysicalNamingStrategyStandardImpl`，禁止 Spring Boot 默认的下划线转换；
- 用户采用**单表继承**：`User` 抽象类 + `Admin / Operator / Student / Teacher` 四个子类，
  数据库 `user.role` 作为鉴别列；
- `Base` 使用 `@MappedSuperclass` 统一 `id / createTime / updateTime`，
  主键为 36 位 UUID 字符串；
- 查询使用 `JpaSpecificationExecutor` + `Specification` 动态拼装多条件；
  分页统一使用 `PageResult`，默认每页 10 条（最大 100）。

### 2. 登录拦截

`AuthInterceptor` 注册在 `/api/**`：
- 从 `Authorization: Bearer token` / `X-Token` / `token` 参数读取令牌；
- 无效 / 过期 → HTTP 401；权限不足 → HTTP 403；
- 方法上的 `@RequirePermission("book:add")` 与角色 `hasPermission()` 比对；
- 通过后把用户放入 `UserContext`，供 Controller 与 AOP 复用。

### 3. AOP 操作日志

`@OpLog(module="图书", operation="新增图书")` 标注在 Controller 方法上，
`OperationLogAspect` 环绕增强记录：模块、操作、方法、操作人、角色、参数（密码 / 验证码脱敏）、
结果、失败原因、IP、耗时；日志使用独立事务保存，记录失败不影响业务。

### 4. 预约与实时推送

- 预约前校验 `stock = 0`；排队序号 = 当前等待数量 + 1；
- 还书 / 新增副本后调用 `notifyWaiting(bookId)`：
  取出最早的「等待中」预约 → 改为「已通知」→ 写入 `notification` → SSE 推送；
- 被通知用户借到该书后，预约自动标记为「已完成」；
- 前端 `EventSource` 建立推送连接，收到消息时弹出提示并刷新未读数；30 秒轮询作为兜底。

### 5. 依赖与代码分离打包

- `maven-jar-plugin` 生成只包含项目 class 与静态资源的 `SpringbootLibrary2026.jar`，
  Manifest 写入 `Main-Class` 与 `Class-Path: lib/...`；
- `maven-dependency-plugin` 把运行时依赖复制到 `target/lib`；
- 运行 `java -jar target/SpringbootLibrary2026.jar` 时按相对路径加载 `lib`，
  升级代码只需替换 jar，不必重新打包 53MB 的依赖。

### 6. 大模型与 AI 助手（作业四）

- **接入方式**：`AiClient` 用 JDK `HttpClient` 调 OpenAI 兼容接口
  （`/chat/completions` 生成答案、`/embeddings` 生成向量），密钥只从
  `library.ai.api-key`（环境变量 `LIBRARY_AI_API_KEY`）读取；
- **知识库**：`resources/ai/library-rules.json` 是《图书馆管理规则》的结构化版本，
  启动时按条写入 `knowledge` 表并向量化，规则变更后重启即自动 upsert、删除旧条目；
- **混合检索**：`KnowledgeService`（规则）与 `BookSemanticService`（图书）都按
  「向量余弦 + 关键词覆盖 + 标题命中」加权，图书额外叠加类型/难度/库存/术语加权；
- **兜底**：小模型不可用时用本地语义引擎；检索相关度低于阈值、或大模型判定资料不足时，
  返回固定话术「抱歉，暂时没有查询到相关信息，请前往一楼人工服务台咨询」；
- **日志与指标**：每次问答写 `ai_chatlog`，`/api/ai/statistics` 给出兜底率、平均相关度、点赞点踩；
- **前端**：`js/ai-assistant.js` 在每个页面注入悬浮助手，`aiSearch.html` 是智能搜索页，
  `rules.html` 展示规则文档，`books.html` 增加「AI 智能分类与打标签」。

---

## 九、常见问题

| 现象 | 处理 |
| --- | --- |
| 启动报 `Unknown column 'createTime'` | 删除旧的 `user_token` 表让程序重新建表，或手动执行 `sql/schema-springboot2026.sql` 补列 |
| 前端页面打不开 | 确认访问 `/app/index.html`，不要直接访问 `/`（`/` 会自动跳转） |
| 登录提示验证码失效 | 验证码 5 分钟过期，点击图片刷新；后端重启后内存验证码会失效 |
| 图片不显示 | 确认 `uploads/` 目录可写，且通过 `http://IP:8080/uploads/...` 访问 |
| 前端单独部署后接口 404 | 确认 `frontend/js/config.js` 的 API 地址或 `?api=` 参数指向后端 8080 |
| 局域网其他设备打不开 | Windows 防火墙放行 8080 端口（入站规则），用 `ipconfig` 的 WLAN IPv4 |
| 端口 8080 被占用 | 修改 `application.yml` 的 `server.port`，同时修改前端 `config.js` 的默认端口 |
| AI 功能提示「本地引擎」 | 未配置大模型密钥或接口不可用；设置环境变量 `LIBRARY_AI_API_KEY` 后重启即可使用大模型 |
| 大模型超时 / 报 401 | 检查密钥、`library.ai.base-url` 与网络；连续失败 3 次会自动熔断 60 秒并降级本地引擎 |
| 智能搜索没结果 | 相关度阈值默认 0.38/0.28，可在 `library.ai.min-knowledge-score`、`min-book-score` 调整；新书入库后需稍等异步索引完成 |
| 换了大模型或向量模型 | 调 `POST /api/ai/reindex`（操作员/管理员）重建全部向量；系统也会在启动时按「空间标识」自动补建 |

---

