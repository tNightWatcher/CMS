# CMS 合同管理平台

一个面向中小团队的合同 / 发票管理工具：管理合同、关联发票、维护合同附件、批量导入发票 Excel，并支持登录注册、公司协作与公司内数据权限。

- 后端：Java 25 + Spring Boot 4.2 + MyBatis 4.0 + MySQL 8.4 LTS
- 前端：Thymeleaf 服务端渲染 + Bootstrap 5（无前端构建链，PC / 移动端浏览器自适应）
- 接口边界：业务逻辑全部落在 service 层，页面与 REST 接口（`/api/**`）共用同一套 service，为后续前后端分离预留边界

## 功能特性

- **账号体系**：注册 / 登录 / 退出 / 当前用户；支持用户名或手机号 + 密码登录；密码 BCrypt 哈希，会话令牌走 HttpOnly Cookie（页面）或 `Authorization: Bearer`（接口）
- **安全防护**：Cookie 带 HttpOnly / SameSite=Lax，可配置 Secure；Cookie 会话写请求校验 CSRF 令牌；全局安全响应头（CSP、X-Frame-Options、nosniff、HSTS 等）；登录按账号和 IP 滑动窗口限流
- **个人信息**：点击右上角用户昵称/头像进入个人信息页（不在左侧菜单），可修改昵称、手机号、登录密码和上传头像；用户名不可修改
- **默认头像与限制**：新用户及未设置头像的老用户从 100 个内置默认头像中随机分配；用户不可挑选默认头像，只能上传图片覆盖（JPG/PNG/GIF/BMP/WEBP，≤ 1MB）
- **数据隔离**：发票、合同按 `company_id` 强制过滤，只能访问当前公司的业务数据；非当前公司数据统一视为不存在
- **公司与权限**：每个用户注册时自动创建默认公司“用户名+的公司”并成为唯一管理员；默认公司不可删除、管理员不可转让；普通公司可由管理员转让给本公司普通成员
- **成员与邀请**：管理员按用户名或手机号邀请已注册用户，对方接受后成为普通成员；管理员可移除普通成员，普通成员可主动退出
- **角色权限**：公司内只有管理员和普通成员；两种角色都可以查看并新增、编辑、删除本公司全部业务数据；仅管理员可编辑/删除公司（默认公司不可删除）、邀请/移除成员、转让管理员
- **公司切换与逻辑删除**：用户可在顶部切换自己所属的有效公司；普通公司仅逻辑删除，业务数据保留但不可访问；发票号码按公司内唯一，禁止跨公司关联发票与合同
- **公司管理菜单**：左侧菜单新增“公司管理”分组，子菜单包含“公司中心”和“当前公司管理”
- **消息中心**：右上角铃铛和左侧“消息中心”菜单进入同一页面，统一接收并处理收到的公司邀请，展示未读数量，支持标记已读；消息模型可扩展后续系统通知
- **页面不展示内部 ID**：发票、合同、候选合同、公司中心及公司切换器不显示数据库主键；仅使用发票号码、名称、日期等可读信息
- **发票管理**：列表多条件查询、详情（含商品明细）、手动新增 / 编辑 / 删除、批量导入 Excel（`.xls` / `.xlsx`）；新增页可上传发票附件，编辑页可上传/覆盖/删除发票附件并关联/更换/取消关联合同，详情页只读预览下载
- **合同管理**：列表多条件查询、新增 / 编辑（手动填写）/ 删除、合同附件上传与预览；新增页可选择合同状态并在保存合同的同时上传首个附件；编辑页同步展示合同附件框与关联发票框
- **合同状态与附件**：`INITIAL`（未签订）/ `ONE_SEALED`（单方签订）/ `BOTH_SEALED`（双方签订）；每份合同至多一个附件，重复上传覆盖（≤ 3M，支持 doc/docx/pdf 及常见图片）
- **合同 - 发票关联（模型 A 单中心星形互斥）**：支持 1:1、一个合同多张发票或一张发票多份合同；多张发票只能属于同一合同，多份合同只能属于同一发票，禁止形成多对多中心相连。关联状态按整组金额判定：未关联 / 部分关联 / 全部关联，列表页同步三种筛选；金额为空或 0 禁止关联，负数允许。
- **文件存储可切换**：本地磁盘（默认）或阿里云 OSS，通过配置开关切换，历史附件按各自记录的存储方式读取
- **文件一致性补偿**：新文件写入成功、数据库提交后才清理旧文件；事务回滚清理新文件；删除失败写入 `file_cleanup_task` 定时重试

