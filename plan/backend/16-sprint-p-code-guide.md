# Sprint P 完整代码指南（P1–P7）

> 配套计划：[16-sprint-p-workflow-platform.md](./16-sprint-p-workflow-platform.md)  
> 用法：按 P1 → P7 顺序敲。每一步末尾有「验证」，验证通过再进下一步。  
> 包名前缀：`com.zhq.taskforge.workflow`（下文简写为 `workflow.`），Controller 在 `com.zhq.taskforge.web.controller.workflow`。

---

## 先看清楚的几件事（写之前必读）

| 现状                                                                          | 影响                              | 本指南的处理                                                                            |
| --------------------------------------------------------------------------- | ------------------------------- | --------------------------------------------------------------------------------- |
| `pmhub_wf_category.category_id`、`pmhub_wf_form.form_id` 是 `bigint`，**不是自增** | 全局 `id-type: auto` 插入会报主键为空     | 实体上写 `@TableId(type = IdType.ASSIGN_ID)`（雪花 ID）                                   |
| 雪花 ID 有 19 位，JS 的 Number 只能精确到 16 位                                         | 前端拿到的 id 会被改掉末尾几位               | 主键加 `@JsonSerialize(using = ToStringSerializer.class)`，序列化成字符串                    |
| 这几张表的逻辑删除列叫 `del_flag`（`'0'` 存在，`'2'` 删除），全局配置是 `deleted`                   | 不写注解就是物理删除                      | 实体上写 `@TableLogic(value = "0", delval = "2")`                                     |
| `pmhub_wf_deploy_form` 是联合主键（deploy_id + form_key + node_key）               | MP 不支持联合主键                      | 实体不写 `@TableId`，只用 insert 和按条件查/删（启动时 MP 打一条 warn，正常）                             |
| 没有 `MetaObjectHandler`                                                      | create_by / create_time 不会自动填   | 跟 `SysPostServiceImpl` 一样在 Service 里手动 set                                        |
| `sys_menu` 里 pmhub 的流程菜单（121～130 及按钮）**都在且启用**                              | admin 登录时 `selectPermsAll` 就会拿到 | 只在 `PermissionConstants` 里加常量，不用插菜单                                               |
| Flowable 的 `Model.category` 是字符串                                            | 用分类 id 不方便                      | 模型 / 部署的 category 存**分类编码 code**（与 pmhub 一致）。计划里写的 `categoryId` 改成 `category`（编码） |
| `pmhub_wf_category` 表**没有排序列**                                              | 计划写的「排序」做不了                     | 列表按 `category_id` 升序                                                              |

改了 `taskforge-common` 和 `taskforge-workflow`，跑之前要在根目录：

```powershell
mvn clean install -DskipTests
mvn -pl taskforge-admin spring-boot:run
```

最终文件清单（✚ 新建，✎ 修改）：

```text
taskforge-common
  ✎ common/constants/PermissionConstants.java

taskforge-workflow/src/main/java/com/zhq/taskforge/workflow/
  domain/
    ✚ WfCategory.java  ✚ WfForm.java  ✚ WfDeployForm.java  ✚ WfModelDeploy.java  ✚ WfCancel.java  ✚ WfCopy.java
    bo/ ✚ WfModelBo.java  ✎ WfTaskBo.java
    vo/ ✚ WfModelVo.java  ✚ WfDeployVo.java  ✚ WfInstanceVo.java
  mapper/
    ✚ WfCategoryMapper  ✚ WfFormMapper  ✚ WfDeployFormMapper  ✚ WfModelDeployMapper  ✚ WfCancelMapper  ✚ WfCopyMapper
  utils/    ✚ BpmnUtils.java
  support/  ✚ WfBizStatusSync.java
  listener/ ✚ GlobalProcessEndListener.java
  config/   ✚ FlowableListenerConfig.java
  service/
    ✚ IWfCategoryService  ✚ IWfFormService  ✚ IWfDeployFormService  ✚ IWfModelService
    ✚ IWfDeployService    ✚ IWfInstanceService  ✚ IWfCopyService     ✎ IWfTaskService
    impl/ 对应的 ✚ *ServiceImpl，✎ WfTaskServiceImpl

taskforge-admin/.../web/controller/workflow/
  ✚ WfCategoryController  ✚ WfFormController  ✚ WfModelController
  ✚ WfDeployController    ✚ WfInstanceController  ✎ WfTaskController
```

---

## P0 权限常量

在 `PermissionConstants.java` 末尾（`GEN_CODE` 后面）加：

```java
    /**
     * 流程平台（Sprint P；对齐 sys_menu 121～130 及按钮）
     */
    public static final String WF_CATEGORY_LIST = "workflow:category:list";
    public static final String WF_CATEGORY_QUERY = "workflow:category:query";
    public static final String WF_CATEGORY_ADD = "workflow:category:add";
    public static final String WF_CATEGORY_EDIT = "workflow:category:edit";
    public static final String WF_CATEGORY_REMOVE = "workflow:category:remove";
    public static final String WF_CATEGORY_LIST_ALL = "workflow:category:listAll";

    public static final String WF_FORM_LIST = "workflow:form:list";
    public static final String WF_FORM_QUERY = "workflow:form:query";
    public static final String WF_FORM_ADD = "workflow:form:add";
    public static final String WF_FORM_EDIT = "workflow:form:edit";
    public static final String WF_FORM_REMOVE = "workflow:form:remove";

    public static final String WF_MODEL_LIST = "workflow:model:list";
    public static final String WF_MODEL_QUERY = "workflow:model:query";
    public static final String WF_MODEL_SAVE = "workflow:model:save";
    public static final String WF_MODEL_REMOVE = "workflow:model:remove";
    public static final String WF_MODEL_EXPORT = "workflow:model:export";
    public static final String WF_MODEL_IMPORT = "workflow:model:import";
    public static final String WF_MODEL_DEPLOY = "workflow:model:deploy";

    public static final String WF_DEPLOY_LIST = "workflow:deploy:list";
    public static final String WF_DEPLOY_QUERY = "workflow:deploy:query";
    public static final String WF_DEPLOY_REMOVE = "workflow:deploy:remove";
    public static final String WF_DEPLOY_STATE = "workflow:deploy:state";

    public static final String WF_PROCESS_OWN_LIST = "workflow:process:ownList";
    public static final String WF_PROCESS_QUERY = "workflow:process:query";
    public static final String WF_PROCESS_CANCEL = "workflow:process:cancel";
    public static final String WF_PROCESS_CLAIM = "workflow:process:claim";
    public static final String WF_PROCESS_CLAIM_LIST = "workflow:process:claimList";
    /** 转办 / 委派 / 抄送都算「办理」 */
    public static final String WF_PROCESS_APPROVAL = "workflow:process:approval";
    public static final String WF_PROCESS_COPY_LIST = "workflow:process:copyList";
```

---

## P1 流程分类

### 对照 pmhub

- `pmhub-workflow/.../service/impl/WfCategoryServiceImpl.java`
- 关键点：`deleteWithValidByIds` 删除前用 `repositoryService.createModelQuery().modelCategory(code).count()` 判断有没有模型引用。
- **pmhub 的坑**：它在循环外只建了一个 `ModelQuery`，循环里反复 `.modelCategory(code)`，条件是覆盖的，碰巧能用，但一旦再加别的条件就会串。我们每次循环新建一个 query。

### 思路

分类本身是普通 MP 单表 CRUD，唯一和 Flowable 有关的是：**编码 code 会被写进 Flowable 模型和部署的 category 字段**。所以：

1. code 必须唯一；
2. 已有模型引用的分类不能删；
3. 已有模型引用的分类不能改 code（改了旧模型就对不上分类了）。

### 1.1 `workflow/domain/WfCategory.java`

```java
package com.zhq.taskforge.workflow.domain;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;

import lombok.Data;

/**
 * 流程分类（pmhub_wf_category）。code 会写进 Flowable 模型 / 部署的 category。
 */
@Data
@TableName("pmhub_wf_category")
public class WfCategory {

    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long categoryId;

    private String categoryName;

    private String code;

    private String remark;

    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    /** 0 存在，2 删除 */
    @TableLogic(value = "0", delval = "2")
    @JsonIgnore
    private String delFlag;
}
```

### 1.2 `workflow/mapper/WfCategoryMapper.java`

```java
package com.zhq.taskforge.workflow.mapper;

import org.apache.ibatis.annotations.Mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhq.taskforge.workflow.domain.WfCategory;

@Mapper
public interface WfCategoryMapper extends BaseMapper<WfCategory> {
}
```

### 1.3 `workflow/service/IWfCategoryService.java`

```java
package com.zhq.taskforge.workflow.service;

import java.util.List;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.workflow.domain.WfCategory;

/**
 * 流程分类。
 */
public interface IWfCategoryService {

    Page<WfCategory> list(Long pageNum, Long pageSize, WfCategory query);

    /** 下拉用，不分页 */
    List<WfCategory> listAll();

    WfCategory getById(Long categoryId);

    void add(WfCategory category);

    void edit(WfCategory category);

    /** 有模型引用的分类拒绝删除 */
    void delete(List<Long> categoryIds);
}
```

### 1.4 `workflow/service/impl/WfCategoryServiceImpl.java`

```java
package com.zhq.taskforge.workflow.service.impl;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.common.exception.ServiceException;
import com.zhq.taskforge.common.utils.SecurityUtils;
import com.zhq.taskforge.workflow.domain.WfCategory;
import com.zhq.taskforge.workflow.factory.FlowServiceFactory;
import com.zhq.taskforge.workflow.mapper.WfCategoryMapper;
import com.zhq.taskforge.workflow.service.IWfCategoryService;

/**
 * 流程分类。
 * <p>
 * 对照 pmhub：{@code WfCategoryServiceImpl#deleteWithValidByIds}。
 */
@Service
public class WfCategoryServiceImpl extends FlowServiceFactory implements IWfCategoryService {

    @Autowired
    private WfCategoryMapper wfCategoryMapper;

    @Override
    public Page<WfCategory> list(Long pageNum, Long pageSize, WfCategory query) {
        LambdaQueryWrapper<WfCategory> qw = new LambdaQueryWrapper<WfCategory>()
                .like(StringUtils.hasText(query.getCategoryName()), WfCategory::getCategoryName, query.getCategoryName())
                .eq(StringUtils.hasText(query.getCode()), WfCategory::getCode, query.getCode())
                .orderByAsc(WfCategory::getCategoryId);
        return wfCategoryMapper.selectPage(new Page<>(pageNum, pageSize), qw);
    }

    @Override
    public List<WfCategory> listAll() {
        return wfCategoryMapper.selectList(new LambdaQueryWrapper<WfCategory>()
                .orderByAsc(WfCategory::getCategoryId));
    }

    @Override
    public WfCategory getById(Long categoryId) {
        WfCategory category = wfCategoryMapper.selectById(categoryId);
        if (category == null) {
            throw new ServiceException("流程分类不存在");
        }
        return category;
    }

    @Override
    public void add(WfCategory category) {
        checkRequired(category);
        checkCodeUnique(null, category.getCode());
        category.setCategoryId(null);
        category.setCreateBy(SecurityUtils.getUsername());
        category.setCreateTime(LocalDateTime.now());
        wfCategoryMapper.insert(category);
    }

    @Override
    public void edit(WfCategory category) {
        if (category.getCategoryId() == null) {
            throw new ServiceException("分类ID不能为空");
        }
        checkRequired(category);
        WfCategory old = getById(category.getCategoryId());
        if (!old.getCode().equals(category.getCode())) {
            if (countModels(old.getCode()) > 0) {
                throw new ServiceException("分类[" + old.getCategoryName() + "]下已有模型，不能修改编码");
            }
            checkCodeUnique(category.getCategoryId(), category.getCode());
        }
        WfCategory update = new WfCategory();
        update.setCategoryId(category.getCategoryId());
        update.setCategoryName(category.getCategoryName());
        update.setCode(category.getCode());
        update.setRemark(category.getRemark());
        update.setUpdateBy(SecurityUtils.getUsername());
        update.setUpdateTime(LocalDateTime.now());
        wfCategoryMapper.updateById(update);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(List<Long> categoryIds) {
        List<WfCategory> categories = wfCategoryMapper.selectBatchIds(categoryIds);
        for (WfCategory category : categories) {
            long count = countModels(category.getCode());
            if (count > 0) {
                throw new ServiceException("分类[" + category.getCategoryName() + "]下还有 " + count + " 个模型，不能删除");
            }
        }
        wfCategoryMapper.deleteBatchIds(categoryIds);
    }

    private long countModels(String code) {
        return repositoryService.createModelQuery().modelCategory(code).count();
    }

    private void checkRequired(WfCategory category) {
        if (!StringUtils.hasText(category.getCategoryName())) {
            throw new ServiceException("分类名称不能为空");
        }
        if (!StringUtils.hasText(category.getCode())) {
            throw new ServiceException("分类编码不能为空");
        }
    }

    private void checkCodeUnique(Long selfId, String code) {
        WfCategory exist = wfCategoryMapper.selectOne(new LambdaQueryWrapper<WfCategory>()
                .eq(WfCategory::getCode, code)
                .last("limit 1"));
        if (exist != null && !exist.getCategoryId().equals(selfId)) {
            throw new ServiceException("分类编码[" + code + "]已存在");
        }
    }
}
```

