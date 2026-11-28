# TaskForge

<p align="center">
  <strong>企业级项目协同、任务管理与工作流审批一体化全栈平台</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Java-17-orange?logo=openjdk&logoColor=white" alt="Java 17" />
  <img src="https://img.shields.io/badge/Spring%20Boot-3.3.13-6DB33F?logo=springboot&logoColor=white" alt="Spring Boot 3.3.13" />
  <img src="https://img.shields.io/badge/MyBatis--Plus-3.5.7-1890FF" alt="MyBatis-Plus 3.5.7" />
  <img src="https://img.shields.io/badge/Flowable-7.1.0-00A8E8" alt="Flowable 7.1.0" />
  <img src="https://img.shields.io/badge/RocketMQ-5.1.4-D77310" alt="RocketMQ 5.1.4" />
  <img src="https://img.shields.io/badge/Vue-3.5-4FC08D?logo=vuedotjs&logoColor=white" alt="Vue 3.5" />
  <img src="https://img.shields.io/badge/Vite-8.2-646CFF?logo=vite&logoColor=white" alt="Vite 8.2" />
  <img src="https://img.shields.io/badge/Element%20Plus-2.14-409EFF?logo=element&logoColor=white" alt="Element Plus 2.14" />
</p>

TaskForge 是一套面向企业团队的全栈项目与协同管理平台，后端采用 **Spring Boot 3 + Maven 多模块分层架构**，前端采用 **Vue 3 + Vite + Element Plus**，涵盖 RBAC 权限管理、项目与任务全生命周期、Flowable 工作流审批、物料与文档网盘、站内消息实时推送（WebSocket + Outbox/RocketMQ + 企业微信集成）、Quartz 定时调度以及在线代码生成等完整能力。

---

## 核心特性

### 1. 认证安全与 RBAC 权限体系
- **JWT + Redis 会话鉴权**：支持图形验证码开关（`GET /captchaImage`）、用户注册、令牌续期与在线会话强制下线。
- **动态路由与按钮级权限**：前端根据 `GET /getRouters` 动态挂载菜单与路由，配合自定义指令 `v-hasPermi` 实现细粒度按钮权限控制。
- **完整系统基础管理**：用户、角色（菜单树授权）、菜单、树形部门、岗位、数据字典、系统参数、通知公告。

### 2. 项目协同与任务管理
- **项目全生命周期**：支持我的项目、收藏、归档、回收站视图切换，项目阶段推进、成员管理、项目附件与审批流联动。
- **任务管理与统计**：支持任务类型管理、任务指派与详情抽屉、个人待办视图，以及首页工作台项目/任务/今日/逾期实时统计。
- **文档、物料与公共网盘**：支持文档分类与记录管理、物料主数据及报废审批、公共文件网盘与外链分享页。

### 3. Flowable 7 工作流平台
- **流程建模与部署**：支持流程分类、表单管理、流程模型与部署管理。
- **全链路审批处理**：发起流程、待办任务、待签收任务、已办记录、抄送我的与我发起的流程追踪，并与项目/任务/物料报废业务深度打通。

### 4. 消息通知与可靠异步投递
- **实时站内信**：基于 WebSocket 实时推送未读消息弹窗与徽标刷新，支持站内消息抽屉查阅与已读管理。
- **Outbox 本地消息表 + RocketMQ**：业务写库与消息落表原子提交，异步投递至 RocketMQ，配合定时兜底重试机制与运维监控页保障最终一致性。
- **企业微信集成**：支持企业微信回调校验、OAuth2 接入与消息触达（通过本地配置文件按需启用）。

### 5. 运维监控与研发提效工具
- **系统监控**：服务硬件/JVM 指标监控（OSHI）、Redis 缓存监控、在线用户管理、登录日志与 AOP 操作日志。
- **定时调度与代码生成**：Quartz 定时任务管理与执行日志（含逾期任务扫描等）；基于 Velocity 的在线表导入、字段配置、代码预览与 ZIP 下载；内置 Knife4j OpenAPI 3 在线文档页。

### 6. 现代前端体验与云端 CI/CD
- **Apple / macOS HIG 极简专业视觉**：浅灰画布、温润大圆角卡片、定制品牌视觉图标与轻毛玻璃侧栏/顶栏设计；首页工作台内置实时 KPI、任务聚焦、项目进展与任务健康度环形看板。
- **浅色 / 深色主题无缝切换**：基于 Element Plus CSS 变量与语义 Token，支持持久化偏好与首屏防闪烁。
- **自动化部署（CI/CD）**：集成 GitHub Actions 流水线，推送 `main` 分支后自动在云端完成 Maven JAR 与 Vite 静态产物构建，并同步部署至 AWS EC2（Docker Compose + Nginx HTTPS + WebSocket 代理）。

---

## 系统架构

```mermaid
flowchart LR
    Web["taskforge-ui<br/>Vue 3 + Vite + Element Plus"] -->|HTTP / Dev Proxy| Admin["taskforge-admin<br/>REST API & Knife4j"]
    Web <-->|WebSocket| Framework["taskforge-framework<br/>Security / JWT / WS / AOP"]
    Admin --> Framework
    Admin --> Biz["业务模块<br/>system / project / workflow / materials / oa / quartz / generator"]
    Biz --> Common["taskforge-common<br/>R<T> / 异常 / 工具类"]
    Biz --> MySQL[("MySQL 8")]
    Framework --> Redis[("Redis")]
    Biz -.->|Outbox 异步投递| MQ["RocketMQ 5<br/>（可选）"]
    Biz -.->|消息推送 / OAuth2| WeCom["企业微信<br/>（可选）"]
```