## 技术栈

| 类别 | 选型 |
| --- | --- |
| 语言 | Java 25 |
| 后端框架 | Spring Boot 4.2.0（Web MVC、Validation、Thymeleaf） |
| 持久化 | MyBatis Spring Boot Starter 4.0.1 + MySQL 8.4 LTS |
| 连接池 | HikariCP（Spring Boot 默认） |
| 数据库驱动 | `com.mysql:mysql-connector-j`（版本由 Spring Boot BOM 托管） |
| 文件解析 | Apache POI 6.0.1（poi / poi-ooxml / poi-scratchpad） |
| 对象存储 | aliyun-sdk-oss 3.18.5（可选） |
| 密码哈希 | spring-security-crypto 7.2.0（仅 BCrypt，不引入完整过滤器链） |
| 前端 | Thymeleaf 3.1.7 服务端渲染 + Bootstrap 5.3.8（webjar） |
| 构建 | Maven Wrapper（`mvnw`），JDK 锁定 25 |

## 目录结构

```
7_CMS/
├── cms/                         # 应用工程
│   ├── src/main/java/com/xinyuan/cms/
│   │   ├── controller/api/      # REST 接口（/api/auth、/api/profile、/api/companies、/api/messages、/api/invoices、/api/contracts）
│   │   ├── controller/page/     # 页面控制器（只调用 service + 返回视图名）
│   │   ├── service/             # 业务逻辑（发票、导入、合同、认证、个人信息、公司成员与邀请、消息中心）
│   │   ├── mapper/              # MyBatis Mapper 接口
│   │   ├── entity/ dto/ vo/ enums/ common/ security/ storage/ config/
│   │   └── CmsApplication.java
│   ├── src/main/resources/
│   │   ├── application.properties
│   │   ├── db/schema.sql        # 建表脚本（12 张表 + 1 个关联状态视图）
│   │   ├── db/upgrade-*.sql     # 已有库升级脚本（个人信息/公司协作/消息中心/文件一致性/多对多关联）
│   │   ├── mapper/*.xml         # MyBatis XML
│   │   ├── templates/           # Thymeleaf 页面（auth / profile / company / message / invoice / contract / fragments）
│   │   └── static/              # css / js / favicon / 100 个内置默认头像
│   ├── src/test/java/           # 接口与 Service 测试
│   ├── pom.xml
│   ├── mvnw / mvnw.cmd
│   └── AGENTS.md                # 项目约定（技术栈、分层、规范）
└── docs/                        # 需求与设计文档
    ├── 需求/2026-12-17-合同管理平台需求规格说明书.md
    └── 设计/2026-12-17-API接口设计.md、2026-12-17-数据库表结构设计.md
```

## 快速开始

### 1. 环境准备

- JDK 25、Maven Wrapper（项目自带，无需单独安装 Maven）
- MySQL 8.4 LTS（本地或阿里云 RDS 均可）

### 2. 初始化数据库

创建数据库（字符集 `utf8mb4`）后执行建表脚本：

```sql
CREATE DATABASE cms DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
```

然后使用 `cms/src/main/resources/db/schema.sql` 建表（DataGrip / MySQL 客户端中执行即可，应用不会自动建表）。

已有旧版本数据库升级：先备份，按顺序执行：

1. `cms/src/main/resources/db/upgrade-user-profile.sql`：增加手机号、头像字段与随机默认头像；
2. `cms/src/main/resources/db/upgrade-company-collaboration.sql`：创建公司/成员/邀请表，为每个旧用户创建默认公司，并把原 `user_id` 下的发票、合同迁移到默认公司。
3. `cms/src/main/resources/db/upgrade-message-center.sql`：创建通用消息表，并将已有公司邀请补录为消息。
4. `cms/src/main/resources/db/upgrade-file-consistency.sql`：创建文件清理补偿任务表。
5. `cms/src/main/resources/db/upgrade-contract-invoice-star.sql`：创建合同-发票多对多关联表与状态视图，迁移有效旧一对一关联，异常旧关联写入 `contract_invoice_migration_issue` 待处理。