### 1.5 `controller/workflow/WfCategoryController.java`

```java
package com.zhq.taskforge.web.controller.workflow;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.common.annotation.Log;
import com.zhq.taskforge.common.constants.PermissionConstants;
import com.zhq.taskforge.common.core.domain.R;
import com.zhq.taskforge.common.enums.BusinessType;
import com.zhq.taskforge.workflow.domain.WfCategory;
import com.zhq.taskforge.workflow.service.IWfCategoryService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/workflow/category")
@Tag(name = "流程分类")
public class WfCategoryController {

    @Autowired
    private IWfCategoryService wfCategoryService;

    @GetMapping("/list")
    @Operation(summary = "分页查询分类")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_CATEGORY_LIST + "')")
    public R<Page<WfCategory>> list(@RequestParam(defaultValue = "1") Long pageNum,
                                    @RequestParam(defaultValue = "10") Long pageSize,
                                    WfCategory query) {
        return R.ok(wfCategoryService.list(pageNum, pageSize, query));
    }

    @GetMapping("/listAll")
    @Operation(summary = "全部分类（下拉）")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_CATEGORY_LIST_ALL + "','"
            + PermissionConstants.WF_CATEGORY_LIST + "')")
    public R<List<WfCategory>> listAll() {
        return R.ok(wfCategoryService.listAll());
    }

    @GetMapping("/{categoryId}")
    @Operation(summary = "分类详情")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_CATEGORY_QUERY + "')")
    public R<WfCategory> getInfo(@PathVariable Long categoryId) {
        return R.ok(wfCategoryService.getById(categoryId));
    }

    @PostMapping
    @Operation(summary = "新增分类")
    @Log(title = "流程分类", businessType = BusinessType.INSERT)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_CATEGORY_ADD + "')")
    public R<Void> add(@RequestBody WfCategory category) {
        wfCategoryService.add(category);
        return R.ok();
    }

    @PutMapping
    @Operation(summary = "修改分类")
    @Log(title = "流程分类", businessType = BusinessType.UPDATE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_CATEGORY_EDIT + "')")
    public R<Void> edit(@RequestBody WfCategory category) {
        wfCategoryService.edit(category);
        return R.ok();
    }

    @DeleteMapping("/{categoryIds}")
    @Operation(summary = "删除分类")
    @Log(title = "流程分类", businessType = BusinessType.DELETE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_CATEGORY_REMOVE + "')")
    public R<Void> remove(@PathVariable List<Long> categoryIds) {
        wfCategoryService.delete(categoryIds);
        return R.ok();
    }
}
```

### P1 验证

1. `POST /workflow/category`，body：`{"categoryName":"任务审批","code":"task","remark":"项目任务审批"}`
2. `GET /workflow/category/list`：返回的 `categoryId` 是**字符串**。
3. 再用同样的 code 新增一次，返回「分类编码[task]已存在」。
4. 再建一个 `{"categoryName":"临时","code":"tmp"}`，删除它：库里 `del_flag` 变成 `2`，list 里看不到。

> 思考题：为什么 `edit` 里不直接 `updateById(category)`，而是新建一个 `update` 对象只拷贝几个字段？  
> 答：前端传什么就改什么的话，别人可以顺手把 `createBy`、`createTime`、`delFlag` 也改掉。只拷白名单字段，和 O 里 `GenTable` 的 PUT 是同一个思路。

---

## P2 表单

### 对照 pmhub

- `WfFormServiceImpl`：普通 CRUD。
- `WfDeployFormServiceImpl#saveInternalDeployForm`：**部署时**扫描 BPMN 的开始节点和用户任务，读 `flowable:formKey="key_{formId}"`，把当时的表单内容**快照**进 `pmhub_wf_deploy_form`。P2 先建实体和 Mapper，Service 在 P3 写。

### 思路

- `content` 存表单 JSON 字符串。这版不画设计器，Postman 塞一段 JSON 即可；保存前用 fastjson2 校验是不是合法 JSON。
- 列表不返回 `content`（longtext，可能很大），详情再返回。

### 2.1 `workflow/domain/WfForm.java`

```java
package com.zhq.taskforge.workflow.domain;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;

import lombok.Data;

/**
 * 流程表单（pmhub_wf_form）。BPMN 节点用 flowable:formKey="key_{formId}" 引用。
 */
@Data
@TableName("pmhub_wf_form")
public class WfForm {

    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long formId;

    private String formName;

    /** 表单 JSON 字符串 */
    private String content;

    private String remark;

    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    @TableLogic(value = "0", delval = "2")
    @JsonIgnore
    private String delFlag;
}
```

### 2.2 `workflow/domain/WfDeployForm.java`

```java
package com.zhq.taskforge.workflow.domain;

import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Data;

/**
 * 部署时的表单快照（pmhub_wf_deploy_form）。
 * 联合主键 deploy_id + form_key + node_key，MP 不支持联合主键，只用 insert 和按条件查删。
 */
@Data
@TableName("pmhub_wf_deploy_form")
public class WfDeployForm {

    private String deployId;

    private String formKey;

    private String nodeKey;

    private String formName;

    private String nodeName;

    private String content;
}
```

### 2.3 两个 Mapper

`workflow/mapper/WfFormMapper.java`：

```java
package com.zhq.taskforge.workflow.mapper;

import org.apache.ibatis.annotations.Mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhq.taskforge.workflow.domain.WfForm;

@Mapper
public interface WfFormMapper extends BaseMapper<WfForm> {
}
```

`workflow/mapper/WfDeployFormMapper.java`：

```java
package com.zhq.taskforge.workflow.mapper;

import org.apache.ibatis.annotations.Mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhq.taskforge.workflow.domain.WfDeployForm;

@Mapper
public interface WfDeployFormMapper extends BaseMapper<WfDeployForm> {
}
```

### 2.4 `workflow/service/IWfFormService.java`

```java
package com.zhq.taskforge.workflow.service;

import java.util.List;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.workflow.domain.WfForm;

/**
 * 流程表单。
 */
public interface IWfFormService {

    /** 列表不带 content */
    Page<WfForm> list(Long pageNum, Long pageSize, WfForm query);

    WfForm getById(Long formId);

    void add(WfForm form);

    void edit(WfForm form);

    void delete(List<Long> formIds);
}
```

### 2.5 `workflow/service/impl/WfFormServiceImpl.java`

```java
package com.zhq.taskforge.workflow.service.impl;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.common.exception.ServiceException;
import com.zhq.taskforge.common.utils.SecurityUtils;
import com.zhq.taskforge.workflow.domain.WfForm;
import com.zhq.taskforge.workflow.mapper.WfFormMapper;
import com.zhq.taskforge.workflow.service.IWfFormService;

/**
 * 流程表单。
 * <p>
 * 对照 pmhub：{@code WfFormServiceImpl}。
 */
@Service
public class WfFormServiceImpl implements IWfFormService {

    @Autowired
    private WfFormMapper wfFormMapper;

    @Override
    public Page<WfForm> list(Long pageNum, Long pageSize, WfForm query) {
        LambdaQueryWrapper<WfForm> qw = new LambdaQueryWrapper<WfForm>()
                .select(WfForm.class, field -> !"content".equals(field.getColumn()))
                .like(StringUtils.hasText(query.getFormName()), WfForm::getFormName, query.getFormName())
                .orderByDesc(WfForm::getCreateTime);
        return wfFormMapper.selectPage(new Page<>(pageNum, pageSize), qw);
    }

    @Override
    public WfForm getById(Long formId) {
        WfForm form = wfFormMapper.selectById(formId);
        if (form == null) {
            throw new ServiceException("表单不存在");
        }
        return form;
    }

    @Override
    public void add(WfForm form) {
        checkForm(form);
        form.setFormId(null);
        form.setCreateBy(SecurityUtils.getUsername());
        form.setCreateTime(LocalDateTime.now());
        wfFormMapper.insert(form);
    }

    @Override
    public void edit(WfForm form) {
        if (form.getFormId() == null) {
            throw new ServiceException("表单ID不能为空");
        }
        checkForm(form);
        getById(form.getFormId());
        WfForm update = new WfForm();
        update.setFormId(form.getFormId());
        update.setFormName(form.getFormName());
        update.setContent(form.getContent());
        update.setRemark(form.getRemark());
        update.setUpdateBy(SecurityUtils.getUsername());
        update.setUpdateTime(LocalDateTime.now());
        wfFormMapper.updateById(update);
    }

    @Override
    public void delete(List<Long> formIds) {
        wfFormMapper.deleteBatchIds(formIds);
    }

    private void checkForm(WfForm form) {
        if (!StringUtils.hasText(form.getFormName())) {
            throw new ServiceException("表单名称不能为空");
        }
        if (!StringUtils.hasText(form.getContent()) || !JSON.isValid(form.getContent())) {
            throw new ServiceException("表单内容必须是合法 JSON");
        }
    }
}
```

### 2.6 `controller/workflow/WfFormController.java`

```java
package com.zhq.taskforge.web.controller.workflow;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.common.annotation.Log;
import com.zhq.taskforge.common.constants.PermissionConstants;
import com.zhq.taskforge.common.core.domain.R;
import com.zhq.taskforge.common.enums.BusinessType;
import com.zhq.taskforge.workflow.domain.WfForm;
import com.zhq.taskforge.workflow.service.IWfFormService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/workflow/form")
@Tag(name = "流程表单")
public class WfFormController {

    @Autowired
    private IWfFormService wfFormService;

    @GetMapping("/list")
    @Operation(summary = "分页查询表单")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_FORM_LIST + "')")
    public R<Page<WfForm>> list(@RequestParam(defaultValue = "1") Long pageNum,
                                @RequestParam(defaultValue = "10") Long pageSize,
                                WfForm query) {
        return R.ok(wfFormService.list(pageNum, pageSize, query));
    }

    @GetMapping("/{formId}")
    @Operation(summary = "表单详情（含 content）")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_FORM_QUERY + "')")
    public R<WfForm> getInfo(@PathVariable Long formId) {
        return R.ok(wfFormService.getById(formId));
    }

    @PostMapping
    @Operation(summary = "新增表单")
    @Log(title = "流程表单", businessType = BusinessType.INSERT)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_FORM_ADD + "')")
    public R<Void> add(@RequestBody WfForm form) {
        wfFormService.add(form);
        return R.ok();
    }

    @PutMapping
    @Operation(summary = "修改表单")
    @Log(title = "流程表单", businessType = BusinessType.UPDATE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_FORM_EDIT + "')")
    public R<Void> edit(@RequestBody WfForm form) {
        wfFormService.edit(form);
        return R.ok();
    }

    @DeleteMapping("/{formIds}")
    @Operation(summary = "删除表单")
    @Log(title = "流程表单", businessType = BusinessType.DELETE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_FORM_REMOVE + "')")
    public R<Void> remove(@PathVariable List<Long> formIds) {
        wfFormService.delete(formIds);
        return R.ok();
    }
}
```

### P2 验证

1. `POST /workflow/form`：
   ```json
    {"formName":"任务审批单","content":"{\"fields\":[{\"label\":\"审批意见\",\"field\":\"comment\",\"type\":\"textarea\"}]}","remark":"P2 测试"}
   ```
2. `GET /workflow/form/list`：没有 `content` 字段；**记下 formId**，P3 要用。
3. `GET /workflow/form/{formId}`：有 `content`。
4. `content` 传 `"abc"`，返回「表单内容必须是合法 JSON」。

> 思考题：为什么部署时要把表单内容「快照」进 `pmhub_wf_deploy_form`，而不是运行时直接按 formId 查 `pmhub_wf_form`？  
> 答：表单会被改。已经在跑的老版本流程，应该一直用它部署那一刻的表单，不能因为有人改了表单，老实例就变样。这和 Flowable 部署后 XML 不可变是同一个道理。

---

## P3 模型与部署

### 对照 pmhub

`WfModelServiceImpl`：

- `insertModel`：`repositoryService.newModel()` → `saveModel` → `addModelEditorSource(modelId, xml字节)`，再写 `pmhub_wf_model_deploy`（deployed=0）。
- `saveModel`：把前端设计器传来的 XML 存进 model 的 editor source，可选「另存为新版本」。
- `deployModel`：`getModelEditorSource` 拿 XML → `createDeployment().name().key().category().addBpmnModel().deploy()` → deployed=1 → `saveInternalDeployForm` 写表单快照。

### 思路（三层概念一定要分清）

```text
Model（ACT_RE_MODEL + ACT_GE_BYTEARRAY）   草稿，可反复改
   │ deploy
   ▼
Deployment（ACT_RE_DEPLOYMENT）           一次发布，不可改
   │ 解析出
   ▼
ProcessDefinition（ACT_RE_PROCDEF）        key + version，start 用的就是它
```

- 我们把 pmhub 的 `insertModel` + `saveModel` 合并成一个 `save`：`modelId` 为空就新建，有值就更新 XML。
- 模型的 key 直接取 XML 里 `<process id="...">`，新建时 key 不能和已有模型重复；更新时 key 不能变。
- 部署用 `addBytes(key + ".bpmn20.xml", bytes)`，**资源名必须以** `.bpmn20.xml` **或** `.bpmn` **结尾**，否则 Flowable 不当它是流程文件，部署成功但不产生流程定义。
- 解析 XML 要关掉 DTD / 外部实体，防 XXE（导入接口收的是用户上传的文件）。
- `deploy` 方法整体在 `@Transactional` 里：Flowable 和 MP 用的是同一个数据源和事务管理器，所以写表单快照失败时，Flowable 的部署也一起回滚。

