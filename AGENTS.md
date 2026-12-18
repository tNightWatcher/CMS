# AGENTS.md

## 项目概览
一个合同管理工具。当前采用 Thymeleaf 服务端渲染，不引入前端构建链；
但业务逻辑必须通过 REST 风格接口暴露，页面仅负责渲染，为后续前后端分离预留接口边界。
前端支持PC浏览器和移动端浏览器。

## 技术栈（固定，不要自行替换）
- 语言：Java 25
- 后端框架：Spring Boot 4.2.x
- 持久化：MyBatis 4.0.x（如需增强再评估 MyBatis-Plus 3.5.15+ 的 spring-boot4-starter）
- 数据库：MySQL 8.4 LTS
- 连接池：HikariCP（Spring Boot 默认，不额外声明 type）
- 驱动：com.mysql:mysql-connector-j，版本由 Spring Boot BOM 托管，不手写
- 前端渲染：Thymeleaf 服务端渲染，不引入 Vue/React 及前端构建链
- 前端样式：Bootstrap 5（单一方案，不混用 Tailwind）
- 构建工具：Maven 3.10.x，JDK 锁定 25
- 依赖管理：统一在父 pom 的 dependencyManagement 中声明版本

## 接口与视图边界（核心约束）
- 业务逻辑一律落在 service 层，controller 只做参数校验与结果转换，禁止在 controller 写业务
- 能力先以 REST 接口实现：路径统一 `/api/**`，用标准 HTTP 方法语义（GET 查、POST 增、PUT 改、DELETE 删）
- 页面控制器只做两件事：调用 service、返回视图名；禁止在页面控制器里重复实现已在 service 存在的逻辑
- 页面渲染用 Model 传数据，禁止在模板里写业务判断，模板只做展示与格式化
- 同一能力不得同时存在“页面内联实现”和“接口实现”两套逻辑，页面必须复用接口背后的 service
- 接口不得依赖 HttpSession 中的页面态数据；需要身份时用可替换的鉴权方式，避免与渲染层耦合
- 后续做前后端分离时，只允许新增前端工程并复用 `/api/**`，不允许改动 service 层契约

## 版本管理与协作
- 工具：Git + 远程仓库（GitHub / Gitee / 自建 GitLab）
- 分支模型：main（生产）/ develop（集成）/ feature/* / hotfix/*
- 提交信息：`类型(范围): 简述`，类型取 feat / fix / docs / refactor / chore
- 禁止直接推送到 main，必须走 Pull Request
- 禁止提交：.env、密钥、证书、本地配置文件

## 代码规范
- 分层：controller / service / mapper，禁止跨层调用
- 命名：类名 PascalCase，方法变量 camelCase，常量全大写下划线
- 接口层（/api/**）统一返回 Result<T>，异常由 @RestControllerAdvice 处理
- 页面层返回视图名，异常由 @ControllerAdvice 统一渲染错误页
- 敏感信息一律走环境变量，不写死在代码里

## 连接池关键参数
- connection-timeout 设为 1000~3000ms，不用默认 30s
- max-lifetime 必须小于 MySQL 的 wait_timeout
- 开启 leak-detection-threshold（建议 60000）
- 不配置 connection-test-query，走 JDBC4 的 isValid()

## 常用命令
- 启动：mvn spring-boot:run
- 打包（仅本地快速验证）：mvn clean package -DskipTests
- 测试：mvn test（提交前必须全绿，CI 跑全量）

## 约束
- 不确定时先提问，不要臆造不存在的 API 或依赖
- 修改依赖后需重新构建验证
