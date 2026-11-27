# 当前学习进度

> 每个新对话 AI 先读本文件，再读「正在做」指向的计划。  
> 每完成一个步骤（如 M1、L2、F08-3），就更新本文件；只保留当前状态，历史看 git log。  
> 参照项目：`E:\pmhub-boot`（只读对照，不改）；写代码：`E:\TaskForge`。

## 正在做

- **计划**：[25-sprint-x-es-mongo-ai.md](./backend/25-sprint-x-es-mongo-ai.md)（ES + Mongo + 大模型）  
- **后端已完成**：Sprint A–W（业务功能面）；回归问题已修  
- **当前步骤**：拍板 X 范围（一次一题）→ 再开 X1 基础设施  
- **写到哪**：计划草稿已落；pmhub 单体里几乎无可抄实现，按 TaskForge 自接。  
- **卡住的点**：等你确认首版范围（部署位置 / 先做哪块 / 大模型选哪家等）。
- **顺手修**（2026-11-27）：服务监控/进首页被踢登录 —— `TokenService` 静态 JWTSigner（Mac 非线程安全）并发验签失败；已改为每次新建 signer + Security `STATELESS` + 动态路由挂到 RootLayout。
- **前端 UI**（2026-11-27）：Apple HIG 全站美化 + 浅/深色主题已落地，`npm run build` 通过；计划见 [20-ui-redesign-cursor.md](./frontend/20-ui-redesign-cursor.md)。
- **前端卡顿/体验**（2026-11-27）：`v-hasPermi` 改 `display:none`（禁 `removeChild`）；全站去掉表格 `fixed="right"`；任务列表操作列收束为「详情/编辑 + 更多」；WS 重连耗尽提示。
- **系统接口 + 体验收尾**（2026-11-27）：补 `tool/swagger/index` iframe→Knife4j；下拉菜单懒挂载；`TfFileButton` 替代易重复的 el-upload；vite 拆 vue/element chunk。

## 已完成

- **Sprint W Outbox + RocketMQ**（后端验收，2026-11-27 起联调）：
  - `tf_message_outbox`；afterCommit 快路径 + 30s PENDING 兜底 Relay。
  - `QueueMessageSender` 入队；`SiteMessageConsumer` → `DbMessageSender`。
  - `GET /tool/async/list`、`PUT /tool/async/retry/{id}`；权限 `tool:async:list|retry`。
  - 指南：[23-sprint-w-code-guide.md](./backend/23-sprint-w-code-guide.md)。

- **Sprint V WebSocket + 前端 F18**（2026-11-25 联调）：
  - `/websocket/message?token=` 握手验 JWT；`WebSocketUsers` 按 userId；同用户踢旧连接。
  - `DbMessageSender` insert 后 `RealtimeMessagePush`；`onlineCount` / `pushTest`。
  - 前端 `utils/websocket.js`、layout 通知 + 刷新未读；vite `ws: true`。
  - 指南：[22-sprint-v-code-guide.md](./backend/22-sprint-v-code-guide.md)。

- **前端 Sprint 17 站内消息**（2026-11-25）：顶栏铃铛 + `MessageDrawer`；`api/oa/message.js`；bizType 跳转。

- **Sprint U 消息 / 企微 / OAuth2**（2026-11-25 联调）：
  - U1–U2：`MessageSender`、指派 / 逾期 Job / 审批挂点；`/oa/message/my|read`。
  - U3：`WxBizMsgCrypt` 密文回调；`WxMessageSender` 开关。
  - U4：`/oauth2/authorize|agree|token|client`；demo 客户端换本系统 JWT。

- **前端 Sprint 14 公共网盘**（2026-11-24 联调通过，对齐后端 T）：
  - `api/public/{file,link}.js`；`views/public/file/index.vue`、`views/public/share/index.vue`。
  - 常量路由 `/public/file`、公开页 `/share?token=`（`meta.public`）；匿名 open 用独立 axios。
  - 面包屑进目录、上传/mkdir/重命名/删除/分享复制链接/停用。

