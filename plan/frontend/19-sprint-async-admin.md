# 前端 Sprint 19：异步投递运维（对齐后端 W）

> **编号**：`plan/frontend/19`  
> **状态**：联调通过（列表/重放；全链路 DONE 需 MQ 可达）

## 验收勾选（2026-11-27）

- [x] 能看到失败记录及错误信息、重试次数  
- [x] 重放后离开 FAILED（→ PENDING）；MQ 未通时停在 PENDING 属预期  
- [x] 菜单 `系统工具 → 异步消息` + 权限字已入库  
- [x] 页面不引导安装 RocketMQ  
- [x] Job/Consumer 正常时最终 DONE、收件箱有信（SSH 隧道 + `dev,local` 已验）  
> **目标**：管理员查看 Outbox（`tf_message_outbox`）失败/待处理记录，并手工重新入队。  
> **前置**：后端 W1–W4；业务已改为先写 Outbox 再经 RocketMQ 消费。  
> **不做**：RocketMQ 官方控制台替代页、在业务页展示队列、教用户「如何安装 MQ」。

---

## 0. 范围

```text
F19-1  列表（默认失败；可看全部 status）
F19-2  单条重放（→ PENDING，等 Relay）
F19-3  菜单仅管理员 / 权限字
```

**协作**：表格壳可由助手写；筛选项与重放确认搜 `【学员填写】`。

---

## 1. 后端接口速查

| 动作 | 方法 | 路径 | 说明 |
|------|------|------|------|
| 列表 | GET | `/tool/async/list?status=` | 分页。`0` PENDING / `1` SENT / `2` DONE / `3` FAILED |
| 重放 | PUT | `/tool/async/retry/{id}` | FAILED→PENDING 并触发异步 trySend；本请求不落收件箱 |

列：topic、tag、body 摘要、status、retryCount、errorMsg、mqMsgId、时间。body 为 JSON，表格截断，点开再看全文。

重放成功提示建议：**「已重新入队并触发投递」**（不是「已进收件箱」；正常会很快 SENT→DONE）。

---

## 2. 前端落位

```text
taskforge-ui/src/
  api/tool/async.js
  views/tool/async/index.vue
```

挂在「系统工具」。`v-hasPermi` 用后端落地的权限字（如 `tool:async:list`）。

---

## 3. 分阶段要点

- 默认筛 `status=3`（FAILED）。  
- 重放二次确认；刷新后应变为 PENDING 或后续 DONE。  
- 不要在点击后前端自己往铃铛插消息。  
- topic/tag 可用中文映射：`site_message` →「站内消息」。

---

## 4. 验收标准

- [ ] 能看到失败记录及错误信息、重试次数  
- [ ] 重放后离开 FAILED，Job/Consumer 正常时最终 DONE，收件箱有信  
- [ ] 无权限用户 403 或进不了菜单  
- [ ] 页面不引导安装 RocketMQ（运维看 Outbox 即可）

```bash
cd taskforge-ui && npm run dev
```

---

## 5. 说明

用户感知仍是 17 铃铛 + 18 通知，只是可能晚几秒（入队 → MQ → 消费）。
