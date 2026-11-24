# Sprint P 学习计划：流程平台

> 配套计划：[16-sprint-p-workflow-platform.md](./16-sprint-p-workflow-platform.md)  
> 代码指引：[16-sprint-p-code-guide.md](./16-sprint-p-code-guide.md)  
> 参照项目：`E:\pmhub-boot`（只读对照）  
> 写代码项目：`E:\TaskForge`

## 0. 怎么用这份计划

每次只推进一个小步骤，顺序固定：

1. 先看 pmhub 对应文件，理解它为什么这么写。
2. 再看 TaskForge 现有代码 / code-guide 里的目标写法。
3. 自己写代码，不要直接整段复制。
4. 写完跑该步骤的「验证」。
5. 验证通过后更新 `plan/PROGRESS.md`，再进下一步。

重要差异先记住：

- pmhub 用 `BO / VO / Table2DataInfo / ExcelUtil`，TaskForge 这版走 **entity + `R<T>` / `R<Page<T>>`**，风格对齐 `SysPostController`。
- Flowable 的 `Model.category` / 部署 category 存的是**分类编码 code**，不是 `categoryId`。
- `pmhub_wf_category`、`pmhub_wf_form` 的主键是 `bigint` 但不是自增，所以实体用 `@TableId(type = IdType.ASSIGN_ID)`。
- 这几张表逻辑删除列是 `del_flag`，不是全局默认的 `deleted`，所以要写 `@TableLogic(value = "0", delval = "2")`。
- 大整数主键返回前端要加 `@JsonSerialize(using = ToStringSerializer.class)`，不然 JS Number 会丢精度。

## 1. 当前断点

- P0 权限常量：已完成，`PermissionConstants` 已有 `WF_CATEGORY_*`、`WF_FORM_*`、`WF_MODEL_*`、`WF_DEPLOY_*`、`WF_PROCESS_*`。
- P1 流程分类：进行中。
  - 已有文件：`WfCategory.java`、`IWfCategoryService.java`、`WfCategoryServiceImpl.java`
  - 现状：都是生成器空壳；`WfCategory` 表名写成了 `wf_category`，应为 `pmhub_wf_category`；缺 `WfCategoryMapper` 和 `WfCategoryController`。

## 2. P1 流程分类

目标：能分页查、查详情、查全部下拉、新增、修改、删除分类；删除前如果 Flowable Model 里已有该分类编码，拒绝删除。

### P1.1 修 `WfCategory` 实体

文件：`taskforge-workflow/src/main/java/com/zhq/taskforge/workflow/domain/WfCategory.java`

对照：code-guide P1.1；pmhub `pmhub-workflow/.../domain/WfCategory.java`

要点：

- `@TableName("pmhub_wf_category")`
- `delFlag` 加 `@JsonIgnore`
- 保留 `@TableId(type = IdType.ASSIGN_ID)`、`@JsonSerialize`、`@TableLogic(value = "0", delval = "2")`

验证：能被 MyBatis-Plus 识别，字段和 `sql/pmhub_20240305.sql` 的 `pmhub_wf_category` 对齐。

### P1.2 新建 `WfCategoryMapper`

文件：`taskforge-workflow/src/main/java/com/zhq/taskforge/workflow/mapper/WfCategoryMapper.java`

对照：pmhub `WfCategoryMapper.java`

要点：继承 `BaseMapper<WfCategory>`，加 `@Mapper`。不用写 XML。

验证：`TaskForgeApplication` 的 `@MapperScan` 已包含 `com.zhq.taskforge.workflow.mapper`。

### P1.3 重写 `IWfCategoryService`

文件：`taskforge-workflow/src/main/java/com/zhq/taskforge/workflow/service/IWfCategoryService.java`

对照：code-guide P1.3；pmhub `IWfCategoryService.java`

建议接口：

```java
Page<WfCategory> list(Long pageNum, Long pageSize, WfCategory query);
List<WfCategory> listAll();
WfCategory getById(Long categoryId);
void add(WfCategory category);
void edit(WfCategory category);
void delete(List<Long> categoryIds);
```

不要沿用现在的 `insert/updateById/deleteById` 命名，和 code-guide 保持一致，后面 Controller 才好写。

### P1.4 重写 `WfCategoryServiceImpl`

文件：`taskforge-workflow/src/main/java/com/zhq/taskforge/workflow/service/impl/WfCategoryServiceImpl.java`