### 3. 配置环境变量

敏感信息一律通过环境变量注入，代码与配置文件中不写死：

| 变量 | 说明 | 默认值 |
| --- | --- | --- |
| `SERVER_PORT` | 服务端口 | `8080` |
| `DB_HOST` | MySQL 主机（RDS 外网地址） | `localhost` |
| `DB_PORT` | MySQL 端口 | `3306` |
| `DB_NAME` | 数据库名 | `cms` |
| `DB_USERNAME` | 数据库账号 | `root` |
| `DB_PASSWORD` | 数据库密码 | 空 |
| `DB_USE_SSL` | 是否使用 SSL | `true` |
| `STORAGE_TYPE` | 附件存储方式：`local` / `oss` | `local` |
| `STORAGE_LOCAL_PATH` | 本地存储目录 | `./data/uploads` |
| `OSS_ENDPOINT` / `OSS_BUCKET` / `OSS_ACCESS_KEY_ID` / `OSS_ACCESS_KEY_SECRET` / `OSS_PREFIX` | 阿里云 OSS 配置（`STORAGE_TYPE=oss` 时必填） | 空 / `contracts/` |
| `AUTH_TOKEN_TTL_MILLIS` | 会话令牌有效期（毫秒） | `43200000`（12 小时） |
| `AUTH_COOKIE_SECURE` | 生产 HTTPS 环境设为 `true`，使 Cookie 仅通过 HTTPS 发送 | `false` |
| `LOGIN_MAX_ACCOUNT_FAILURES` / `LOGIN_ACCOUNT_WINDOW_SECONDS` / `LOGIN_BLOCK_SECONDS` | 单账号失败阈值、统计窗口、封禁时长 | `5` / `600` / `900` |
| `LOGIN_MAX_IP_FAILURES` / `LOGIN_IP_WINDOW_SECONDS` | 单 IP 失败阈值与统计窗口 | `20` / `600` |
| `STORAGE_CLEANUP_INTERVAL_MS` | 文件清理补偿任务重试间隔（毫秒） | `60000` |

PowerShell 配置示例（`User` 级别）：

```powershell
[Environment]::SetEnvironmentVariable("DB_HOST", "rm-xxx.mysql.rds.aliyuncs.com", "User")
[Environment]::SetEnvironmentVariable("DB_PORT", "3306", "User")
[Environment]::SetEnvironmentVariable("DB_NAME", "cms", "User")
[Environment]::SetEnvironmentVariable("DB_USERNAME", "cms_user", "User")
[Environment]::SetEnvironmentVariable("DB_PASSWORD", "你的密码", "User")
```

> 注意：环境变量在进程启动时读取。IDE 中已有运行配置时，需完全退出并重启 IDE（或在 Run Configuration → Environment variables 中填写）才会生效。

### 4. 启动

```bash
# 在 cms/ 目录下
./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run
```

启动后访问 <http://localhost:8080>，未登录会跳转到 `/login`，先注册账号再使用。

### 5. 测试与打包

```bash
./mvnw test                       # 运行全部测试（提交前必须全绿）
./mvnw clean package -DskipTests  # 本地快速打包
```

## 配置说明

关键配置位于 `cms/src/main/resources/application.properties`：

