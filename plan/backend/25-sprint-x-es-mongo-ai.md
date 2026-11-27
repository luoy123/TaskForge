# Sprint X：ES + Mongo + 大模型（增值能力）

> **状态**：规划中（待范围拍板）  
> **对照结论（已核实）**：你手上的 **`E:\pmhub-boot` 单体** 里，`pom` / `application*.yml` / 各模块 Java **都没有** Elasticsearch、MongoDB、ChatGPT/讯飞星火依赖或业务代码。  
> README 技术表和演示文案是「整套 PmHub 生态/就业项目宣传」口吻；`article/01` 写明的**单体技术栈**只有 Boot2 + MySQL + Redis + Flowable 等。ES/Mongo/大模型若存在，应在**另一套微服务仓库**或未开源扩展里，**不能从本单体抄类**。  
> TaskForge 做这三项 = 自研增值旁路，不 1:1 抄 pmhub。  
> **原则**：MySQL 仍是主库；ES / Mongo / LLM 都是**可开关的旁路**，挂不上也不拖垮登录与审批。

## 为什么做

| 技术 | 学习点 | 建议接到 TaskForge 的场景 |
|------|--------|---------------------------|
| Elasticsearch | 倒排索引、中文分词、同步 | 项目名 / 任务标题+描述 **全文搜索**（替代 `LIKE %x%`） |
| MongoDB | 文档模型、灵活 schema | **AI 对话历史**、或操作日志冷归档（不规则 JSON） |
| ChatGPT / 讯飞星火 | HTTP 调大模型、提示词、流式可选 | 「帮我写任务描述 / 摘要评论 / 问答」小助手 |

## 明确不做（首版）

- 微服务拆分、Nacos  
- 用 Mongo 替换项目/任务主表  
- 企业级 RAG 知识库、向量库（可后续 Sprint）  
- 同时接两家大模型并做复杂路由（首版 **一家** 或统一 Provider 接口只接一家）

## 建议切片（拍板后拆步骤）

```text
X1  基础设施：Docker 起 ES + Mongo；application-local 开关
X2  ES：任务/项目索引 + 增删改同步 + /search API
X3  Mongo：对话会话集合（或选「日志归档」）
X4  LLM：Provider 接口 + 一家实现 + /ai/chat API
X5  前端：全局搜索框 + AI 抽屉（另开 frontend/20）
```

## 待用户确认

见对话提问（一次一题）。确认后把答案写回本节，再改 `PROGRESS.md` 开始 X1。

## 验收草案（范围确认后细化）

1. `taskforge.ai.enabled` / `elasticsearch.enabled` / `mongodb.enabled` 为 false 时应用正常启动。  
2. ES：改任务标题后，搜索能命中新标题。  
3. Mongo：一轮对话后集合里有文档。  
4. LLM：配置密钥后 `/ai/chat` 返回非空回复；密钥错误有业务提示。