对照：pmhub `WfCategoryServiceImpl.java`；重点看 `deleteWithValidByIds`

要点：

- 继承 `FlowServiceFactory`，这样能直接用 `repositoryService`
- 注入 `WfCategoryMapper`
- `list`：`categoryName` like、`code` eq、按 `categoryId` 升序
- `listAll`：不分页，按 `categoryId` 升序
- `getById`：查不到抛 `ServiceException("流程分类不存在")`
- `add`：校验名称/code 非空、code 唯一；手动 set `createBy/createTime`
- `edit`：只更新白名单字段；如果 code 变了且旧 code 已被模型引用，拒绝；新 code 要唯一
- `delete`：逐个分类用 `repositoryService.createModelQuery().modelCategory(code).count()` 判断；每次循环新建 query

pmhub 的坑：它循环外复用 `ModelQuery`，我们不要学这个写法。

### P1.5 新建 `WfCategoryController`

文件：`taskforge-admin/src/main/java/com/zhq/taskforge/web/controller/workflow/WfCategoryController.java`

对照：pmhub `WfCategoryController.java`；TaskForge 风格参考 `SysPostController`

接口：

| 方法 | 路径 | 权限 |
|------|------|------|
| GET | `/workflow/category/list` | `workflow:category:list` |
| GET | `/workflow/category/listAll` | `workflow:category:listAll` 或 `workflow:category:list` |
| GET | `/workflow/category/{categoryId}` | `workflow:category:query` |
| POST | `/workflow/category` | `workflow:category:add` |
| PUT | `/workflow/category` | `workflow:category:edit` |
| DELETE | `/workflow/category/{categoryIds}` | `workflow:category:remove` |

要点：返回 `R<Page<WfCategory>>` / `R<List<WfCategory>>` / `R<Void>`；加 `@Operation`、`@Log`、`@PreAuthorize`。

### P1.6 编译与验证

编译：

```powershell
mvn clean install -DskipTests
mvn -pl taskforge-admin spring-boot:run
```

验证：

1. `POST /workflow/category` body：`{"categoryName":"任务审批","code":"task","remark":"项目任务审批"}`
2. `GET /workflow/category/list`：`categoryId` 应是字符串
3. 再新增同样 code：应报「分类编码[task]已存在」
4. 新增 `{"categoryName":"临时","code":"tmp"}` 后删除：库里 `del_flag=2`，list 查不到

---

## 3. P2 流程表单

目标：建表单 CRUD，并把 `WfDeployForm` 实体/Mapper 先准备好；真正绑定放在 P3 部署后。

要读：

- pmhub `WfFormController`
- pmhub `WfFormServiceImpl`
- pmhub `WfDeployFormServiceImpl#saveInternalDeployForm`（先理解，不急着实现）
- code-guide P2

文件：

- `workflow/domain/WfForm.java`
- `workflow/domain/WfDeployForm.java`
- `workflow/mapper/WfFormMapper.java`
- `workflow/mapper/WfDeployFormMapper.java`
- `workflow/service/IWfFormService.java`
- `workflow/service/impl/WfFormServiceImpl.java`
- `admin/.../controller/workflow/WfFormController.java`

要点：

- `WfForm.content` 存表单 JSON 字符串
- 保存前用 fastjson2 校验 JSON 合法
- 列表不返回 `content`，详情返回
- `WfDeployForm` 是联合主键思路，实体不写 `@TableId`

验证：能增删改查表单；非法 JSON 被拒绝。

---

## 4. P3 模型保存与部署

目标：能保存 BPMN 模型、部署成流程定义、导出 XML。

要读：

- pmhub `WfModelController`
- pmhub `WfModelServiceImpl` 的 save / deploy
- code-guide P3

文件：

- `workflow/domain/bo/WfModelBo.java`
- `workflow/domain/vo/WfModelVo.java`
- `workflow/service/IWfModelService.java`
- `workflow/service/impl/WfModelServiceImpl.java`
- `workflow/utils/BpmnUtils.java`
- `workflow/mapper/WfModelDeployMapper.java`
- `admin/.../controller/workflow/WfModelController.java`

要点：

- 保存时写 Flowable `Model`，同时写 `pmhub_wf_model_deploy`
- 部署时 `repositoryService.createDeployment().addBytes(...).deploy()`
- 部署成功后写 `pmhub_wf_deploy_form` 快照
- 导出用文件流返回 bpmnXml