### 3.1 `workflow/domain/WfModelDeploy.java`

```java
package com.zhq.taskforge.workflow.domain;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Data;

/**
 * 模型是否已部署（pmhub_wf_model_deploy）。
 */
@Data
@TableName("pmhub_wf_model_deploy")
public class WfModelDeploy {

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    private String modelId;

    /** 0 未部署，1 已部署 */
    private Integer deployed;

    private String createdBy;

    private LocalDateTime createdTime;

    private String updatedBy;

    private LocalDateTime updatedTime;
}
```

### 3.2 `workflow/mapper/WfModelDeployMapper.java`

```java
package com.zhq.taskforge.workflow.mapper;

import org.apache.ibatis.annotations.Mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhq.taskforge.workflow.domain.WfModelDeploy;

@Mapper
public interface WfModelDeployMapper extends BaseMapper<WfModelDeploy> {
}
```

### 3.3 `workflow/utils/BpmnUtils.java`

```java
package com.zhq.taskforge.workflow.utils;

import java.io.StringReader;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

import org.flowable.bpmn.converter.BpmnXMLConverter;
import org.flowable.bpmn.exceptions.XMLException;
import org.flowable.bpmn.model.BpmnModel;
import org.springframework.util.StringUtils;

import com.zhq.taskforge.common.exception.ServiceException;

/**
 * BPMN XML 解析。
 */
public final class BpmnUtils {

    private BpmnUtils() {
    }

    public static BpmnModel parse(String bpmnXml) {
        if (!StringUtils.hasText(bpmnXml)) {
            throw new ServiceException("BPMN XML 不能为空");
        }
        try {
            XMLInputFactory factory = XMLInputFactory.newInstance();
            factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
            factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
            XMLStreamReader reader = factory.createXMLStreamReader(new StringReader(bpmnXml));
            BpmnModel bpmnModel = new BpmnXMLConverter().convertToBpmnModel(reader);
            if (bpmnModel.getMainProcess() == null) {
                throw new ServiceException("BPMN 里没有 process 节点");
            }
            return bpmnModel;
        } catch (XMLStreamException | XMLException e) {
            throw new ServiceException("BPMN XML 解析失败：" + e.getMessage());
        }
    }
}
```

### 3.4 `workflow/domain/bo/WfModelBo.java`

```java
package com.zhq.taskforge.workflow.domain.bo;

import lombok.Data;

/**
 * 模型保存 / 查询入参。
 */
@Data
public class WfModelBo {

    /** 为空 = 新建模型；有值 = 更新这份模型的 XML */
    private String modelId;

    /** 为空时取 XML 里 process 的 name */
    private String modelName;

    /** 分类编码（pmhub_wf_category.code） */
    private String category;

    private String description;

    private String bpmnXml;
}
```

### 3.5 `workflow/domain/vo/WfModelVo.java`

```java
package com.zhq.taskforge.workflow.domain.vo;

import java.util.Date;

import com.fasterxml.jackson.annotation.JsonFormat;

import lombok.Data;

@Data
public class WfModelVo {

    private String modelId;

    /** = BPMN process id = 部署后的 processDefinitionKey */
    private String modelKey;

    private String modelName;

    private String category;

    private String description;

    private Integer version;

    private Boolean deployed;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date lastUpdateTime;

    /** 只有详情接口返回 */
    private String bpmnXml;
}
```

### 3.6 `workflow/service/IWfDeployFormService.java`

```java
package com.zhq.taskforge.workflow.service;

import java.util.List;

import org.flowable.bpmn.model.BpmnModel;

import com.zhq.taskforge.workflow.domain.WfDeployForm;

/**
 * 部署与表单的关联（表单快照）。
 */
public interface IWfDeployFormService {

    /**
     * 扫描开始节点和用户任务上的 formKey（key_{formId}），把表单内容快照写入 pmhub_wf_deploy_form。
     * 没有 formKey 的节点跳过。
     */
    void saveDeployForms(String deployId, BpmnModel bpmnModel);

    List<WfDeployForm> listByDeployId(String deployId);

    void deleteByDeployId(String deployId);
}
```

### 3.7 `workflow/service/impl/WfDeployFormServiceImpl.java`

```java
package com.zhq.taskforge.workflow.service.impl;

import java.util.List;

import org.flowable.bpmn.model.BpmnModel;
import org.flowable.bpmn.model.FlowNode;
import org.flowable.bpmn.model.StartEvent;
import org.flowable.bpmn.model.UserTask;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhq.taskforge.common.exception.ServiceException;
import com.zhq.taskforge.workflow.domain.WfDeployForm;
import com.zhq.taskforge.workflow.domain.WfForm;
import com.zhq.taskforge.workflow.mapper.WfDeployFormMapper;
import com.zhq.taskforge.workflow.mapper.WfFormMapper;
import com.zhq.taskforge.workflow.service.IWfDeployFormService;

/**
 * 部署表单快照。
 * <p>
 * 对照 pmhub：{@code WfDeployFormServiceImpl#saveInternalDeployForm}。
 */
@Service
public class WfDeployFormServiceImpl implements IWfDeployFormService {

    private static final String FORM_KEY_PREFIX = "key_";

    @Autowired
    private WfDeployFormMapper wfDeployFormMapper;

    @Autowired
    private WfFormMapper wfFormMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveDeployForms(String deployId, BpmnModel bpmnModel) {
        deleteByDeployId(deployId);
        for (StartEvent node : bpmnModel.getMainProcess().findFlowElementsOfType(StartEvent.class)) {
            insertIfBound(deployId, node, node.getFormKey());
        }
        for (UserTask node : bpmnModel.getMainProcess().findFlowElementsOfType(UserTask.class)) {
            insertIfBound(deployId, node, node.getFormKey());
        }
    }

    @Override
    public List<WfDeployForm> listByDeployId(String deployId) {
        return wfDeployFormMapper.selectList(new LambdaQueryWrapper<WfDeployForm>()
                .eq(WfDeployForm::getDeployId, deployId));
    }

    @Override
    public void deleteByDeployId(String deployId) {
        wfDeployFormMapper.delete(new LambdaQueryWrapper<WfDeployForm>()
                .eq(WfDeployForm::getDeployId, deployId));
    }

    private void insertIfBound(String deployId, FlowNode node, String formKey) {
        if (!StringUtils.hasText(formKey)) {
            return;
        }
        WfForm form = wfFormMapper.selectById(parseFormId(formKey));
        if (form == null) {
            throw new ServiceException("节点[" + node.getName() + "]绑定的表单不存在：" + formKey);
        }
        WfDeployForm deployForm = new WfDeployForm();
        deployForm.setDeployId(deployId);
        deployForm.setFormKey(formKey);
        deployForm.setNodeKey(node.getId());
        deployForm.setNodeName(node.getName());
        deployForm.setFormName(form.getFormName());
        deployForm.setContent(form.getContent());
        wfDeployFormMapper.insert(deployForm);
    }

    private Long parseFormId(String formKey) {
        if (!formKey.startsWith(FORM_KEY_PREFIX)) {
            throw new ServiceException("formKey 格式应为 key_表单ID：" + formKey);
        }
        try {
            return Long.valueOf(formKey.substring(FORM_KEY_PREFIX.length()));
        } catch (NumberFormatException e) {
            throw new ServiceException("formKey 格式应为 key_表单ID：" + formKey);
        }
    }
}
```

### 3.8 `workflow/service/IWfModelService.java`

```java
package com.zhq.taskforge.workflow.service;

import java.util.List;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.workflow.domain.bo.WfModelBo;
import com.zhq.taskforge.workflow.domain.vo.WfModelVo;

/**
 * 流程模型（Flowable ACT_RE_MODEL）。
 */
public interface IWfModelService {

    Page<WfModelVo> list(Long pageNum, Long pageSize, WfModelBo query);

    /** 含 bpmnXml */
    WfModelVo getModel(String modelId);

    /**
     * 保存模型：modelId 为空新建，有值更新 XML。
     *
     * @return modelId
     */
    String save(WfModelBo bo);

    /**
     * 部署模型，并写表单快照。
     *
     * @return deploymentId
     */
    String deploy(String modelId);

    /** 已有部署版本的模型拒绝删除 */
    void delete(List<String> modelIds);
}
```

### 3.9 `workflow/service/impl/WfModelServiceImpl.java`

```java
package com.zhq.taskforge.workflow.service.impl;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

import org.flowable.bpmn.model.BpmnModel;
import org.flowable.engine.repository.Deployment;
import org.flowable.engine.repository.Model;
import org.flowable.engine.repository.ModelQuery;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.common.exception.ServiceException;
import com.zhq.taskforge.common.utils.SecurityUtils;
import com.zhq.taskforge.workflow.domain.WfCategory;
import com.zhq.taskforge.workflow.domain.WfModelDeploy;
import com.zhq.taskforge.workflow.domain.bo.WfModelBo;
import com.zhq.taskforge.workflow.domain.vo.WfModelVo;
import com.zhq.taskforge.workflow.factory.FlowServiceFactory;
import com.zhq.taskforge.workflow.mapper.WfCategoryMapper;
import com.zhq.taskforge.workflow.mapper.WfModelDeployMapper;
import com.zhq.taskforge.workflow.service.IWfDeployFormService;
import com.zhq.taskforge.workflow.service.IWfModelService;
import com.zhq.taskforge.workflow.utils.BpmnUtils;

/**
 * 流程模型。
 * <p>
 * 对照 pmhub：{@code WfModelServiceImpl#insertModel / #saveModel / #deployModel}。
 */
@Service
public class WfModelServiceImpl extends FlowServiceFactory implements IWfModelService {

    public static final int NOT_DEPLOYED = 0;
    public static final int DEPLOYED = 1;

    @Autowired
    private WfModelDeployMapper wfModelDeployMapper;

    @Autowired
    private WfCategoryMapper wfCategoryMapper;

    @Autowired
    private IWfDeployFormService wfDeployFormService;

    @Override
    public Page<WfModelVo> list(Long pageNum, Long pageSize, WfModelBo query) {
        ModelQuery modelQuery = repositoryService.createModelQuery()
                .latestVersion()
                .orderByCreateTime().desc();
        if (StringUtils.hasText(query.getModelName())) {
            modelQuery.modelNameLike("%" + query.getModelName() + "%");
        }
        if (StringUtils.hasText(query.getCategory())) {
            modelQuery.modelCategory(query.getCategory());
        }
        Page<WfModelVo> page = new Page<>(pageNum, pageSize);
        long total = modelQuery.count();
        page.setTotal(total);
        if (total == 0) {
            return page;
        }
        int offset = (int) ((pageNum - 1) * pageSize);
        List<Model> models = modelQuery.listPage(offset, pageSize.intValue());
        page.setRecords(models.stream().map(this::toVo).collect(Collectors.toList()));
        return page;
    }

    @Override
    public WfModelVo getModel(String modelId) {
        Model model = getModelOrThrow(modelId);
        WfModelVo vo = toVo(model);
        byte[] source = repositoryService.getModelEditorSource(modelId);
        vo.setBpmnXml(source == null ? null : new String(source, StandardCharsets.UTF_8));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String save(WfModelBo bo) {
        BpmnModel bpmnModel = BpmnUtils.parse(bo.getBpmnXml());
        String processKey = bpmnModel.getMainProcess().getId();
        String processName = bpmnModel.getMainProcess().getName();
        checkCategory(bo.getCategory());

        Model model;
        if (StringUtils.hasText(bo.getModelId())) {
            model = getModelOrThrow(bo.getModelId());
            if (!model.getKey().equals(processKey)) {
                throw new ServiceException("流程标识不能修改：原来是 " + model.getKey() + "，XML 里是 " + processKey);
            }
        } else {
            if (repositoryService.createModelQuery().modelKey(processKey).count() > 0) {
                throw new ServiceException("流程标识 " + processKey + " 已有模型，请带上 modelId 更新");
            }
            model = repositoryService.newModel();
            model.setKey(processKey);
            model.setVersion(1);
        }
        String name = StringUtils.hasText(bo.getModelName()) ? bo.getModelName() : processName;
        if (!StringUtils.hasText(name)) {
            throw new ServiceException("模型名称不能为空（也可以在 XML 的 process 上写 name）");
        }
        model.setName(name);
        model.setCategory(bo.getCategory());
        model.setMetaInfo(bo.getDescription());
        repositoryService.saveModel(model);
        repositoryService.addModelEditorSource(model.getId(), bo.getBpmnXml().getBytes(StandardCharsets.UTF_8));
        markDeployed(model.getId(), NOT_DEPLOYED);
        return model.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String deploy(String modelId) {
        Model model = getModelOrThrow(modelId);
        byte[] source = repositoryService.getModelEditorSource(modelId);
        if (source == null || source.length == 0) {
            throw new ServiceException("模型还没有保存 XML");
        }
        BpmnModel bpmnModel = BpmnUtils.parse(new String(source, StandardCharsets.UTF_8));
        Deployment deployment = repositoryService.createDeployment()
                .name(model.getName())
                .key(model.getKey())
                .category(model.getCategory())
                .addBytes(model.getKey() + ".bpmn20.xml", source)
                .deploy();
        model.setDeploymentId(deployment.getId());
        repositoryService.saveModel(model);
        markDeployed(modelId, DEPLOYED);
        wfDeployFormService.saveDeployForms(deployment.getId(), bpmnModel);
        return deployment.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(List<String> modelIds) {
        for (String modelId : modelIds) {
            Model model = getModelOrThrow(modelId);
            long definitions = repositoryService.createProcessDefinitionQuery()
                    .processDefinitionKey(model.getKey())
                    .count();
            if (definitions > 0) {
                throw new ServiceException("模型 " + model.getKey() + " 已有部署版本，请先在部署管理里删除");
            }
            repositoryService.deleteModel(modelId);
            wfModelDeployMapper.delete(new LambdaQueryWrapper<WfModelDeploy>()
                    .eq(WfModelDeploy::getModelId, modelId));
        }
    }

    private Model getModelOrThrow(String modelId) {
        Model model = repositoryService.getModel(modelId);
        if (model == null) {
            throw new ServiceException("流程模型不存在");
        }
        return model;
    }

    private void checkCategory(String code) {
        if (!StringUtils.hasText(code)) {
            throw new ServiceException("请选择流程分类");
        }
        Long count = wfCategoryMapper.selectCount(new LambdaQueryWrapper<WfCategory>()
                .eq(WfCategory::getCode, code));
        if (count == 0) {
            throw new ServiceException("流程分类不存在：" + code);
        }
    }

    private void markDeployed(String modelId, int deployed) {
        String username = SecurityUtils.getUsername();
        LocalDateTime now = LocalDateTime.now();
        WfModelDeploy record = wfModelDeployMapper.selectOne(new LambdaQueryWrapper<WfModelDeploy>()
                .eq(WfModelDeploy::getModelId, modelId)
                .last("limit 1"));
        if (record == null) {
            record = new WfModelDeploy();
            record.setModelId(modelId);
            record.setDeployed(deployed);
            record.setCreatedBy(username);
            record.setCreatedTime(now);
            record.setUpdatedBy(username);
            record.setUpdatedTime(now);
            wfModelDeployMapper.insert(record);
        } else {
            record.setDeployed(deployed);
            record.setUpdatedBy(username);
            record.setUpdatedTime(now);
            wfModelDeployMapper.updateById(record);
        }
    }

    private WfModelVo toVo(Model model) {
        WfModelVo vo = new WfModelVo();
        vo.setModelId(model.getId());
        vo.setModelKey(model.getKey());
        vo.setModelName(model.getName());
        vo.setCategory(model.getCategory());
        vo.setDescription(model.getMetaInfo());
        vo.setVersion(model.getVersion());
        vo.setCreateTime(model.getCreateTime());
        vo.setLastUpdateTime(model.getLastUpdateTime());
        WfModelDeploy record = wfModelDeployMapper.selectOne(new LambdaQueryWrapper<WfModelDeploy>()
                .eq(WfModelDeploy::getModelId, model.getId())
                .last("limit 1"));
        vo.setDeployed(record != null && Integer.valueOf(DEPLOYED).equals(record.getDeployed()));
        return vo;
    }
}
```