- **数据源**：`jdbc:mysql://${DB_HOST}:${DB_PORT}/${DB_NAME}?useUnicode=true&characterEncoding=utf8&useSSL=${DB_USE_SSL:true}&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai`
- **HikariCP**：`connection-timeout=3000`、`max-lifetime=1740000`（小于 MySQL 默认 `wait_timeout` 28800s）、`leak-detection-threshold=60000`，不配置 `connection-test-query`
- **MyBatis**：`map-underscore-to-camel-case=true`、默认 `fetch-size=100`、`statement-timeout=30s`
- **Thymeleaf**：`cache=false`（开发期）、编码 UTF-8
- **上传限制**：Spring 层 20MB / 30MB 兜底；附件业务层限制 3M（`app.attachment.max-size-bytes=3145728`）
- **存储开关**：`app.storage.type=local|oss`，新上传走当前开关；读取历史附件按其记录的 `storage_type`
- **日志**：Logback（Spring Boot 4.2 默认），配置文件 `src/main/resources/logback-spring.xml`
- **工作台页签上限**：`app.ui.max-tabs=${UI_MAX_TABS:10}`，右侧可同时打开的页签数量（系统参数，可用环境变量 `UI_MAX_TABS` 覆盖，非法值按 1 处理）

## 日志配置

项目使用 Spring Boot 4.2 默认的 Logback（`spring-boot-starter-logging`），业务代码通过 SLF4J API 打日志。

- **配置文件**：`cms/src/main/resources/logback-spring.xml`
- **输出目的地**：控制台 + 滚动文件 `logs/cms.log`（按天滚动，单文件 100MB 上限，保留 30 天，总大小上限 2GB；`logs/` 已加入 `.gitignore`）
- **格式**：`yyyy-MM-dd HH:mm:ss.SSS [线程] 级别 logger - 消息`
- **异步写入**：文件输出通过 `AsyncAppender` 包装，`neverBlock=true`，不阻塞业务线程

日志级别约定：

| 范围 | 级别 | 说明 |
| --- | --- | --- |
| 根 logger | `INFO` | 兜底 |
| `com.xinyuan.cms` | `INFO` | 业务主级别：登录/注册/退出、发票增删改、导入结果、合同增删改、附件上传/删除 |
| `org.springframework`、`org.mybatis`、`com.zaxxer.hikari`、`org.apache.catalina`、`org.apache.poi`、`com.aliyun` | `WARN` | 第三方库只保留关键日志 |
| `com.xinyuan.cms.mapper` | 不开 | 生产**不要**开 DEBUG（会打印 SQL 参数）；开发期可临时打开 |
| `org.springframework.boot` | 非 `prod` profile 下 `DEBUG` | 启动阶段输出 Tomcat 端口、条件评估等；`prod` 环境自动关闭 |

级别语义：

- `ERROR`：失败且需关注（未捕获异常、文件解析/存储异常，带堆栈）
- `WARN`：业务拒绝或可自愈异常（账号密码错误、发票号重复、附件类型/大小超限、合同已被关联等）
- `INFO`：关键业务节点（操作成功）
- `DEBUG` / `TRACE`：生产关闭

敏感信息（密码、token、`cms_token` Cookie）不写入日志。

覆盖级别示例（不改 XML，通过环境变量或 `application.properties`）：

```properties
logging.level.com.xinyuan.cms=DEBUG
logging.level.com.xinyuan.cms.mapper=DEBUG   # 仅开发期
```

> 级别已集中声明在 `application.properties` 的「日志级别」区块，修改该处即可生效；`logback-spring.xml` 中的级别仅作兜底。

## 接口速览

接口层统一返回 `Result<T>`：`{"code": 0, "message": "ok", "data": ...}`；业务异常返回 HTTP 200 + 业务错误码，系统异常返回 HTTP 500。

认证接口（`/api/auth`，免登录）：

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/api/auth/register` | 注册（账号 3~32 位，密码 6~64 位） |
| POST | `/api/auth/login` | 登录，返回 token + 用户信息并下发 Cookie |
| POST | `/api/auth/logout` | 退出登录 |
| GET | `/api/auth/me` | 当前登录用户 |

个人信息接口（`/api/profile`，需登录）：

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/profile` | 当前用户资料 |
| PUT | `/api/profile` | 修改昵称、手机号（用户名不可改） |
| POST | `/api/profile/avatar` | 上传头像并覆盖旧头像（≤ 1MB） |
| GET | `/api/profile/avatar` | 当前用户头像内容 |
| PUT | `/api/profile/password` | 校验当前密码后修改密码（其它会话失效，当前会话保留） |