验证：用 `task-approve.bpmn20.xml` 部署后，`GET /workflow/process/definition/{key}` 能看到新版本。

---

## 5. P4 部署管理

目标：看部署列表、挂起、激活、删除。

要读：

- pmhub `WfDeployController`
- pmhub `WfDeployServiceImpl`
- code-guide P4

文件：

- `workflow/domain/vo/WfDeployVo.java`
- `workflow/service/IWfDeployService.java`
- `workflow/service/impl/WfDeployServiceImpl.java`
- `admin/.../controller/workflow/WfDeployController.java`

要点：

- `GET /workflow/deploy/list`：查 Flowable 部署 + `pmhub_wf_deploy_form`
- 挂起：`repositoryService.suspendProcessDefinitionById`
- 激活：`repositoryService.activateProcessDefinitionById`
- 删除部署：有运行中实例则拒绝

验证：挂起后 start 失败；激活后 start 恢复。

---

## 6. P5 流程实例

目标：我的申请、实例详情、发起人取消。

要读：

- pmhub `WfInstanceController`
- pmhub `WfInstanceServiceImpl`
- code-guide P5

文件：

- `workflow/domain/vo/WfInstanceVo.java`
- `workflow/domain/WfCancel.java`
- `workflow/mapper/WfCancelMapper.java`
- `workflow/service/IWfInstanceService.java`
- `workflow/service/impl/WfInstanceServiceImpl.java`
- `admin/.../controller/workflow/WfInstanceController.java`

要点：

- `GET /workflow/instance/my`：`historyService` 查 `startedBy = 当前用户`
- 取消：`runtimeService.deleteProcessInstance`，insert `pmhub_wf_cancel`
- 业务侧 `approved` 按驳回处理，复用 L 里的回写逻辑

验证：发起人能看到我的申请；取消后实例结束。

---

## 7. P6 办理动作

目标：在已有 `WfTaskController` / `WfTaskServiceImpl` 上加 claim / transfer / delegate / copy。

要读：

- pmhub `WfTaskServiceImpl` 的 claim / transfer / delegate
- pmhub `WfCopy` 相关 Service
- code-guide P6

文件：

- `workflow/domain/WfCopy.java`
- `workflow/domain/bo/WfCopyBo.java`（如需要）
- `workflow/mapper/WfCopyMapper.java`
- `workflow/service/IWfCopyService.java`
- `workflow/service/impl/WfCopyServiceImpl.java`
- 改 `IWfTaskService` / `WfTaskServiceImpl`
- 改 `WfTaskController`

要点：

- `claim`：`taskService.claim(taskId, userId)`
- `transfer`：`taskService.setAssignee(taskId, targetUserId)`
- `delegate`：`taskService.delegateTask`，规则照抄 pmhub，不自己发明
- `copy`：insert `pmhub_wf_copy`，`GET /workflow/task/copyList` 查抄送给当前用户

验证：转办后原办理人待办消失、目标用户出现；抄送列表能查到。

---

## 8. P7 结束回调

目标：流程结束时统一回写业务状态，不要在 complete 里再写一套 if/else。

要读：

- pmhub `GlobalProcessEndListener`
- code-guide P7
- TaskForge 现有 `WfTaskServiceImpl.complete/reject` 里的状态回写

文件：

- `workflow/support/WfBizStatusSync.java`
- `workflow/listener/GlobalProcessEndListener.java`
- `workflow/config/FlowableListenerConfig.java`

要点：

- 抽出 L3 的同一套 status 回写逻辑
- 结束事件触发时调用同一个 sync
- 验证「保存模型 → 部署 → start → complete」后业务 status 变成进行中

---

## 9. Sprint P 总体验收

- [ ] 能新建分类、保存 BPMN、部署后待办可办
- [ ] 挂起后不能再启该定义；激活后恢复
- [ ] 转办后原办理人待办消失、目标用户出现
- [ ] 抄送写入 `pmhub_wf_copy`，被抄送人可查列表
- [ ] 发起人能看到「我的申请」，取消后实例结束

编译命令：

```powershell
mvn -pl taskforge-admin -am -DskipTests compile
```

改了 common / workflow 后建议：

```powershell
mvn clean install -DskipTests
mvn -pl taskforge-admin spring-boot:run
```

## 10. 当前第一步

先做 **P1.1**：修 `WfCategory.java` 的 `@TableName` 和 `delFlag` 的 `@JsonIgnore`。改完回来继续 P1.2。