### 3.10 `controller/workflow/WfModelController.java`

```java
package com.zhq.taskforge.web.controller.workflow;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.common.annotation.Log;
import com.zhq.taskforge.common.constants.PermissionConstants;
import com.zhq.taskforge.common.core.domain.R;
import com.zhq.taskforge.common.enums.BusinessType;
import com.zhq.taskforge.workflow.domain.bo.WfModelBo;
import com.zhq.taskforge.workflow.domain.vo.WfModelVo;
import com.zhq.taskforge.workflow.service.IWfModelService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;

@RestController
@RequestMapping("/workflow/model")
@Tag(name = "流程模型")
public class WfModelController {

    @Autowired
    private IWfModelService wfModelService;

    @GetMapping("/list")
    @Operation(summary = "分页查询模型")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_MODEL_LIST + "')")
    public R<Page<WfModelVo>> list(@RequestParam(defaultValue = "1") Long pageNum,
                                   @RequestParam(defaultValue = "10") Long pageSize,
                                   WfModelBo query) {
        return R.ok(wfModelService.list(pageNum, pageSize, query));
    }

    @GetMapping("/{modelId}")
    @Operation(summary = "模型详情（含 XML）")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_MODEL_QUERY + "')")
    public R<WfModelVo> getInfo(@PathVariable String modelId) {
        return R.ok(wfModelService.getModel(modelId));
    }

    @PostMapping("/save")
    @Operation(summary = "保存模型（无 modelId 新建，有则更新 XML）")
    @Log(title = "流程模型", businessType = BusinessType.UPDATE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_MODEL_SAVE + "')")
    public R<String> save(@RequestBody WfModelBo bo) {
        return R.ok(wfModelService.save(bo));
    }

    @PostMapping("/deploy")
    @Operation(summary = "部署模型")
    @Log(title = "流程模型", businessType = BusinessType.INSERT)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_MODEL_DEPLOY + "')")
    public R<String> deploy(@RequestParam String modelId) {
        return R.ok(wfModelService.deploy(modelId));
    }

    @GetMapping("/export/{modelId}")
    @Operation(summary = "导出 BPMN XML")
    @Log(title = "流程模型", businessType = BusinessType.EXPORT)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_MODEL_EXPORT + "')")
    public void export(@PathVariable String modelId, HttpServletResponse response) throws IOException {
        WfModelVo vo = wfModelService.getModel(modelId);
        byte[] bytes = vo.getBpmnXml() == null ? new byte[0] : vo.getBpmnXml().getBytes(StandardCharsets.UTF_8);
        String fileName = URLEncoder.encode(vo.getModelKey() + ".bpmn20.xml", StandardCharsets.UTF_8)
                .replace("+", "%20");
        response.setContentType("application/xml;charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename*=utf-8''" + fileName);
        response.setContentLength(bytes.length);
        response.getOutputStream().write(bytes);
    }

    @PostMapping("/import")
    @Operation(summary = "导入 BPMN XML（新建模型）")
    @Log(title = "流程模型", businessType = BusinessType.IMPORT)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_MODEL_IMPORT + "')")
    public R<String> importXml(@RequestParam("file") MultipartFile file,
                               @RequestParam String category,
                               @RequestParam(required = false) String modelName) throws IOException {
        WfModelBo bo = new WfModelBo();
        bo.setCategory(category);
        bo.setModelName(modelName);
        bo.setBpmnXml(new String(file.getBytes(), StandardCharsets.UTF_8));
        return R.ok(wfModelService.save(bo));
    }

    @DeleteMapping("/{modelIds}")
    @Operation(summary = "删除模型")
    @Log(title = "流程模型", businessType = BusinessType.DELETE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_MODEL_REMOVE + "')")
    public R<Void> remove(@PathVariable List<String> modelIds) {
        wfModelService.delete(modelIds);
        return R.ok();
    }
}
```

### P3 验证

1. 先记下当前版本：`GET /workflow/process/definition/task_approve`，假设 `version = 1`（没部署过就是 `exists=false`）。
2. 把 `taskforge-workflow/src/main/resources/bpmn/task-approve.bpmn20.xml` 的内容复制出来，在 `<startEvent>` 上加 formKey（把 `123` 换成 P2 记下的 formId）：
   ```xml
    <startEvent id="startEvent" name="开始" flowable:formKey="key_123"/>
   ```
3. `POST /workflow/model/save`：
   ```json
    {"category":"task","description":"P3 测试","bpmnXml":"<?xml ...整段 XML，双引号要转义成 \\\" ...>"}
   ```

    Postman 里转义麻烦的话，直接用 `POST /workflow/model/import`（form-data：`file` 选 xml 文件，`category=task`）。返回 modelId。
4. 同一份 XML 再 save 一次（不带 modelId），返回「已有模型，请带上 modelId 更新」。
5. `POST /workflow/model/deploy?modelId=xxx`，返回 deploymentId。
6. 检查：
   - `GET /workflow/process/definition/task_approve`：`version` 加了 1，`deploymentId` 就是刚才返回的。
   - 库里 `pmhub_wf_model_deploy.deployed = 1`；`pmhub_wf_deploy_form` 有一行，`node_key = startEvent`。
7. 走一遍业务审批（`/workflow/task/startTaskApprove` → 审批人 `/workflow/task/complete`），确认新版本能办结。
8. `GET /workflow/model/export/{modelId}`，能下载到 xml。
9. 删除这个模型：返回「已有部署版本，请先在部署管理里删除」。

> 思考题 1：模型 save 了两次 XML，但只 deploy 了一次，这时启动 `task_approve` 用的是哪份 XML？  
> 答：deploy 那一刻的那份。start 只认 ProcessDefinition，模型只是草稿，save 不影响已经部署的版本。
>
> 思考题 2：部署新版本后，正在跑的老实例会切到新版本吗？  
> 答：不会。实例创建时就绑死了 `processDefinitionId`（形如 `task_approve:1:xxx`），老实例一直按 v1 走完，新发起的才用 v2。

---

## P4 部署管理

### 对照 pmhub

`WfDeployServiceImpl`：

- `queryPageList`：`createProcessDefinitionQuery().latestVersion()`，再按 deploymentId 查 Deployment 拿 category 和部署时间。
- `updateState`：`activateProcessDefinitionById(id, true, null)` / `suspendProcessDefinitionById(id, true, null)`。第二个参数 `true` 表示**连同这个定义下运行中的实例一起挂起/激活**。
- `deleteByIds`：`deleteDeployment(deployId, true)` + 删 deploy_form。**pmhub 不检查运行中实例**，`cascade=true` 会把正在跑的实例和历史一起删掉。我们按计划加检查。

### 思路

- 列表展示所有版本（按 key 升序、version 倒序），方便看到 v1、v2 并存。
- 挂起 / 激活前先判断当前状态：Flowable 对已挂起的定义再挂起会直接抛异常，提示不友好。
- 挂起后：
  - 新的 start 会失败（你的 `startProcess` 已经判断了 `def.isSuspended()`）；
  - 因为第二个参数传了 `true`，运行中的实例也被挂起，它们的待办 complete 会报错。激活后都恢复。
- 删除部署：有运行中实例就拒绝；删完要清 deploy_form；如果这个 key 一个定义都不剩了，把模型的 deployed 改回 0。

### 4.1 `workflow/domain/vo/WfDeployVo.java`

```java
package com.zhq.taskforge.workflow.domain.vo;

import java.util.Date;

import com.fasterxml.jackson.annotation.JsonFormat;

import lombok.Data;

@Data
public class WfDeployVo {

    private String definitionId;

    private String processKey;

    private String processName;

    private Integer version;

    /** 部署上的分类编码 */
    private String category;

    private String deploymentId;

    private Boolean suspended;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date deploymentTime;

    /** 部署时快照的表单名，多个用逗号拼 */
    private String formNames;

    /** 该版本运行中的实例数 */
    private Long runningCount;
}
```

### 4.2 `workflow/service/IWfDeployService.java`

```java
package com.zhq.taskforge.workflow.service;

import java.util.List;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.workflow.domain.vo.WfDeployVo;

/**
 * 部署管理（Flowable ProcessDefinition / Deployment）。
 */
public interface IWfDeployService {

    Page<WfDeployVo> list(Long pageNum, Long pageSize, String processName);

    /**
     * @param state active / suspended
     */
    void changeState(String definitionId, String state);

    String bpmnXml(String definitionId);

    /** 有运行中实例的部署拒绝删除 */
    void delete(List<String> deployIds);
}
```

### 4.3 `workflow/service/impl/WfDeployServiceImpl.java`