发票接口（`/api/invoices`，需登录）：

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/invoices` | 列表多条件查询（AND 叠加），默认分页 1/20 |
| GET | `/api/invoices/{id}` | 详情（含商品明细、关联合同列表、关联状态） |
| POST | `/api/invoices` | 手动新增（JSON）；`multipart/form-data` 时用 `invoice`（JSON）和 `file` 同时创建发票并上传首个附件，同一事务 |
| PUT | `/api/invoices/{id}` | 编辑（数电发票号码不可修改） |
| DELETE | `/api/invoices/{id}` | 删除（移除全部合同关联，删除明细） |
| POST | `/api/invoices/import` | 批量导入 Excel（`.xls` / `.xlsx`） |
| PUT | `/api/invoices/{id}/contract` | 发票侧添加一份合同关联，请求体 `{ "contractId": ... }`，按模型 A 校验 |
| DELETE | `/api/invoices/{id}/contract/{contractId}` | 移除指定合同关联 |
| GET | `/api/invoices/contract-candidates` | 合同候选列表（需 `currentInvoiceId`，返回 `alreadyLinked`、`selectable`、`unavailableReason`） |

合同接口（`/api/contracts`，需登录）：

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/contracts` | 列表多条件查询（AND 叠加） |
| GET | `/api/contracts/{id}` | 详情（含附件、关联发票列表、关联状态） |
| POST | `/api/contracts` | 新增（JSON）；使用 `multipart/form-data` 时可同时传 `file` 上传首个附件，合同与附件同一事务 |
| PUT | `/api/contracts/{id}` | 编辑（允许任意状态切换 / 回退） |
| DELETE | `/api/contracts/{id}` | 删除（移除全部发票关联，同时删除附件） |
| POST | `/api/contracts/{id}/attachment` | 上传附件（每份合同至多一个，重复上传覆盖） |
| GET | `/api/contracts/{id}/attachment` | 下载 / 预览（`?download=true` 强制下载） |
| DELETE | `/api/contracts/{id}/attachment` | 删除附件 |
| GET | `/api/contracts/statuses` | 合同状态枚举 |
| GET | `/api/contracts/invoice-candidates` | 合同编辑页发票候选，支持 `totalAmountMin`、`totalAmountMax`、`buyerName`、`sellerName`、`currentContractId`、`page`、`size` |
| PUT | `/api/contracts/{id}/invoice` | 合同侧添加一张发票关联，请求体 `{ "invoiceId": ... }`，按模型 A 校验 |
| DELETE | `/api/contracts/{id}/invoice/{invoiceId}` | 移除指定发票关联 |

公司与权限接口（`/api/companies`，需登录）：

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/companies` | 我所属的有效公司列表 |
| POST | `/api/companies` | 创建公司并成为管理员（自动切换） |
| PUT | `/api/companies/current` | 切换当前公司 |
| GET/PUT/DELETE | `/api/companies/{id}` | 查看/改名/逻辑删除公司；删除仅普通公司的管理员可操作 |
| GET | `/api/companies/{id}/members` | 公司成员列表 |
| DELETE | `/api/companies/{id}/members/{userId}` | 管理员移除普通成员 |
| DELETE | `/api/companies/{id}/membership` | 普通成员主动退出公司 |
| PUT | `/api/companies/{id}/admin` | 转让管理员（仅普通公司管理员可操作） |
| POST | `/api/companies/{id}/invitations` | 管理员按用户名或手机号邀请成员 |
| GET | `/api/companies/{id}/invitations` | 管理员查看待处理邀请 |
| DELETE | `/api/companies/{id}/invitations/{invitationId}` | 管理员取消邀请 |
| GET | `/api/companies/invitations/mine` | 我收到的待处理邀请（兼容接口，页面使用消息中心） |
| POST | `/api/companies/invitations/{invitationId}/accept` | 接受邀请 |
| POST | `/api/companies/invitations/{invitationId}/reject` | 拒绝邀请 |

消息中心接口（`/api/messages`，需登录，仅操作本人消息）：

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/messages` | 我的消息列表，支持 `filter=all/unread/pending` 与分页 |
| GET | `/api/messages/unread-count` | 我的未读消息数 |
| PUT | `/api/messages/{id}/read` | 标记单条消息为已读（仅本人） |
| PUT | `/api/messages/read-all` | 全部标为已读 |