- **Sprint T 公共文件与分享**（2026-11-24 验收）：
  - `/public/file`：list/mkdir/upload/rename/delete/download（仅本人或超管）。
  - `/public/link`：create（UUID token，默认 7 天）、list、disable；`/public/link/open` 匿名白名单。
  - T3：`pmhub_public_file_cache.hit_count` SQL +1。
  - DDL/菜单：`sql/sprint-t-public-file.sql`、`sql/sprint-t-public-file-menu.sql`；指南：[20-sprint-t-code-guide.md](./backend/20-sprint-t-code-guide.md)。
  - 冒烟：非空文件夹拒删；停用/删文件后 open 失败；匿名 open 成功。

- **前端 Sprint 13 文档**（2026-11-24 联调通过，对齐后端 S）：
  - `api/document/{type,data}.js`；`views/document/{type,data}/index.vue`。
  - 常量路由 `/document/type`、`/document/data`；菜单 component 已入库。
  - 详情可下载关联项目附件（`/project/file/download`）。

- **Sprint S 文档类型与文档数据**（2026-11-24 验收）：
  - `taskforge-project`：`DocumentType`/`DocumentData` + Service/Controller（`/document/type`、`/document/data`）。
  - 类型树（pid）；删类型拒子节点/仍有文档；文档必填标题·类型·项目；可选 `fileId` 须同项目。
  - DDL：`sql/sprint-s-document.sql`（补 project_id/content/file_id/deleted）+ `sql/sprint-s-document-menu.sql`。
  - 冒烟：树增删约束、按项目过滤、附件校验、软删后列表不可见。

- **前端 Sprint 12 物料**（2026-11-24 联调通过，对齐后端 R）：
  - `api/materials/materials.js` + `views/materials/list/index.vue`（CRUD / 导入导出 / 配置流程 / 报废）。
  - 常量路由 `/materials/list`；`COMPONENT_ALIAS` 兼容 `pmhub-materials/materials`。
  - 权限字补齐：`sql/sprint-r-materials-menu-perms.sql`（remove / import / approvalSet / scrap）。

- **Sprint R 物料与报废审批**（2026-11-24 验收）：
  - 新模块 `taskforge-materials`：主数据 CRUD + EasyExcel 导入导出。
  - workflow：审批配置 `materials_scrap`、报废发起、`WfBizStatusSync` 扣/不扣库存；备注流水即 R5。
  - 建表：`sql/sprint-r-materials-scrapped-process.sql` 已执行。
  - 冒烟：未配置拒绝；配置 `task_approve` 后发起 → 待办 → 通过库存 100→90；驳回库存不变；审批中改库存拒绝。
  - 指南：[18-sprint-r-code-guide.md](./backend/18-sprint-r-code-guide.md)。

- **前端 Sprint 11 系统与任务边角**（2026-11-24 联调通过，对齐后端 Q）：
  - F11-1：用户导出/导入；角色页「分配用户」已分配/未分配 + 增量绑定。
  - F11-2：顶栏头像上传；后端 `/profile/**` 静态映射 + Security permitAll；`getInfo` 带回相对 URL。
  - F11-3：登录页注册；`sys.account.registerUser=false` 时提示「未开放注册」。
  - F11-4：`/project/task-type` 常量路由 + CRUD；新建任务可选类型；被引用删除失败。
  - F11-5：status=4 显示认领 → 未开始。
  - F11-6：附件多选 zip（PK）；任务附件抽屉可选 template（id=任务 id）。
  - 顺手：`FilePanel` 模板选项只在任务侧出现（对齐 `UploadTemplateFileExecutor`）。

- **Sprint Q 系统边角 + 任务协作缺口**（2026-11-24 实现）：
  - Q1：用户 Excel 导入导出；`/system/user/authRole/*` 已分配/未分配/增量绑定。
  - Q2：`POST /system/user/profile/avatar`。
  - Q3：`POST /register` + `sys.account.registerUser` 开关；默认角色 id=2。
  - Q4：`GET /common/download?path=`（限 profile 内）。
  - Q5：`/project/taskType` CRUD；任务 add 可挂 `taskTypeId`。
  - Q6：`UploadTemplateFileExecutor`（type=template）。
  - Q7：`POST /project/file/zip`。
  - Q8：`POST /project/log/list`。
  - Q9：`POST /project/task/claim`（待认领→未开始）。
  - 指南：[17-sprint-q-code-guide.md](./backend/17-sprint-q-code-guide.md)。