---

## 技术栈

| 分类 | 核心技术与版本 |
| :--- | :--- |
| **后端核心** | Java 17、Spring Boot 3.3.13、Spring Security、JWT（Hutool 5.7.22） |
| **持久层与缓存** | MySQL 8、MyBatis-Plus 3.5.7、Redis（Spring Data Redis） |
| **工作流与调度** | Flowable 7.1.0、Quartz |
| **消息与集成** | Spring WebSocket、RocketMQ Client 5.1.4（Outbox 模式）、企业微信 API |
| **文档与工具** | Knife4j OpenAPI 3（4.5.0）、EasyExcel 3.3.2、Fastjson2 2.0.16、Velocity 2.3、OSHI 6.6.5 |
| **前端核心** | Vue 3.5.41、Vite 8.2.2、Vue Router 4.6.4、Pinia 4.0.3、Element Plus 2.14.5、Axios 1.20、Sass |
| **部署与运维** | Docker Compose、Nginx（HTTPS / WebSocket 代理）、Certbot、GitHub Actions CI/CD |

---

## 项目结构

```text
TaskForge/
├── taskforge-admin/         # 启动入口、全局配置与 Knife4j 接口聚合
├── taskforge-common/        # 通用返回体 R<T>、常量、异常与工具类
├── taskforge-framework/     # Spring Security、JWT、WebSocket、AOP 日志与异常处理
├── taskforge-system/        # RBAC 权限、字典参数、公告、日志与系统/缓存监控
├── taskforge-project/       # 项目管理、任务管理、文档记录与公共网盘
├── taskforge-workflow/      # Flowable 7 流程建模、部署与审批流转
├── taskforge-materials/     # 物料主数据与报废审批
├── taskforge-oa/            # 站内信、WebSocket 推送、企业微信与 Outbox/RocketMQ 投递
├── taskforge-quartz/        # Quartz 定时任务调度与日志
├── taskforge-generator/     # Velocity 在线代码生成器
├── taskforge-ui/            # Vue 3 前端工程（独立于父 pom.xml）
├── sql/                     # 基础建表脚本与各业务域增量 SQL
└── pom.xml                  # Maven 父工程依赖与模块管理
```

---

## 快速开始

### 环境要求

- **JDK** 17+ & **Maven** 3.8+
- **MySQL** 8.0+
- **Redis** 6.0+
- **Node.js** 20+（前端构建与开发）
- *可选*：RocketMQ 5.x（异步消息投递）、企业微信应用配置

### 1. 初始化数据库

创建数据库（如 `taskforge`），按顺序导入 `sql/` 目录下的脚本：

1. 基础库表：`sql/pmhub_20240305.sql`、`sql/quartz.sql`、`sql/taskforge-changelog.sql`
2. 功能增量脚本：`sql/sprint-*.sql`（按字母顺序 `sprint-r` → `sprint-w` 导入）

> Flowable 流程引擎表在后端首次启动时由 `flowable.database-schema-update: true` 自动初始化（生产环境建议关闭自动建表）。

### 2. 配置本地环境

后端默认激活 `dev,local` 配置文件，**推荐通过本地覆盖文件配置敏感参数**（`application-local.yml` 已加入 `.gitignore`，不会提交到仓库）：

```bash
cp taskforge-admin/src/main/resources/application-local.yml.example \
   taskforge-admin/src/main/resources/application-local.yml
```

在 `application-local.yml` 中按需覆盖 MySQL、Redis、文件上传路径以及可选的 RocketMQ / 企业微信配置：

```yaml
spring:
  datasource:
    url: jdbc:mysql://127.0.0.1:3306/taskforge?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai
    username: root
    password: <your-mysql-password>
  data:
    redis:
      host: 127.0.0.1
      port: 6379
      password: <your-redis-password>

taskforge:
  profile: ./data/uploadPath
  rocketmq:
    enabled: false
```

### 3. 启动后端服务

在仓库根目录编译并启动 `taskforge-admin`（默认监听端口 `1234`）：

```bash
mvn clean install -DskipTests
mvn -pl taskforge-admin spring-boot:run
```

启动成功后可访问 API 文档：
- Knife4j 在线文档：`http://localhost:1234/doc.html`

### 4. 启动前端开发服务

```bash
cd taskforge-ui
npm install
npm run dev
```

浏览器访问 `http://localhost:5173`，开发服务器会自动将 `/dev-api`（含 WebSocket）代理至 `http://localhost:1234`。更多前端说明见 [taskforge-ui/README.md](taskforge-ui/README.md)。

---

## 常用开发命令

```bash
# 后端全量编译检查
mvn clean compile

# 运行后端单元测试
mvn test

# 打包后端可执行 JAR
mvn clean package -DskipTests

# 前端生产构建（产物输出至 taskforge-ui/dist）
cd taskforge-ui && npm run build
```

---

## 接口鉴权快速示例

```bash
# 1. 获取验证码状态（开启验证码时返回 uuid 与 base64 图片）
curl http://localhost:1234/captchaImage

# 2. 登录获取 Token
curl -X POST http://localhost:1234/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"<your-password>"}'

# 3. 携带 Bearer Token 请求用户信息与动态路由
curl http://localhost:1234/getInfo -H "Authorization: Bearer <token>"
curl http://localhost:1234/getRouters -H "Authorization: Bearer <token>"
```