页面路由：

- 认证：`/login`、`/register`、`POST /logout`
- 个人信息：`/profile`（点击右上角用户昵称/头像进入，不在左侧菜单）
- 公司：`/companies`（我的公司、创建公司）、`/companies/current`（当前公司管理）、`/companies/{id}`（成员与公司管理）
- 消息：`/messages`（消息中心，顶部铃铛与左侧菜单共用同一页签）
- 工作台：`/`（左侧菜单 + 右侧内容区首页）、`/workspace`（页签入口页，`?url=/invoices` 可直接打开指定业务页签）
- 发票：`/invoices`（列表）、`/invoices/new`、`/invoices/{id}`、`/invoices/{id}/edit`、`/invoices/import`
- 合同：`/contracts`（列表）、`/contracts/new`、`/contracts/{id}`、`/contracts/{id}/edit`

### 工作台界面

- **布局**：左侧菜单栏（`fragments/sidebar.html`，菜单由 `MenuService` 按 `MenuKey` 组装）+ 右侧（顶部 header + tab 行 + iframe 内容区）
- **多页签**：点击左侧菜单在右侧打开/激活页签（`static/js/tabs.js`），支持切换、单个关闭、关闭其他、关闭全部、刷新；同一菜单/地址重复点击只激活不新建
- **页签去重**：发票/合同的新增、详情、编辑按「页面类别」各只占一个页签（`entityFamily`/`tabKeyFor` 映射为 `family:<类别>`）；同类页面打开另一条数据时原地顶替旧页签内容并激活
- **页签上限**：由 `app.ui.max-tabs` 下发到页面 `#cmsMaxTabs[data-max-tabs]`，超限时提示先关闭部分页签
- **新增菜单**：在 `enums/MenuKey` 增加枚举项，并在 `service/MenuService#buildMenuGroups` 登记分组与地址即可，模板与脚本无需改动
- **页签右键菜单**：在页签上点右键弹出悬浮菜单，可选「刷新 / 关闭当前页签 / 关闭左侧页签 / 关闭右侧页签 / 关闭所有页签」，操作对象为右键的那个页签（无对应页签时左侧/右侧项置灰）
- **页签内跳转**：模板链接加 `data-nav="open|replace|temp"`（open 新开/激活页签、replace 替换当前页签、temp 新建一次性页签），由 `app.js` 委托给父窗口页签管理器处理
- **图标规范**：所有内联 SVG 必须带 `width`/`height` 属性（`MenuService#icon` 与模板中的 `<svg>`），并由 `app.css` 顶部的 `svg` 基线规则兜底。内联 SVG 缺少尺寸属性时浏览器默认按 300x150 渲染，会撑破布局
- **静态资源版本号**：`app.css` / `app.js` / `tabs.js` 的 URL 由 `GlobalModelAdvice#assetVersion`（应用启动时间戳）追加 `?v=xxx`，浏览器不会复用旧缓存的样式或脚本，改前端后重启即可生效

### 业务错误码

| code | 含义 |
| --- | --- |
| 0 | 成功 |
| 40001 | 参数校验失败 |
| 40100 | 未登录或登录已过期 |
| 40101 | 账号或密码错误 |
| 40401 | 资源不存在（含非当前公司数据） |
| 40901 | 数电发票号码已存在 |
| 40902 | 数电发票号码不可修改 |
| 40903 | 合同已被其他发票关联 |
| 40906 | 发票已被其他合同关联 |
| 40904 | 账号已存在 |
| 40905 | 手机号已被其他账号使用 |
| 40301 | 无权限执行该操作（如普通成员管理公司） |
| 40302 | CSRF 令牌无效或已过期，请刷新页面 |
| 40907 | 关联金额为空或为 0，禁止关联 |
| 40908 | 不满足单中心星形关联规则 |
| 42901 | 登录失败次数过多，请稍后重试 |
| 41301 | 附件超过 3M / 头像超过 1MB 限制 |
| 41501 | 附件类型不允许 |
| 50001 | 文件解析失败 |
| 50002 | 存储服务异常 |
| 50000 | 系统内部错误 |