- **前端 Sprint 10 流程平台页**（2026-11-24，对齐后端 P）：
  - API：`category` / `form` / `model` / `deploy` / `instance`；`task` 增 claim·transfer·delegate·copy·claimList·copyList；`process.start`。
  - 页面：分类、表单（JSON 文本）、模型（粘贴/导入 XML、部署、导出）、部署（挂起/激活/删）、我的申请（取消）、待签、抄送我的、发起（按 key 联调）、待办加转办/委派/抄送。
  - `COMPONENT_ALIAS`：`workflow/work/{own,copy,claim,todo,finished}` → 对应 views。

- **Sprint P 流程平台**（2026-11-24 验收）：
  - P0–P3：分类 / 表单 / 模型 / 部署（含表单快照 `formKey=key_{formId}`）。
  - P4：定义挂起 / 激活；挂起后不能再启。
  - P5：我的申请、详情、发起人取消；`WfBizStatusSync.onRejected`。
  - P6：签收 / 转办 / 委派 / 抄送 / claimList / copyList；complete 支持 `resolveTask`。
  - P7：`GlobalProcessEndListener` + `FlowableListenerConfig` 注册 `PROCESS_COMPLETED`；`complete` 去掉过渡 `onApproved`，通过路径由监听回写（`isFailOnException=true`）。
  - 冒烟（P7）：`startTaskApprove` → `complete` → 任务 status=进行中、`approved=1`、`instance_id` 空、`my`=已完成；`reject` → status 回未开始、`approved=2`、`my`=已驳回。
  - 完整代码见 [16-sprint-p-code-guide.md](./backend/16-sprint-p-code-guide.md)。

- **Sprint O 代码生成 + 前端 16**（2026-11-13 验收，O2-3 起由助手代写）：
  - 新模块 `taskforge-generator`：`VelocityConfig` 单例引擎、非静态 `GenConfig`（`application.yml` 的 `gen:`），由 `GenTableServiceImpl` 注入后当参数传给静态 `GenUtils`。
  - 导入：`information_schema` 读表和列，排除 qrtz/gen/ACT/FLW；`GenUtils` 推断 Java 类型、查询方式、控件；去重、已导入报错，事务。
  - `/tool/gen`：list、db/list、`{tableId}`、importTable、PUT（只改白名单字段，列必须属于该表）、DELETE（连列一起删）、preview、download（zip，`filename*=utf-8''`），权限 `tool:gen:*`。
  - 6 个模板改成 TaskForge 风格：MP `BaseMapper` + `LambdaQueryWrapper`、`R<Page<X>>`、`hasAnyAuthority`、`@Log`、`LocalDateTime`。只做 crud 单表。
  - 测试：generator 7 个、admin 9 个；生成的 `sys_notice` 代码用 javac 编译通过。
  - 前端 `views/tool/gen`：导入弹窗、编辑（基本 / 字段 / 生成信息三页签）、预览（按文件切换）、下载 zip、删除。浏览器联调全流程通过，操作日志 4 条均成功。

- **Sprint N 服务 / 缓存监控**（2026-11-13 验收）：
  - N1 `GET /monitor/server`：Oshi 6.6.5，`Server.copyTo()` 汇总 CPU（两次采样）/ 内存 / JVM / 系统 / 磁盘。
  - N2 `GET /monitor/cache`：`serverCommands().info()` 挑 4 个字段 + `dbSize` + 三个前缀用 SCAN 计数，不用 KEYS。
  - N3 `DELETE /monitor/cache/clear?prefix=`：白名单精确匹配，SCAN 每 100 个删一批，单独权限 `monitor:cache:remove`（菜单 2179），`@Log` 用 CLEAN。
  - N4 `GET /monitor/server/pool`：Hikari `HikariPoolMXBean`，返回 active/idle/total/waiting/max。不引入 Druid。
- **前端 15 监控页**（2026-11-13 联调通过）：`views/monitor/server`（CPU、内存、服务器、连接池、JVM、磁盘）、`views/monitor/cache`（Redis 概况 + 前缀数量）；路由加了不带 name 的 404 兜底页，无权限用户直接输入地址不再白屏。