```java
package com.zhq.taskforge.workflow.service.impl;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.flowable.engine.repository.Deployment;
import org.flowable.engine.repository.Model;
import org.flowable.engine.repository.ProcessDefinition;
import org.flowable.engine.repository.ProcessDefinitionQuery;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.common.exception.ServiceException;
import com.zhq.taskforge.common.utils.SecurityUtils;
import com.zhq.taskforge.workflow.domain.WfDeployForm;
import com.zhq.taskforge.workflow.domain.WfModelDeploy;
import com.zhq.taskforge.workflow.domain.vo.WfDeployVo;
import com.zhq.taskforge.workflow.factory.FlowServiceFactory;
import com.zhq.taskforge.workflow.mapper.WfModelDeployMapper;
import com.zhq.taskforge.workflow.service.IWfDeployFormService;
import com.zhq.taskforge.workflow.service.IWfDeployService;

/**
 * 部署管理。
 * <p>
 * 对照 pmhub：{@code WfDeployServiceImpl#queryPageList / #updateState / #deleteByIds}。
 */
@Service
public class WfDeployServiceImpl extends FlowServiceFactory implements IWfDeployService {

    public static final String STATE_ACTIVE = "active";
    public static final String STATE_SUSPENDED = "suspended";

    @Autowired
    private IWfDeployFormService wfDeployFormService;

    @Autowired
    private WfModelDeployMapper wfModelDeployMapper;

    @Override
    public Page<WfDeployVo> list(Long pageNum, Long pageSize, String processName) {
        ProcessDefinitionQuery query = repositoryService.createProcessDefinitionQuery()
                .orderByProcessDefinitionKey().asc()
                .orderByProcessDefinitionVersion().desc();
        if (StringUtils.hasText(processName)) {
            query.processDefinitionNameLike("%" + processName + "%");
        }
        Page<WfDeployVo> page = new Page<>(pageNum, pageSize);
        long total = query.count();
        page.setTotal(total);
        if (total == 0) {
            return page;
        }
        int offset = (int) ((pageNum - 1) * pageSize);
        List<ProcessDefinition> definitions = query.listPage(offset, pageSize.intValue());
        List<WfDeployVo> records = new ArrayList<>(definitions.size());
        for (ProcessDefinition def : definitions) {
            WfDeployVo vo = new WfDeployVo();
            vo.setDefinitionId(def.getId());
            vo.setProcessKey(def.getKey());
            vo.setProcessName(def.getName());
            vo.setVersion(def.getVersion());
            vo.setDeploymentId(def.getDeploymentId());
            vo.setSuspended(def.isSuspended());
            Deployment deployment = repositoryService.createDeploymentQuery()
                    .deploymentId(def.getDeploymentId())
                    .singleResult();
            if (deployment != null) {
                vo.setCategory(deployment.getCategory());
                vo.setDeploymentTime(deployment.getDeploymentTime());
            }
            vo.setFormNames(wfDeployFormService.listByDeployId(def.getDeploymentId()).stream()
                    .map(WfDeployForm::getFormName)
                    .distinct()
                    .collect(Collectors.joining(",")));
            vo.setRunningCount(runtimeService.createProcessInstanceQuery()
                    .processDefinitionId(def.getId())
                    .count());
            records.add(vo);
        }
        page.setRecords(records);
        return page;
    }

    @Override
    public void changeState(String definitionId, String state) {
        ProcessDefinition def = repositoryService.createProcessDefinitionQuery()
                .processDefinitionId(definitionId)
                .singleResult();
        if (def == null) {
            throw new ServiceException("流程定义不存在");
        }
        if (STATE_ACTIVE.equals(state)) {
            if (!def.isSuspended()) {
                throw new ServiceException("流程已是激活状态");
            }
            repositoryService.activateProcessDefinitionById(definitionId, true, null);
        } else if (STATE_SUSPENDED.equals(state)) {
            if (def.isSuspended()) {
                throw new ServiceException("流程已是挂起状态");
            }
            repositoryService.suspendProcessDefinitionById(definitionId, true, null);
        } else {
            throw new ServiceException("state 只能是 active 或 suspended");
        }
    }

    @Override
    public String bpmnXml(String definitionId) {
        try (InputStream in = repositoryService.getProcessModel(definitionId)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new ServiceException("读取流程 XML 失败");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(List<String> deployIds) {
        for (String deployId : deployIds) {
            Deployment deployment = repositoryService.createDeploymentQuery()
                    .deploymentId(deployId)
                    .singleResult();
            if (deployment == null) {
                throw new ServiceException("部署不存在：" + deployId);
            }
            long running = runtimeService.createProcessInstanceQuery().deploymentId(deployId).count();
            if (running > 0) {
                throw new ServiceException("部署 " + deployId + " 还有 " + running + " 个运行中的实例，不能删除");
            }
            repositoryService.deleteDeployment(deployId, true);
            wfDeployFormService.deleteByDeployId(deployId);
            resetModelDeployed(deployment.getKey());
        }
    }

    private void resetModelDeployed(String processKey) {
        if (!StringUtils.hasText(processKey)) {
            return;
        }
        long left = repositoryService.createProcessDefinitionQuery().processDefinitionKey(processKey).count();
        if (left > 0) {
            return;
        }
        Model model = repositoryService.createModelQuery().modelKey(processKey).latestVersion().singleResult();
        if (model == null) {
            return;
        }
        wfModelDeployMapper.update(null, new LambdaUpdateWrapper<WfModelDeploy>()
                .eq(WfModelDeploy::getModelId, model.getId())
                .set(WfModelDeploy::getDeployed, WfModelServiceImpl.NOT_DEPLOYED)
                .set(WfModelDeploy::getUpdatedBy, SecurityUtils.getUsername())
                .set(WfModelDeploy::getUpdatedTime, LocalDateTime.now()));
    }
}
```

### 4.4 `controller/workflow/WfDeployController.java`

```java
package com.zhq.taskforge.web.controller.workflow;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.common.annotation.Log;
import com.zhq.taskforge.common.constants.PermissionConstants;
import com.zhq.taskforge.common.core.domain.R;
import com.zhq.taskforge.common.enums.BusinessType;
import com.zhq.taskforge.workflow.domain.vo.WfDeployVo;
import com.zhq.taskforge.workflow.service.IWfDeployService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/workflow/deploy")
@Tag(name = "部署管理")
public class WfDeployController {

    @Autowired
    private IWfDeployService wfDeployService;

    @GetMapping("/list")
    @Operation(summary = "部署列表（所有版本）")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_DEPLOY_LIST + "')")
    public R<Page<WfDeployVo>> list(@RequestParam(defaultValue = "1") Long pageNum,
                                    @RequestParam(defaultValue = "10") Long pageSize,
                                    @RequestParam(required = false) String processName) {
        return R.ok(wfDeployService.list(pageNum, pageSize, processName));
    }

    @GetMapping("/bpmnXml/{definitionId}")
    @Operation(summary = "查看某个版本的 XML")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_DEPLOY_QUERY + "')")
    public R<String> bpmnXml(@PathVariable String definitionId) {
        return R.ok(wfDeployService.bpmnXml(definitionId));
    }

    @PutMapping("/changeState")
    @Operation(summary = "激活 / 挂起流程定义，state = active | suspended")
    @Log(title = "部署管理", businessType = BusinessType.UPDATE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_DEPLOY_STATE + "')")
    public R<Void> changeState(@RequestParam String definitionId, @RequestParam String state) {
        wfDeployService.changeState(definitionId, state);
        return R.ok();
    }

    @DeleteMapping("/{deployIds}")
    @Operation(summary = "删除部署")
    @Log(title = "部署管理", businessType = BusinessType.DELETE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_DEPLOY_REMOVE + "')")
    public R<Void> remove(@PathVariable List<String> deployIds) {
        wfDeployService.delete(deployIds);
        return R.ok();
    }
}
```

> definitionId 形如 `task_approve:2:abc-123`，里面有冒号，放在 query 参数里比放路径安全。`/bpmnXml/{definitionId}` 路径里的冒号 Spring 能正常匹配，但如果你遇到 400，就改成 `?definitionId=`。

### P4 验证

1. `GET /workflow/deploy/list`：能看到 `task_approve` 的 v1、v2，v2 的 `formNames = 任务审批单`。
2. 挂起最新版：`PUT /workflow/deploy/changeState?definitionId=task_approve:2:xxx&state=suspended`。
3. 发起一条任务审批：返回「流程已经挂起」。再挂起一次：返回「流程已是挂起状态」。
4. 激活：`state=active`，再发起成功。
5. 用刚发起的这条（还没审批）测删除：删它所在的部署，返回「还有 1 个运行中的实例，不能删除」。
6. 把这条审批办完（或驳回），再删 v2 的部署：成功；`pmhub_wf_deploy_form` 里这个 deployId 的行没了。因为还剩 v1，模型的 `deployed` 仍是 1。

> 思考题：挂起时第二个参数传 `true` 和 `false` 有什么区别？  
> 答：`false` 只挂起定义，挡住新发起，已经在跑的实例照常办理；`true` 连运行中的实例也挂起，它们的待办 complete 时会报「Cannot complete a suspended task」。pmhub 用的是 `true`，我们照抄；如果业务上只想「停止新发起」，应该传 `false`。

---

## P5 实例：我的申请 / 详情 / 取消

### 对照 pmhub

- `WfProcessServiceImpl#selectPageOwnProcessList`：`historyService.createHistoricProcessInstanceQuery().startedBy(userId)`，再查当前任务拼节点名、办理人。
- `WfTaskServiceImpl#stopProcess`（取消申请）：`runtimeService.deleteProcessInstance(procInsId, 原因)`，再把关联表 instanceId 清空、业务状态改回未开始。
- pmhub 的 `stopProcess` **没有校验发起人**，任何人知道实例 id 就能取消；pmhub 也从没写过 `pmhub_wf_cancel`。我们都补上。

### 思路

- 「我的申请」靠 `startedBy`。它依赖启动时 `identityService.setAuthenticatedUserId(userId)`，你的 `startProcess` 里已经有这一句，所以 `ACT_HI_PROCINST.START_USER_ID_` 有值。
- 取消和驳回本质一样：都是 `deleteProcessInstance`，业务侧都要按「驳回」回写。所以把 `WfTaskServiceImpl` 里 complete / reject 那两段回写抽到一个公共类 `WfBizStatusSync`，reject、cancel、以后的结束监听都调它，**不再写第二份 if/else**。
- 删除原因加前缀（`reject:` / `cancel:`），详情接口据此区分「已驳回」和「已取消」。

### 5.1 `workflow/domain/WfCancel.java`

```java
package com.zhq.taskforge.workflow.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Data;

/**
 * 发起人取消的实例记录（pmhub_wf_cancel）。
 */
@Data
@TableName("pmhub_wf_cancel")
public class WfCancel {

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    private String instId;
}
```

### 5.2 `workflow/mapper/WfCancelMapper.java`

```java
package com.zhq.taskforge.workflow.mapper;

import org.apache.ibatis.annotations.Mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhq.taskforge.workflow.domain.WfCancel;

@Mapper
public interface WfCancelMapper extends BaseMapper<WfCancel> {
}
```

### 5.3 `workflow/support/WfBizStatusSync.java`（从 complete / reject 抽出来的回写）

```java
package com.zhq.taskforge.workflow.support;

import java.time.LocalDateTime;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhq.taskforge.common.enums.ProjectStatusEnum;
import com.zhq.taskforge.common.enums.ProjectTaskStatusEnum;
import com.zhq.taskforge.common.utils.SecurityUtils;
import com.zhq.taskforge.workflow.domain.WfTaskProcess;
import com.zhq.taskforge.workflow.mapper.WfTaskProcessMapper;
import com.zhq.taskforge.workflow.service.impl.WfProcessServiceImpl;

/**
 * 流程结果回写业务（pmhub_project_task_process + 任务 / 项目 status）。
 * <p>
 * 通过：流程走到结束事件时调用；驳回 / 取消：实例被删除时调用。
 * 找不到关联记录（比如直接用 /workflow/process/start 发起的流程）就什么都不做。
 */
@Component
public class WfBizStatusSync {

    public static final String APPROVED_PASS = "1";
    public static final String APPROVED_REJECT = "2";

    @Autowired
    private WfTaskProcessMapper wfTaskProcessMapper;

    public void onApproved(String processInstanceId) {
        WfTaskProcess process = finish(processInstanceId, APPROVED_PASS);
        if (process == null) {
            return;
        }
        if (WfProcessServiceImpl.TYPE_TASK.equals(process.getType())) {
            wfTaskProcessMapper.updateTaskStatus(process.getExtraId(), ProjectTaskStatusEnum.DOING.getStatus());
        } else if (WfProcessServiceImpl.TYPE_PROJECT.equals(process.getType())) {
            wfTaskProcessMapper.upateProjectStatus(process.getExtraId(), ProjectStatusEnum.DOING.getStatus());
        }
    }

    public void onRejected(String processInstanceId) {
        WfTaskProcess process = finish(processInstanceId, APPROVED_REJECT);
        if (process != null && WfProcessServiceImpl.TYPE_TASK.equals(process.getType())) {
            wfTaskProcessMapper.updateTaskStatus(process.getExtraId(), ProjectTaskStatusEnum.NO_STARTED.getStatus());
        }
    }

    private WfTaskProcess finish(String processInstanceId, String approved) {
        WfTaskProcess process = wfTaskProcessMapper.selectOne(new LambdaQueryWrapper<WfTaskProcess>()
                .eq(WfTaskProcess::getInstanceId, processInstanceId)
                .last("limit 1"));
        if (process == null) {
            return null;
        }
        process.setApproved(approved);
        process.setInstanceId(null);
        process.setUpdatedBy(String.valueOf(SecurityUtils.getUserId()));
        process.setUpdatedTime(LocalDateTime.now());
        wfTaskProcessMapper.updateById(process);
        return process;
    }
}
```

> 这里的分支和你原来 complete / reject 里的完全一致（通过：任务→进行中、项目→进行中；驳回：只有任务改回未开始），只是挪了位置。

**同时改** `WfTaskServiceImpl#reject`（P6 会给出整份文件，这里只是先让 reject 用上公共回写）：

```java
    @Autowired
    private WfBizStatusSync wfBizStatusSync;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reject(WfTaskBo taskBo) {
        Task task = getMyTask(taskBo.getTaskId());
        String processInstanceId = task.getProcessInstanceId();
        runtimeService.deleteProcessInstance(processInstanceId,
                REJECT_REASON_PREFIX + Objects.toString(taskBo.getComment(), ""));
        wfBizStatusSync.onRejected(processInstanceId);
    }
```

> 注意：你原来的 reject **没有校验当前用户是不是办理人**，任何有驳回权限的人都能驳回别人的待办。这里用 `getMyTask`（P6 里定义）补上。

### 5.4 `workflow/domain/vo/WfInstanceVo.java`

