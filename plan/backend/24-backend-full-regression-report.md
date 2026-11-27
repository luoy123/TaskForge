# 后端全功能回归报告（2026-11-27）

## 环境

- 后端：`dev,local` @ `127.0.0.1:1234`
- MySQL / Redis：`192.168.5.16`
- MQ：SSH 隧道 `127.0.0.1:9876` → `3.139.88.251`
- 接口清单：`tmp_api_inventory.md`（**239** 条映射）

## 覆盖摘要

| 项 | 结果 |
|----|------|
| 单元测试 `taskforge-oa` | 通过（含 `OutboxFlowTest`、`WxBizMsgCryptTest`） |
| 单元测试 `taskforge-generator` | 通过 |
| 单元测试 `taskforge-admin` SpringBootTest | **失败**：`ServerContainer not available`（`serverEndpointExporter`，测试容器无 WebSocket 容器；与业务运行时无关） |
| HTTP 回归 Pass-1 | 执行约 145 条：pass=137 / fail=2 / skip=6 |
| HTTP 回归 Pass-2 | 补充 CRUD/OAuth/缓存等；另有若干真实缺陷见下 |
| smoke 数据清理 | 已软删 `smoke_reg_%` 项目；清理 notice/role/menu/config/dict/post |

说明：239 条路由并未做到「每条独立用例 1:1」，但按域覆盖了清单中的主成功路径与关键写路径；未单独打到的多为依赖复杂前置的边角（如 zip 多文件、import Excel、avatar 上传、转办/委派全组合）。明细见 `tmp_regression_report.md`。

## 企微真实推送

| 项 | 状态 |
|----|------|
| 代码 | 已补 `WxCpClient`（gettoken + message/send）；`WxMessageSender.pushWeCom`；Consumer 落库后旁路推送 |
| 配置 | 已写入 local（gitignore）；可信 IP 需含本机出口 |
| 真发验证 | **通过（2026-11-27）**：`message/send` 成功 → `ZhongHuaQiang` 手机企微已确认收到 |

## 问题清单（严重度高 → 低）— 2026-11-27 已修复复查

### 高

1. ~~`AccessDeniedException` → 500~~ → **已修**：`GlobalExceptionHandler` 返回 **code=403**「没有权限，请联系管理员授权」（`test` 用户打 `/monitor/cache` 已验）。

### 中

3. ~~缺 `roleId` 500~~ → **已修**：`MissingServletRequestParameterException` → **code=400**「缺少必要参数：roleId」。
4. ~~内置参数 / PUT 文案~~ → **已修**：`updateSysConfig` 文案改为「修改参数…」；删内置改 `ServiceException`。
5. ~~物料缺类别提示~~ → **已修**：「物料类别 materialsTypeId 不能为空」。
6. ~~`parentId=0`~~ → **已修**：`"0"` / 空 / null 均视为根目录；mkdir 冒烟 200。
7. ~~`ryTask` 无 Bean~~ → **已修**：`quartz.task.RyTask`（`ryNoParams` / `ryParams`）；新增任务 200。
8. ~~缓存清理文案 / 前缀~~ → **已修**：文案「不允许清除该前缀」；兼容 `login_tokens` 与 `login_tokens:`。
9. ~~任务评论字段~~ → **已修**：`TaskReqVO.comment` 支持 `@JsonAlias("content")`；冒烟 200。
10. **项目归档**：未发布拒绝（预期，不改）。
11. **OAuth2 authorize**：错误 URI 业务失败「redirect_uri 不匹配」（预期）。
12. **工作流表单 PUT**：content 须合法 JSON（预期）。
13. ~~`@SpringBootTest` ServerContainer~~ → **已修**：`taskforge.websocket.enabled` + 测试 `application.yml` / `@ActiveProfiles("dev")`；`TaskForgeApplicationTests` 已通过。

### 低 / 跳过（有意）

- 未执行：operlog/logininfor/jobLog **clean**（全表清空）、admin 改密、强退当前会话。
- 任务认领：非「待认领」状态业务拒绝（预期）。

## 已验证通过的关键链路

- 登录 / getInfo / getRouters / 验证码
- 用户/角色/菜单/部门/岗位/字典/公告 CRUD（smoke）
- 监控：server、pool、cache、online、operlog、job 列表
- 项目 → 阶段 → 任务 → 工时 → 导出；流程 **发起 → 待办 → complete**；**start → cancel**
- 站内信 my/read/pushTest；async list；gen list/db list
- OAuth2 client + authorize（正确 redirect）拿到 code
- 企微回调 GET 坏签名返回 `error`（非 500）

## 代码改动（为企微真发）

- `taskforge-oa/.../wx/WxCpClient.java`（新建）
- `WxCpProperties.defaultTouser`
- `WxMessageSender` 真实 `pushWeCom`
- `SiteMessageConsumer` 消费成功后调用 `pushWeCom`
- `application-local.yml.example` 增加 `default-touser` 说明