- **Sprint M 项目域加深**（2026-11-10 验收）：
  - M1 阶段管理：`/project/stage/*`，阶段增删改查 + 设为当前阶段。
  - M2 工时：`/project/task/workTime/add|list|delete`，单条 0 < h ≤ 24、一位小数，list 带昵称 + 总工时。
  - M3 日志分流：`/project/task/log/list` 加 `logType`（null / -1 全部，1 动态仅 editTask，2 交付物，3 评论），返回 `TaskLogVO`（含 nickName / logTypeName）。
  - M4 编辑字段日志：`edit` 手写白名单对比（名称 / 状态 / 执行人昵称 / 优先级），多项合成一条，无变化不写。
  - M5 提醒记录：`ProjectTaskNotify` + `POST /project/task/notify/list`；`TaskNotifyJob`（`taskNotifyTask.notifyDueSoon()`，SQL 内 DATEDIFF = notify_day + not exists 去重 task_id+close_time+overdue=0），只落记录不发企微。冒烟：执行两次只 1 条、截止时间改后再提醒、对照任务不提醒。sys_job 里**没有留**正式定时任务，要用时在「定时任务」页新增，cron `0 0 9 * * ?`。
- **前端 09 阶段 / 工时 / 动态**（2026-11-10 联调通过）：项目行「阶段」抽屉（增删改、设当前）；任务列表加「阶段」列、编辑框加优先级；任务抽屉动态四个筛选 + 「工时」页签（登记 / 列表 / 合计 / 删自己的）。顺手修了 `/project/task` 路由丢失（前端 04 起任务页空白）。
- 已定设计：删除阶段时只统计 `deleted = 0` 的任务。以后做「恢复任务」时，若原阶段已删，改挂到项目当前阶段。

## 待收尾

- N 遗留：
  - 无权限返回 `code=500 "系统内部错误: Access Denied"`，不是 403。在 `GlobalExceptionHandler` 单独处理 `AccessDeniedException` 即可，影响所有接口，改完要先 install framework。
  - N4 格式小点：`HiKari` 拼写、`//2.获取MaxBean` 注释、第 51 行缩进、变量名 `linkedHashMap`；`CacheController` 里「不允许清楚改前缀」文案。
  - 菜单 114「缓存列表」（`monitor/cache/list`）前后端都没做，仍是建设中页。

- 前端 09 工时「只能删自己的」只用 admin 验过，普通用户登录时可补测一次。
- M 遗留小点（不影响验收，有空再改）：
  - `ProjectStageServiceImpl.setCurrent` 第 226 行应比 `getProjectStageId()`。
  - 任务 `edit` 不校验 `status` / `taskPriority` 取值（传 99 会落库），`userId` 不校验存在。
  - `TaskNotifyJob` 日志只打第一条 taskId。
  - 可选加分：M4 手写白名单重构成注解 + 反射通用版（修掉 pmhub `FieldUtils` 的坑），拿「编辑项目」做第二个使用者。
- 前端 08：代码已完成，待联调 → [frontend/08](./frontend/08-sprint-workflow-polish.md) §4

## 后续项目

- TaskForge 完成后开工 **FlashTix 闪票**（高并发演出票务 + 营销交易平台），资料统一放在 `E:\FlashTix\docs\`，总览在 `E:\FlashTix\docs\01-总览\FlashTix项目总览.md`

## 卡住的点 / 下次要问的

- —

## 构建与启动注意

- 只改 `src/` 下的文件，**不要改 `target/`**（clean / install 会清空重建，改动会丢）。
- mvn 输出「Nothing to compile」时用 `clean compile`，否则 IDE 生成的 class 会掩盖编译错误。
- **IDE 会自动编译到 `target/classes`，写到一半生成的坏 class 会被 `mvn install` 直接打进 jar**（运行时报 `Unresolved compilation problems`）。改完代码后用 `mvn clean install -DskipTests` 最稳。
- 改了 admin 以外的模块（project / common 等）后，先在根目录 install，再 `mvn -pl taskforge-admin spring-boot:run`；否则 admin 用 `D:\maven\repository` 里的旧 jar，报 ClassNotFoundException。
- 远程 MySQL 在 192.168.5.16:3306，连不上时先 `Test-NetConnection 192.168.5.16 -Port 3306`，再去 Ubuntu 上启动 MySQL。

## 学习偏好

- 一次只推进一个小步骤：先讲 pmhub 里对应的写法和思路，再让我自己写，写完帮我检查。
- 我说「直接写」时才整段代码给出；骨架可由助手写，关键逻辑留 `【学员填写】`。
- 思考题直接附答案（放在题目后面）。
- 从 N2 起，Controller 也由我自己写；助手只讲思路、给提示、写完后检查，不再写骨架。测试也是我自己来。