```java
package com.zhq.taskforge.workflow.domain.vo;

import java.util.Date;

import com.fasterxml.jackson.annotation.JsonFormat;

import lombok.Data;

@Data
public class WfInstanceVo {

    private String procInsId;

    private String procDefId;

    private String procDefName;

    private Integer procDefVersion;

    private String deploymentId;

    private String businessKey;

    private String startUserId;

    /** 进行中才有，多个节点用逗号拼 */
    private String currentNodeName;

    /** 进行中才有，多个办理人用逗号拼 */
    private String currentAssignee;

    /** 进行中 / 已完成 / 已驳回 / 已取消 */
    private String status;

    private String deleteReason;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date startTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date endTime;
}
```

### 5.5 `workflow/service/IWfInstanceService.java`

```java
package com.zhq.taskforge.workflow.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.workflow.domain.vo.WfInstanceVo;

/**
 * 流程实例：我的申请 / 详情 / 取消。
 */
public interface IWfInstanceService {

    Page<WfInstanceVo> myList(Long pageNum, Long pageSize);

    /** 发起人、办理过的人、admin 才能看 */
    WfInstanceVo detail(String procInsId);

    /** 只有发起人能取消，且实例必须还在运行 */
    void cancel(String procInsId, String reason);
}
```

### 5.6 `workflow/service/impl/WfInstanceServiceImpl.java`

```java
package com.zhq.taskforge.workflow.service.impl;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import org.flowable.engine.history.HistoricProcessInstance;
import org.flowable.engine.history.HistoricProcessInstanceQuery;
import org.flowable.engine.runtime.ProcessInstance;
import org.flowable.task.api.Task;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.common.exception.ServiceException;
import com.zhq.taskforge.common.utils.SecurityUtils;
import com.zhq.taskforge.workflow.domain.WfCancel;
import com.zhq.taskforge.workflow.domain.vo.WfInstanceVo;
import com.zhq.taskforge.workflow.factory.FlowServiceFactory;
import com.zhq.taskforge.workflow.mapper.WfCancelMapper;
import com.zhq.taskforge.workflow.service.IWfInstanceService;
import com.zhq.taskforge.workflow.support.WfBizStatusSync;

/**
 * 流程实例。
 * <p>
 * 对照 pmhub：{@code WfProcessServiceImpl#selectPageOwnProcessList}、{@code WfTaskServiceImpl#stopProcess}。
 */
@Service
public class WfInstanceServiceImpl extends FlowServiceFactory implements IWfInstanceService {

    public static final String CANCEL_REASON_PREFIX = "cancel:";

    public static final String STATUS_RUNNING = "进行中";
    public static final String STATUS_FINISHED = "已完成";
    public static final String STATUS_REJECTED = "已驳回";
    public static final String STATUS_CANCELED = "已取消";

    @Autowired
    private WfCancelMapper wfCancelMapper;

    @Autowired
    private WfBizStatusSync wfBizStatusSync;

    @Override
    public Page<WfInstanceVo> myList(Long pageNum, Long pageSize) {
        HistoricProcessInstanceQuery query = historyService.createHistoricProcessInstanceQuery()
                .startedBy(currentUserId())
                .orderByProcessInstanceStartTime().desc();
        Page<WfInstanceVo> page = new Page<>(pageNum, pageSize);
        long total = query.count();
        page.setTotal(total);
        if (total == 0) {
            return page;
        }
        int offset = (int) ((pageNum - 1) * pageSize);
        List<HistoricProcessInstance> list = query.listPage(offset, pageSize.intValue());
        page.setRecords(list.stream().map(this::toVo).collect(Collectors.toList()));
        return page;
    }

    @Override
    public WfInstanceVo detail(String procInsId) {
        HistoricProcessInstance hi = historyService.createHistoricProcessInstanceQuery()
                .processInstanceId(procInsId)
                .singleResult();
        if (hi == null) {
            throw new ServiceException("流程实例不存在");
        }
        String userId = currentUserId();
        boolean involved = userId.equals(hi.getStartUserId())
                || SecurityUtils.isAdmin(SecurityUtils.getUserId())
                || historyService.createHistoricTaskInstanceQuery()
                        .processInstanceId(procInsId)
                        .taskAssignee(userId)
                        .count() > 0;
        if (!involved) {
            throw new ServiceException("无权查看该流程");
        }
        return toVo(hi);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(String procInsId, String reason) {
        if (!StringUtils.hasText(procInsId)) {
            throw new ServiceException("流程实例ID不能为空");
        }
        ProcessInstance pi = runtimeService.createProcessInstanceQuery()
                .processInstanceId(procInsId)
                .singleResult();
        if (pi == null) {
            throw new ServiceException("流程已结束或不存在，不能取消");
        }
        if (!currentUserId().equals(pi.getStartUserId())) {
            throw new ServiceException("只有发起人才能取消");
        }
        runtimeService.deleteProcessInstance(procInsId, CANCEL_REASON_PREFIX + Objects.toString(reason, ""));

        WfCancel cancel = new WfCancel();
        cancel.setInstId(procInsId);
        wfCancelMapper.insert(cancel);

        wfBizStatusSync.onRejected(procInsId);
    }

    private WfInstanceVo toVo(HistoricProcessInstance hi) {
        WfInstanceVo vo = new WfInstanceVo();
        vo.setProcInsId(hi.getId());
        vo.setProcDefId(hi.getProcessDefinitionId());
        vo.setProcDefName(hi.getProcessDefinitionName());
        vo.setProcDefVersion(hi.getProcessDefinitionVersion());
        vo.setDeploymentId(hi.getDeploymentId());
        vo.setBusinessKey(hi.getBusinessKey());
        vo.setStartUserId(hi.getStartUserId());
        vo.setStartTime(hi.getStartTime());
        vo.setEndTime(hi.getEndTime());
        vo.setDeleteReason(hi.getDeleteReason());
        if (hi.getEndTime() == null) {
            List<Task> tasks = taskService.createTaskQuery().processInstanceId(hi.getId()).list();
            vo.setCurrentNodeName(tasks.stream().map(Task::getName).distinct().collect(Collectors.joining(",")));
            vo.setCurrentAssignee(tasks.stream().map(Task::getAssignee).filter(Objects::nonNull)
                    .distinct().collect(Collectors.joining(",")));
            vo.setStatus(STATUS_RUNNING);
        } else if (hi.getDeleteReason() == null) {
            vo.setStatus(STATUS_FINISHED);
        } else if (hi.getDeleteReason().startsWith(CANCEL_REASON_PREFIX)) {
            vo.setStatus(STATUS_CANCELED);
        } else {
            vo.setStatus(STATUS_REJECTED);
        }
        return vo;
    }

    private String currentUserId() {
        return String.valueOf(SecurityUtils.getUserId());
    }
}
```

### 5.7 `controller/workflow/WfInstanceController.java`

```java
package com.zhq.taskforge.web.controller.workflow;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.common.annotation.Log;
import com.zhq.taskforge.common.constants.PermissionConstants;
import com.zhq.taskforge.common.core.domain.R;
import com.zhq.taskforge.common.enums.BusinessType;
import com.zhq.taskforge.workflow.domain.bo.WfTaskBo;
import com.zhq.taskforge.workflow.domain.vo.WfInstanceVo;
import com.zhq.taskforge.workflow.service.IWfInstanceService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/workflow/instance")
@Tag(name = "流程实例")
public class WfInstanceController {

    @Autowired
    private IWfInstanceService wfInstanceService;

    @GetMapping("/my")
    @Operation(summary = "我发起的流程")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_PROCESS_OWN_LIST + "')")
    public R<Page<WfInstanceVo>> my(@RequestParam(defaultValue = "1") Long pageNum,
                                    @RequestParam(defaultValue = "10") Long pageSize) {
        return R.ok(wfInstanceService.myList(pageNum, pageSize));
    }

    @GetMapping("/detail/{procInsId}")
    @Operation(summary = "实例详情")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_PROCESS_QUERY + "')")
    public R<WfInstanceVo> detail(@PathVariable String procInsId) {
        return R.ok(wfInstanceService.detail(procInsId));
    }

    /**
     * body: { "procInsId": "...", "comment": "取消原因" }
     */
    @PostMapping("/cancel")
    @Operation(summary = "发起人取消申请")
    @Log(title = "取消申请", businessType = BusinessType.UPDATE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_PROCESS_CANCEL + "')")
    public R<Void> cancel(@RequestBody WfTaskBo bo) {
        wfInstanceService.cancel(bo.getProcInsId(), bo.getComment());
        return R.ok();
    }
}
```

### P5 验证

1. admin 发起一条任务审批（审批人填另一个用户，比如 2）。
2. `GET /workflow/instance/my`：能看到，`status=进行中`，`currentNodeName=审批`，`currentAssignee=2`。
3. 用用户 2 登录调 `cancel`：返回「只有发起人才能取消」。
4. admin 调 `cancel`：
   - `my` 里变成 `已取消`，`endTime` 有值；
   - `pmhub_wf_cancel` 多一行；
   - `pmhub_project_task_process.approved = 2`，`instance_id` 为空；任务 status 回到未开始。
5. 再 cancel 同一个：返回「流程已结束或不存在」。

> 思考题：`my` 为什么查 `historyService` 而不是 `runtimeService`？  
> 答：runtime 表只存还在跑的实例，结束、驳回、取消的都会被删掉；history 表全都留着。「我的申请」要看全部，所以只能查 history。

---

## P6 办理动作：签收 / 转办 / 委派 / 抄送

### 对照 pmhub（`WfTaskServiceImpl`）

| 动作            | pmhub 写法                                                              | 结果                          |
| ------------- | --------------------------------------------------------------------- | --------------------------- |
| claim 签收      | `taskService.claim(taskId, userId)`                                   | 候选任务变成我的待办                  |
| transfer 转办   | `setOwner(taskId, 当前人)` + `setAssignee(taskId, 目标人)`                  | 任务彻底交给对方，办完流程继续往下走          |
| delegate 委派   | `setOwner(taskId, 当前人)` + `delegateTask(taskId, 目标人)`                 | 对方办完任务**回到我手里**，我再办一次流程才往下走 |
| complete 遇到委派 | `if (DelegationState.PENDING) resolveTask(taskId) else complete(...)` | 这就是「委派回归规则」                 |
| copy 抄送       | `WfCopyServiceImpl#makeCopy`：按 copyUserIds 批量 insert `pmhub_wf_copy`  | 被抄送人在「抄送我的」里能看到             |

pmhub 里转办 / 委派还会发企微、清 RocketMQ 消息、写审批意见，这些都不做。

### 思路

- 所有动作都先 `getMyTask`：任务存在且办理人是我。签收例外（签收前任务没有办理人）。
- 签收：任务已有办理人就拒绝；我不是候选人也拒绝。真正防并发的是 Flowable 自己（claim 内部会再判断一次并带乐观锁），我们的判断是为了返回友好提示。
- 转办 / 委派的目标用户要在 `sys_user` 里存在，workflow 模块不依赖 system，就在 `WfCopyMapper` 里写一个 `@Select` 查。
- 待签列表：`taskCandidateUser(userId)`，Flowable 只返回**还没被签收**的候选任务。

### 6.1 `workflow/domain/WfCopy.java`

```java
package com.zhq.taskforge.workflow.domain;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;

import lombok.Data;

/**
 * 流程抄送（pmhub_wf_copy）。
 */
@Data
@TableName("pmhub_wf_copy")
public class WfCopy {

    @TableId(type = IdType.ASSIGN_UUID)
    private String copyId;

    private String title;

    /** 流程定义 id */
    private String processId;

    private String processName;

    /** 分类编码 */
    private String categoryId;

    private String deploymentId;

    private String instanceId;

    private String taskId;

    /** 被抄送人 */
    private Long userId;

    /** 抄送人 */
    private Long originatorId;

    private String originatorName;

    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    @TableLogic(value = "0", delval = "2")
    @JsonIgnore
    private String delFlag;
}
```

### 6.2 `workflow/mapper/WfCopyMapper.java`

```java
package com.zhq.taskforge.workflow.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhq.taskforge.workflow.domain.WfCopy;

@Mapper
public interface WfCopyMapper extends BaseMapper<WfCopy> {

    @Select("select count(1) from sys_user where user_id = #{userId} and del_flag = '0'")
    int countUser(@Param("userId") Long userId);

    @Select("select nick_name from sys_user where user_id = #{userId} and del_flag = '0'")
    String selectNickName(@Param("userId") Long userId);
}
```

### 6.3 `workflow/domain/bo/WfTaskBo.java`（加两个字段）

```java
package com.zhq.taskforge.workflow.domain.bo;

import java.util.List;
import java.util.Map;

import lombok.Data;

/**
 * 办理任务入参（对照 pmhub WfTaskBo，字段可按需再扩）。
 */
@Data
public class WfTaskBo {

    /** Flowable 用户任务 id */
    private String taskId;

    /** 流程实例 id */
    private String procInsId;

    /** 办理意见 / 取消原因 */
    private String comment;

    /** 流程变量（可选） */
    private Map<String, Object> variables;

    /** 转办 / 委派的目标用户 id */
    private String userId;

    /** 抄送人 id 列表 */
    private List<Long> copyUserIds;
}
```

### 6.4 `workflow/service/IWfCopyService.java`

```java
package com.zhq.taskforge.workflow.service;

import java.util.List;

import org.flowable.task.api.Task;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.workflow.domain.WfCopy;

/**
 * 流程抄送。
 */
public interface IWfCopyService {

    /** 给 userIds 每人写一条抄送记录；userIds 为空直接返回 */
    void makeCopy(Task task, List<Long> userIds);

    /** 抄送给当前用户的 */
    Page<WfCopy> myCopyList(Long pageNum, Long pageSize, String processName);
}
```