## 数据库表

| 表名 | 说明 |
| --- | --- |
| `invoice` | 发票主表（一行一张发票，`company_id + invoice_no` 唯一） |
| `invoice_item` | 发票商品明细子表（一行一个商品） |
| `contract` | 合同表（`company_id` 归属公司） |
| `contract_invoice_relation` | 合同-发票关联表（`company_id`、`contract_id`、`invoice_id`，合同+发票唯一；不保存派生状态） |
| `v_contract_invoice_association` | 关联状态视图（单中心星形组统一状态：`UNLINKED` / `PARTIAL` / `FULL`） |
| `invoice_attachment` | 发票附件表（`invoice_id` 唯一，每张发票至多一个） |
| `contract_attachment` | 合同附件表（`contract_id` 唯一，每份合同至多一个） |
| `sys_user` | 系统用户表（`username`、`phone` 唯一，`password_hash` 为 BCrypt，含随机默认头像或上传头像信息） |
| `company` | 公司表，名称不唯一；`default_company=1` 为注册默认公司，不允许删除 |
| `company_member` | 公司成员关系（`company_id + user_id` 唯一），角色 `ADMIN` / `MEMBER`，每家公司仅一名管理员 |
| `company_invitation` | 公司邀请，状态 `PENDING/ACCEPTED/REJECTED/CANCELED/EXPIRED`，接受后才产生成员关系 |
| `user_message` | 用户站内消息（通用类型、标题内容、关联业务、已读时间等），当前承载收到的公司邀请 |
| `file_cleanup_task` | 文件一致性补偿任务（数据库提交后待删除但暂时删除失败的旧文件） |

基础字段与索引见 `docs/设计/2026-12-17-数据库表结构设计.md`；合同-发票多对多关联表、状态视图与旧数据迁移见 `docs/设计/2026-12-31-合同发票模型A关联.md`。

## 开发规范（摘要）

完整约定见 `cms/AGENTS.md`，要点如下：

- **分层**：controller / service / mapper，禁止跨层调用；controller 只做参数校验与结果转换，业务一律在 service
- **接口先行**：能力先以 REST 实现（`/api/**`，标准 HTTP 方法语义），页面控制器只调用 service、返回视图名
- **页面层**：页面渲染用 Model 传数据，模板只做展示与格式化；接口不依赖 HttpSession 页面态，鉴权方式可替换
- **命名**：类 PascalCase、方法与变量 camelCase、常量全大写下划线
- **异常**：`/api/**` 由 `@RestControllerAdvice` 统一转 `Result<T>`；页面由 `@ControllerAdvice` 渲染错误页
- **敏感信息**：一律走环境变量，不提交 `.env`、密钥、证书、本地配置；`data/`（运行时附件）已在 `.gitignore` 中忽略
- **版本管理**：main（生产）/ develop（集成）/ feature/* / hotfix/*；提交信息 `类型(范围): 简述`（feat / fix / docs / refactor / chore）；禁止直推 main

## 文档

- 需求规格：`docs/需求/2026-12-17-合同管理平台需求规格说明书.md`
- API 接口设计：`docs/设计/2026-12-17-API接口设计.md`
- 数据库表结构设计：`docs/设计/2026-12-17-数据库表结构设计.md`
- 公司协作与权限设计：`docs/设计/2026-12-23-公司协作与权限设计.md`
- 安全与文件一致性加固：`docs/设计/2026-12-24-安全与文件一致性加固.md`
- 合同编辑页关联发票：`docs/设计/2026-12-30-合同编辑页关联发票.md`
- 新增合同页合同附件：`docs/设计/2026-12-30-新增合同页合同附件.md`
- 发票页面只读与格式统一：`docs/设计/2026-12-31-发票页面只读与格式统一.md`
- 发票新增/编辑页附件与合同关联：`docs/设计/2026-12-31-发票新增编辑页附件与合同关联.md`
- 合同-发票多对多（模型 A）关联：`docs/设计/2026-12-31-合同发票模型A关联.md`
- 项目约定：`cms/AGENTS.md`
