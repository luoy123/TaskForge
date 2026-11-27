# 后端全功能回归（执行计划）

> 对应 Cursor Plan：`backend_smoke_regression`。状态：待确认后执行。

## 要点

- **全量**覆盖 `taskforge-admin` 全部 Controller 映射（约 200+ 路由）。
- 写操作用 `smoke_reg_` 前缀，测完清理。
- 流程必测：通过闭环 + 驳回/取消；MQ：FAILED→DONE；WS 握手。
- **企微真实推送必测**（不得 skip）：
  - 现状 `WxMessageSender` 仅为占位日志；执行时先补 `gettoken` + `message/send`。
  - `application-local.yml` 配置真实 `wx.cp.*` + 接收人 `touser`。
  - API `errcode=0` + 手机企微人工确认。
  - 回调 GET/POST 用真实 token/aesKey 密文验签。
- 只报不修（企微发送实现除外，否则无法测真实推送）；输出覆盖率 + 严重度问题清单。

完整步骤见 Cursor 计划面板中的同名 Plan。