### 6.5 `workflow/service/impl/WfCopyServiceImpl.java`

```java
package com.zhq.taskforge.workflow.service.impl;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;

import org.flowable.engine.history.HistoricProcessInstance;
import org.flowable.engine.repository.Deployment;
import org.flowable.task.api.Task;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.common.exception.ServiceException;
import com.zhq.taskforge.common.utils.SecurityUtils;
import com.zhq.taskforge.workflow.domain.WfCopy;
import com.zhq.taskforge.workflow.factory.FlowServiceFactory;
import com.zhq.taskforge.workflow.mapper.WfCopyMapper;
import com.zhq.taskforge.workflow.service.IWfCopyService;

/**
 * 流程抄送。
 * <p>
 * 对照 pmhub：{@code WfCopyServiceImpl#makeCopy / #selectPageList}。
 */
@Service
public class WfCopyServiceImpl extends FlowServiceFactory implements IWfCopyService {

    @Autowired
    private WfCopyMapper wfCopyMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void makeCopy(Task task, List<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return;
        }
        HistoricProcessInstance hi = historyService.createHistoricProcessInstanceQuery()
                .processInstanceId(task.getProcessInstanceId())
                .singleResult();
        Deployment deployment = repositoryService.createDeploymentQuery()
                .deploymentId(hi.getDeploymentId())
                .singleResult();
        Long originatorId = SecurityUtils.getUserId();
        String originatorName = wfCopyMapper.selectNickName(originatorId);
        String username = SecurityUtils.getUsername();
        LocalDateTime now = LocalDateTime.now();

        for (Long userId : new LinkedHashSet<>(userIds)) {
            if (wfCopyMapper.countUser(userId) == 0) {
                throw new ServiceException("抄送人不存在：" + userId);
            }
            WfCopy copy = new WfCopy();
            copy.setTitle(hi.getProcessDefinitionName() + "-" + task.getName());
            copy.setProcessId(hi.getProcessDefinitionId());
            copy.setProcessName(hi.getProcessDefinitionName());
            copy.setCategoryId(deployment == null ? null : deployment.getCategory());
            copy.setDeploymentId(hi.getDeploymentId());
            copy.setInstanceId(hi.getId());
            copy.setTaskId(task.getId());
            copy.setUserId(userId);
            copy.setOriginatorId(originatorId);
            copy.setOriginatorName(originatorName);
            copy.setCreateBy(username);
            copy.setCreateTime(now);
            wfCopyMapper.insert(copy);
        }
    }

    @Override
    public Page<WfCopy> myCopyList(Long pageNum, Long pageSize, String processName) {
        LambdaQueryWrapper<WfCopy> qw = new LambdaQueryWrapper<WfCopy>()
                .eq(WfCopy::getUserId, SecurityUtils.getUserId())
                .like(StringUtils.hasText(processName), WfCopy::getProcessName, processName)
                .orderByDesc(WfCopy::getCreateTime);
        return wfCopyMapper.selectPage(new Page<>(pageNum, pageSize), qw);
    }
}
```

### 6.6 `workflow/service/IWfTaskService.java`（整份）

```java
package com.zhq.taskforge.workflow.service;

import java.util.List;
import java.util.Map;

import com.zhq.taskforge.workflow.domain.bo.WfTaskBo;
import com.zhq.taskforge.workflow.domain.vo.WfTaskVo;

/**
 * 用户任务办理。
 */
public interface IWfTaskService {

    /**
     * 通过。委派中的任务只 resolve 回 owner，不推进流程。
     */
    void complete(WfTaskBo taskBo);

    /**
     * 驳回：结束实例，业务按驳回回写。
     */
    void reject(WfTaskBo taskBo);

    /**
     * 若首节点为发起人，则自动 complete（对照 pmhub startFirstTask）。
     */
    void startFirstTask(String processInstanceId, Map<String, Object> variables);

    /** 签收候选任务 */
    void claim(WfTaskBo taskBo);

    /** 转办：任务彻底交给 userId */
    void transfer(WfTaskBo taskBo);

    /** 委派：userId 办完后任务回到当前人 */
    void delegate(WfTaskBo taskBo);

    /** 抄送给 copyUserIds */
    void copy(WfTaskBo taskBo);

    /** 待签：我是候选人且还没人签收的任务 */
    List<WfTaskVo> claimList();
}
```

### 6.7 `workflow/service/impl/WfTaskServiceImpl.java`（整份替换）

```java
package com.zhq.taskforge.workflow.service.impl;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.flowable.engine.runtime.ProcessInstance;
import org.flowable.task.api.DelegationState;
import org.flowable.task.api.Task;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.zhq.taskforge.common.exception.ServiceException;
import com.zhq.taskforge.common.utils.SecurityUtils;
import com.zhq.taskforge.workflow.domain.bo.WfTaskBo;
import com.zhq.taskforge.workflow.domain.vo.WfTaskVo;
import com.zhq.taskforge.workflow.factory.FlowServiceFactory;
import com.zhq.taskforge.workflow.mapper.WfCopyMapper;
import com.zhq.taskforge.workflow.service.IWfCopyService;
import com.zhq.taskforge.workflow.service.IWfTaskService;
import com.zhq.taskforge.workflow.support.WfBizStatusSync;

/**
 * 用户任务办理。
 * <p>
 * 对照 pmhub：{@code WfTaskServiceImpl#complete / #claim / #transferTask / #delegateTask}。
 */
@Service
public class WfTaskServiceImpl extends FlowServiceFactory implements IWfTaskService {

    public static final String REJECT_REASON_PREFIX = "reject:";

    @Autowired
    private WfBizStatusSync wfBizStatusSync;

    @Autowired
    private IWfCopyService wfCopyService;

    @Autowired
    private WfCopyMapper wfCopyMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void complete(WfTaskBo taskBo) {
        Task task = getMyTask(taskBo.getTaskId());
        Map<String, Object> vars = taskBo.getVariables();
        boolean hasVars = vars != null && !vars.isEmpty();

        // 被委派人办完：任务回到 owner 手里，流程不往下走
        if (DelegationState.PENDING.equals(task.getDelegationState())) {
            if (hasVars) {
                taskService.resolveTask(task.getId(), vars);
            } else {
                taskService.resolveTask(task.getId());
            }
            return;
        }

        String processInstanceId = task.getProcessInstanceId();
        if (hasVars) {
            taskService.complete(task.getId(), vars);
        } else {
            taskService.complete(task.getId());
        }
        ProcessInstance pi = runtimeService.createProcessInstanceQuery()
                .processInstanceId(processInstanceId)
                .singleResult();
        if (pi == null) {
            wfBizStatusSync.onApproved(processInstanceId);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reject(WfTaskBo taskBo) {
        Task task = getMyTask(taskBo.getTaskId());
        String processInstanceId = task.getProcessInstanceId();
        runtimeService.deleteProcessInstance(processInstanceId,
                REJECT_REASON_PREFIX + Objects.toString(taskBo.getComment(), ""));
        wfBizStatusSync.onRejected(processInstanceId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void startFirstTask(String processInstanceId, Map<String, Object> variables) {
        List<Task> tasks = taskService.createTaskQuery()
                .processInstanceId(processInstanceId).list();
        String initiator = variables == null ? null : (String) variables.get("initiator");
        for (Task task : tasks) {
            if (initiator != null && initiator.equals(task.getAssignee())) {
                taskService.complete(task.getId(), variables);
                return;
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void claim(WfTaskBo taskBo) {
        Task task = getTaskOrThrow(taskBo.getTaskId());
        String userId = currentUserId();
        if (task.getAssignee() != null) {
            if (userId.equals(task.getAssignee())) {
                return;
            }
            throw new ServiceException("任务已被其他人签收");
        }
        long candidate = taskService.createTaskQuery()
                .taskId(task.getId())
                .taskCandidateUser(userId)
                .count();
        if (candidate == 0) {
            throw new ServiceException("你不是这条任务的候选人");
        }
        taskService.claim(task.getId(), userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void transfer(WfTaskBo taskBo) {
        Task task = getMyTask(taskBo.getTaskId());
        String target = checkTargetUser(taskBo.getUserId(), task);
        taskService.setOwner(task.getId(), currentUserId());
        taskService.setAssignee(task.getId(), target);
        wfCopyService.makeCopy(task, taskBo.getCopyUserIds());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delegate(WfTaskBo taskBo) {
        Task task = getMyTask(taskBo.getTaskId());
        if (DelegationState.PENDING.equals(task.getDelegationState())) {
            throw new ServiceException("任务正在委派中，不能再委派");
        }
        String target = checkTargetUser(taskBo.getUserId(), task);
        taskService.setOwner(task.getId(), currentUserId());
        taskService.delegateTask(task.getId(), target);
        wfCopyService.makeCopy(task, taskBo.getCopyUserIds());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void copy(WfTaskBo taskBo) {
        Task task = getMyTask(taskBo.getTaskId());
        if (taskBo.getCopyUserIds() == null || taskBo.getCopyUserIds().isEmpty()) {
            throw new ServiceException("请选择抄送人");
        }
        wfCopyService.makeCopy(task, taskBo.getCopyUserIds());
    }

    @Override
    public List<WfTaskVo> claimList() {
        List<Task> tasks = taskService.createTaskQuery()
                .taskCandidateUser(currentUserId())
                .orderByTaskCreateTime().desc()
                .list();
        return tasks.stream().map(task -> {
            WfTaskVo vo = new WfTaskVo();
            vo.setTaskId(task.getId());
            vo.setTaskName(task.getName());
            vo.setProcInsId(task.getProcessInstanceId());
            vo.setProcDefId(task.getProcessDefinitionId());
            ProcessInstance pi = runtimeService.createProcessInstanceQuery()
                    .processInstanceId(task.getProcessInstanceId())
                    .singleResult();
            if (pi != null) {
                vo.setProcDefName(pi.getProcessDefinitionName());
                vo.setBusinessKey(pi.getBusinessKey());
            }
            vo.setCreateTime(task.getCreateTime());
            return vo;
        }).collect(Collectors.toList());
    }

    private Task getTaskOrThrow(String taskId) {
        if (!StringUtils.hasText(taskId)) {
            throw new ServiceException("任务ID不能为空");
        }
        Task task = taskService.createTaskQuery().taskId(taskId).singleResult();
        if (task == null) {
            throw new ServiceException("任务不存在");
        }
        return task;
    }

    private Task getMyTask(String taskId) {
        Task task = getTaskOrThrow(taskId);
        if (!currentUserId().equals(task.getAssignee())) {
            throw new ServiceException("用户不匹配");
        }
        return task;
    }

    private String checkTargetUser(String userId, Task task) {
        if (!StringUtils.hasText(userId)) {
            throw new ServiceException("请选择目标用户");
        }
        long id;
        try {
            id = Long.parseLong(userId);
        } catch (NumberFormatException e) {
            throw new ServiceException("用户ID格式不对");
        }
        if (wfCopyMapper.countUser(id) == 0) {
            throw new ServiceException("目标用户不存在");
        }
        if (userId.equals(task.getAssignee())) {
            throw new ServiceException("不能交给自己");
        }
        return userId;
    }

    private String currentUserId() {
        return String.valueOf(SecurityUtils.getUserId());
    }
}
```

> `complete` 里「实例没了就 onApproved」这几行是**过渡写法**，P7 会把它换成全局监听并删掉。  
> 判断条件从你原来的「剩余任务数 == 0」改成了「运行时实例不存在」：流程停在定时器、接收任务这类非用户任务节点时，待办数也是 0，但流程并没有结束。

### 6.8 `controller/workflow/WfTaskController.java`（整份替换）

```java
package com.zhq.taskforge.web.controller.workflow;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.common.annotation.Log;
import com.zhq.taskforge.common.constants.PermissionConstants;
import com.zhq.taskforge.common.core.domain.R;
import com.zhq.taskforge.common.enums.BusinessType;
import com.zhq.taskforge.workflow.domain.WfCopy;
import com.zhq.taskforge.workflow.domain.bo.WfTaskBo;
import com.zhq.taskforge.workflow.domain.vo.WfTaskVo;
import com.zhq.taskforge.workflow.service.IWfCopyService;
import com.zhq.taskforge.workflow.service.IWfProcessService;
import com.zhq.taskforge.workflow.service.IWfTaskService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * 待办办理 + 业务侧启动审批入口。
 */
@RestController
@RequestMapping("/workflow/task")
@Tag(name = "流程任务")
public class WfTaskController {

    @Autowired
    private IWfTaskService wfTaskService;

    @Autowired
    private IWfProcessService wfProcessService;

    @Autowired
    private IWfCopyService wfCopyService;

    @PostMapping("/complete")
    @Operation(summary = "同意办理")
    @Log(title = "流程办理", businessType = BusinessType.UPDATE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WORKFLOW_TASK_COMPLETE + "')")
    public R<Void> complete(@RequestBody WfTaskBo taskBo) {
        wfTaskService.complete(taskBo);
        return R.ok();
    }

    @PostMapping("/reject")
    @Operation(summary = "驳回")
    @Log(title = "流程驳回", businessType = BusinessType.UPDATE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WORKFLOW_TASK_REJECT + "')")
    public R<Void> reject(@RequestBody WfTaskBo taskBo) {
        wfTaskService.reject(taskBo);
        return R.ok();
    }

    /** body: { "taskId": "..." } */
    @PostMapping("/claim")
    @Operation(summary = "签收")
    @Log(title = "流程签收", businessType = BusinessType.UPDATE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_PROCESS_CLAIM + "')")
    public R<Void> claim(@RequestBody WfTaskBo taskBo) {
        wfTaskService.claim(taskBo);
        return R.ok();
    }

    /** body: { "taskId": "...", "userId": "2", "copyUserIds": [3] } */
    @PostMapping("/transfer")
    @Operation(summary = "转办")
    @Log(title = "流程转办", businessType = BusinessType.UPDATE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_PROCESS_APPROVAL + "')")
    public R<Void> transfer(@RequestBody WfTaskBo taskBo) {
        wfTaskService.transfer(taskBo);
        return R.ok();
    }

    /** body: { "taskId": "...", "userId": "2" } */
    @PostMapping("/delegate")
    @Operation(summary = "委派")
    @Log(title = "流程委派", businessType = BusinessType.UPDATE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_PROCESS_APPROVAL + "')")
    public R<Void> delegate(@RequestBody WfTaskBo taskBo) {
        wfTaskService.delegate(taskBo);
        return R.ok();
    }

    /** body: { "taskId": "...", "copyUserIds": [2, 3] } */
    @PostMapping("/copy")
    @Operation(summary = "抄送")
    @Log(title = "流程抄送", businessType = BusinessType.INSERT)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_PROCESS_APPROVAL + "')")
    public R<Void> copy(@RequestBody WfTaskBo taskBo) {
        wfTaskService.copy(taskBo);
        return R.ok();
    }

    @GetMapping("/claimList")
    @Operation(summary = "待签任务")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_PROCESS_CLAIM_LIST + "')")
    public R<List<WfTaskVo>> claimList() {
        return R.ok(wfTaskService.claimList());
    }

    @GetMapping("/copyList")
    @Operation(summary = "抄送我的")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_PROCESS_COPY_LIST + "')")
    public R<Page<WfCopy>> copyList(@RequestParam(defaultValue = "1") Long pageNum,
                                    @RequestParam(defaultValue = "10") Long pageSize,
                                    @RequestParam(required = false) String processName) {
        return R.ok(wfCopyService.myCopyList(pageNum, pageSize, processName));
    }

    /**
     * 启动任务审批。body: { "taskId": "...", "approver": "1" }
     */
    @PostMapping("/startTaskApprove")
    @Operation(summary = "启动任务审批")
    @Log(title = "任务审批", businessType = BusinessType.INSERT)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.PROJECT_TASK_APPROVE + "')")
    public R<String> startTaskApprove(@RequestBody Map<String, String> body) {
        return R.ok(wfProcessService.startTaskApprove(body.get("taskId"), body.get("approver")));
    }

    @PostMapping("/startProjectApprove")
    @Operation(summary = "启动项目审批")
    @Log(title = "项目审批", businessType = BusinessType.INSERT)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.PROJECT_APPROVE + "')")
    public R<String> startProjectApprove(@RequestBody Map<String, String> body) {
        return R.ok(wfProcessService.startProjectApprove(body.get("projectId"), body.get("approver")));
    }
}
```

### 6.9 测试签收用的 BPMN（不放进 resources，直接用模型接口保存 + 部署）

```xml
<?xml version="1.0" encoding="UTF-8"?>
<definitions xmlns="http://www.omg.org/spec/BPMN/20100524/MODEL"
             xmlns:flowable="http://flowable.org/bpmn"
             targetNamespace="http://taskforge.zhq.com/bpmn">
  <process id="claim_demo" name="签收演示" isExecutable="true">
    <startEvent id="startEvent" name="开始"/>
    <userTask id="submitTask" name="提交申请" flowable:assignee="${initiator}"/>
    <userTask id="claimTask" name="候选人签收" flowable:candidateUsers="${candidates}"/>
    <endEvent id="endEvent" name="结束"/>
    <sequenceFlow id="f1" sourceRef="startEvent" targetRef="submitTask"/>
    <sequenceFlow id="f2" sourceRef="submitTask" targetRef="claimTask"/>
    <sequenceFlow id="f3" sourceRef="claimTask" targetRef="endEvent"/>
  </process>
</definitions>
```

`candidates` 传逗号分隔的字符串，Flowable 会自己拆成多个候选人。

### P6 验证

用户 1 = admin，用户 2、3 = 两个普通用户（需要有对应权限，或者全程用 admin 和一个有权限的用户）。

**转办**

1. admin 发起任务审批，审批人 = 1（自己），`GET /workflow/process/todoList` 能看到「审批」。
2. `POST /workflow/task/transfer`：`{"taskId":"...","userId":"2"}`。
3. admin 的 todoList 里没了；用户 2 登录，todoList 里出现。

**委派**

1. 再发起一条，审批人 = 1。admin 委派给 2：`{"taskId":"...","userId":"2"}`。
2. 用户 2 的待办里出现；用户 2 complete：返回成功，但**流程没结束**，任务回到 admin 的待办（库里 `ACT_RU_TASK.DELEGATION_` 从 `PENDING` 变成 `RESOLVED`）。
3. admin 再 complete 一次，流程结束，业务状态变成进行中。

**抄送**

1. 对一条自己的待办：`POST /workflow/task/copy`：`{"taskId":"...","copyUserIds":[2]}`。
2. `pmhub_wf_copy` 多一行，`user_id = 2`；用户 2 调 `GET /workflow/task/copyList` 能看到，admin 调看不到这条。

**签收**

1. save + deploy 上面的 `claim_demo`。
2. `POST /workflow/process/start`：`{"processKey":"claim_demo","variables":{"candidates":"1,2"}}`。
3. admin 和用户 2 的 `claimList` 都能看到「候选人签收」。
4. admin claim 成功；用户 2 的 claimList 里消失，用户 2 再 claim 返回「任务已被其他人签收」。
5. admin 的 todoList 里出现这条，可以 complete。

> 思考题：转办和委派最终都是「别人在办」，区别到底在哪？  
> 答：转办后 assignee 就是对方，对方 complete 流程直接往下走，跟我没关系了；委派后 owner 还是我，对方 complete 只是 `resolveTask` 把任务还给我，必须我再 complete 一次流程才往下走。所以 complete 里必须先判断 `DelegationState.PENDING`，否则被委派人一 complete 就把流程推走了，委派就变成了转办。

---

## P7 结束回调：全局监听

### 对照 pmhub

- `config/FlowableListenerConfig`：拿 `SpringProcessEngineConfiguration.getEventDispatcher()`，给 `PROCESS_COMPLETED` 挂 `GlobalProcessEndListener`。
- `listener/GlobalProcessEndListener extends AbstractFlowableEngineEventListener`，重写 `processCompleted`：按 instanceId 找关联表，通过就改任务状态。

### 思路

P6 的 complete 是「办完后自己去查流程还在不在」。问题是：

1. 只有走 `/workflow/task/complete` 这一个入口才会回写；以后流程里加了服务任务、定时器、网关自动走到结束，就漏了；
2. 每个会让流程结束的入口都得记得写这一段。

全局监听是在 Flowable 引擎里「流程走到结束事件」这一刻触发，不管从哪个入口推进的都一定会执行。

几个必须知道的点：

- `PROCESS_COMPLETED` **只在流程走到结束事件时触发**。`deleteProcessInstance`（驳回、取消）触发的是 `PROCESS_CANCELLED`，所以驳回和取消仍由 reject / cancel 自己调 `onRejected`，不会和监听重复。
- 监听在 complete 的同一个线程、同一个事务里同步执行（`async-executor-activate: false`），所以能拿到 `SecurityUtils` 的当前用户；回写失败时整个 complete 一起回滚。
- `isFailOnException()` **默认返回 false**：监听里抛异常，Flowable 只打日志然后吞掉，流程照样结束，业务状态却没改。必须重写成 true。
- 注册用 `runtimeService.addEventListener`，在 `@PostConstruct` 里执行一次即可。pmhub 用的是 `ContextRefreshedEvent`，那个事件在有子容器时可能触发多次，导致重复注册。

### 7.1 `workflow/listener/GlobalProcessEndListener.java`

```java
package com.zhq.taskforge.workflow.listener;

import org.flowable.common.engine.api.delegate.event.FlowableEngineEntityEvent;
import org.flowable.engine.delegate.event.AbstractFlowableEngineEventListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.zhq.taskforge.workflow.support.WfBizStatusSync;

/**
 * 流程走到结束事件时回写业务。驳回 / 取消是删除实例，不会进这里。
 * <p>
 * 对照 pmhub：{@code GlobalProcessEndListener}。
 */
@Component
public class GlobalProcessEndListener extends AbstractFlowableEngineEventListener {

    @Autowired
    private WfBizStatusSync wfBizStatusSync;

    @Override
    protected void processCompleted(FlowableEngineEntityEvent event) {
        wfBizStatusSync.onApproved(event.getProcessInstanceId());
    }

    /** 回写失败要让整个 complete 回滚；默认 false 会吞掉异常 */
    @Override
    public boolean isFailOnException() {
        return true;
    }
}
```

### 7.2 `workflow/config/FlowableListenerConfig.java`

```java
package com.zhq.taskforge.workflow.config;

import org.flowable.common.engine.api.delegate.event.FlowableEngineEventType;
import org.flowable.engine.RuntimeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;

import com.zhq.taskforge.workflow.listener.GlobalProcessEndListener;

import jakarta.annotation.PostConstruct;

/**
 * 注册 Flowable 全局事件监听（对照 pmhub FlowableListenerConfig）。
 */
@Configuration
public class FlowableListenerConfig {

    @Autowired
    private RuntimeService runtimeService;

    @Autowired
    private GlobalProcessEndListener globalProcessEndListener;

    @PostConstruct
    public void registerListeners() {
        runtimeService.addEventListener(globalProcessEndListener, FlowableEngineEventType.PROCESS_COMPLETED);
    }
}
```

### 7.3 改 `WfTaskServiceImpl#complete`：删掉过渡写法

把 P6 里 complete 的后半段：

```java
        String processInstanceId = task.getProcessInstanceId();
        if (hasVars) {
            taskService.complete(task.getId(), vars);
        } else {
            taskService.complete(task.getId());
        }
        ProcessInstance pi = runtimeService.createProcessInstanceQuery()
                .processInstanceId(processInstanceId)
                .singleResult();
        if (pi == null) {
            wfBizStatusSync.onApproved(processInstanceId);
        }
```

改成：

```java
        if (hasVars) {
            taskService.complete(task.getId(), vars);
        } else {
            taskService.complete(task.getId());
        }
```

`ProcessInstance` 的 import 还在被 `claimList` 用，不要删。

### P7 验证（就是整个 Sprint 的主线验收）

1. `mvn clean install -DskipTests`，重启 admin。
2. 新建（或复用）分类 `task` → 保存模型 → 部署。
3. 找一个状态是「未开始」的任务，`startTaskApprove`（审批人 = 2）。
4. 用户 2 `complete`：
   - 任务 status 变成进行中；
   - `pmhub_project_task_process.approved = 1`，`instance_id` 为空；
   - `GET /workflow/instance/my`（admin）里这条是「已完成」。
5. 再发起一条，用户 2 `reject`：任务回到未开始，`approved = 2`，`my` 里是「已驳回」。
6. 反向验证 `isFailOnException`：临时在 `onApproved` 第一行加 `throw new RuntimeException("test")`，再走一次 complete，应该返回失败、待办还在、任务状态没变。验证完删掉。

> 思考题 1：如果把 `isFailOnException` 去掉，第 6 步会怎样？  
> 答：complete 返回成功，流程结束了，但业务状态没变，关联表还是「审批中」，这条任务永远改不了状态。这就是最难查的那种「数据不一致」。
>
> 思考题 2：监听里为什么直接调 `SecurityUtils.getUserId()` 没问题？什么情况下会出问题？  
> 答：现在监听在请求线程里同步执行，SecurityContext 还在。如果以后打开 `async-executor-activate`，或者流程里有异步节点，结束事件会在 Flowable 的作业线程里触发，那时没有登录用户，`getUserId()` 会抛异常。到那一步就要改成从流程变量里取操作人。

---

## 收尾：验收清单

- [ ] 能新建分类、保存一份 bpmn、部署后待办可办（P1–P3、P7）
- [ ] 挂起后不能再启该定义；激活后恢复（P4）
- [ ] 转办后原办理人待办消失、目标用户出现（P6）
- [ ] 抄送写入 `pmhub_wf_copy`，被抄送人可查列表（P6）
- [ ] 发起人能看到「我的申请」，取消后实例结束（P5）

编译：`mvn -pl taskforge-admin -am -DskipTests compile`

## 已知取舍（以后可以加分）

- 模型没做多版本（pmhub 的 `newVersion` / `latestModel`），save 直接覆盖同一份草稿。
- 转办 / 委派没写审批意见（`taskService.addComment` 需要先 `identityService.setAuthenticatedUserId`，要配合 finally 清理线程变量）。
- 列表接口里有 N+1 查询（每条模型查一次 model_deploy、每条定义查一次部署和实例数），数据量小没关系。
- 删除表单不检查是否被模型引用：部署时已经快照，删表单不影响已部署的版本，只会让以后重新部署时报「表单不存在」。
