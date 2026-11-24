# Sprint R 完整代码指南（R1–R5）

> 配套计划：[18-sprint-r-materials.md](./18-sprint-r-materials.md)  
> 用法：按 R0 → R1 → … → R5 顺序敲。每步末尾有「验证」，通过再进下一步。  
> 包名：`com.zhq.taskforge.materials` / `com.zhq.taskforge.workflow`；对照只读：`E:\pmhub-boot`。

---

## 先看清楚的几件事（写之前必读）

| 现状                                                            | 影响            | 本指南处理                                                                                                                     |
| ------------------------------------------------------------- | ------------- | ------------------------------------------------------------------------------------------------------------------------- |
| 开源 pmhub **没有**完整 `MaterialsController`（物料主数据在闭源/截断层）         | 只能靠表结构 + 计划写  | 按 `pmhub_materials` 建实体与 CRUD                                                                                             |
| 表有 `deleted`（0/1），**没有**库存流水表                                 | 删除走软删         | `deleted=1`；库存只改 `base_storehouse_count`                                                                                  |
| 唯一键是 `(code, materials_type_id)`，不是全局 code 唯一                 | 「编码唯一」要以表为准   | 同类别下 code 唯一；`materials_type_id` 必填（可先写死一个 UUID 冒烟）                                                                       |
| `base_storehouse_count` 注释是「期初库存」                             | 计划要报废减库存      | **本 Sprint 把它当「当前可扣库存」**；通过时扣减；不足则失败不扣成负数。注释写清                                                                            |
| `pmhub_materials_approval_set` 已有；`extra_id` + `type` 可挂任务/项目 | 物料报废也复用这张表    | `type=materials_scrap`，`extra_id=物料id`，存 `definition_id`/`deployment_id`                                                  |
| 库里 **没有** `pmhub_materials_scrapped_process`                  | 报废关联无处落       | R0 给建表 SQL（对齐 pmhub 实体 + 本计划的数量/原因/备注）                                                                                    |
| `taskforge-materials` ↔ `taskforge-workflow` 若互相依赖会环          | 编译失败          | **materials 只依赖 common**；审批/报废/扣库存放 **workflow + admin 编排**；扣库存用 workflow Mapper 里的 SQL（同 `WfTaskProcessMapper` 改任务状态的做法） |
| 待办/通过/驳回已有                                                    | 不必新写 complete | 扩展 `WfBizStatusSync`：先查报废关联，再查任务/项目关联                                                                                     |

改了 common / materials / workflow 后：

```powershell
mvn clean install -DskipTests
mvn -pl taskforge-admin spring-boot:run
```

最终文件清单（✚ 新建，✎ 修改）：

```text
父 pom.xml / taskforge-admin/pom.xml
  ✎ 增加 module + 依赖 taskforge-materials
taskforge-admin/.../TaskForgeApplication.java
  ✎ @MapperScan 增加 materials.mapper

taskforge-common
  ✎ constants/PermissionConstants.java

taskforge-materials/                    # 整模块新建
  pom.xml
  domain/Materials.java
  domain/vo/MaterialsExcelVO.java
  domain/vo/MaterialsQueryVO.java
  mapper/MaterialsMapper.java
  service/IMaterialsService.java
  service/impl/MaterialsServiceImpl.java

taskforge-workflow
  ✚ domain/MaterialsApprovalSet.java
  ✚ domain/dto/MaterialsApprovalSetDTO.java
  ✚ domain/vo/MaterialsApprovalSetVO.java
  ✚ domain/WfMaterialsScrappedProcess.java
  ✚ domain/bo/MaterialsScrapStartBo.java
  ✚ mapper/MaterialsApprovalSetMapper.java
  ✚ mapper/WfMaterialsScrappedProcessMapper.java   # + decreaseStock SQL
  ✚ service/IMaterialsApprovalSetService + impl
  ✚ service/IMaterialsScrapService + impl
  ✎ support/WfBizStatusSync.java                   # 报废通过/驳回

taskforge-admin/.../controller/materials/
  ✚ MaterialsController.java
  ✚ MaterialsApprovalSetController.java
  ✚ MaterialsScrapController.java
```

---

## R0 建表 + 权限 + 空模块骨架

### 0.1 报废关联表（库里没有，必须建）

```sql
CREATE TABLE IF NOT EXISTS `pmhub_materials_scrapped_process` (
  `id` varchar(64) NOT NULL,
  `approved` varchar(10) DEFAULT NULL COMMENT '0审批中 1通过 2驳回 3异常',
  `material_id` varchar(64) DEFAULT NULL,
  `instance_id` varchar(64) DEFAULT NULL,
  `deployment_id` varchar(64) DEFAULT NULL,
  `definition_id` varchar(64) DEFAULT NULL,
  `task_id` varchar(64) DEFAULT NULL,
  `scrap_qty` decimal(15,3) NOT NULL DEFAULT 0 COMMENT '报废数量',
  `reason` varchar(512) DEFAULT NULL,
  `remark` varchar(2048) DEFAULT NULL COMMENT '操作说明流水（R5）',
  `type` varchar(32) DEFAULT 'materials_scrap',
  `url` varchar(512) DEFAULT NULL,
  `created_by` varchar(64) DEFAULT NULL,
  `created_time` datetime DEFAULT NULL,
  `updated_by` varchar(64) DEFAULT NULL,
  `updated_time` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_material_approved` (`material_id`,`approved`),
  KEY `idx_instance` (`instance_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='物料报废流程关联';
```

### 0.2 权限常量

在 `PermissionConstants` 末尾加：

```java
    /** 物料（Sprint R；菜单可后补，admin *:*:* 可测） */
    public static final String MATERIALS_LIST = "materials:materials:list";
    public static final String MATERIALS_ADD = "materials:materials:add";
    public static final String MATERIALS_EDIT = "materials:materials:edit";
    public static final String MATERIALS_REMOVE = "materials:materials:remove";
    public static final String MATERIALS_EXPORT = "materials:materials:export";
    public static final String MATERIALS_IMPORT = "materials:materials:import";
    public static final String MATERIALS_APPROVAL_SET = "materials:approvalSet:edit";
    public static final String MATERIALS_SCRAP_START = "materials:scrap:start";
```

### 0.3 父 POM

`pom.xml` 的 `<modules>` 增加：

```xml
        <module>taskforge-materials</module>
```

`<dependencyManagement>` 增加：

```xml
            <dependency>
                <groupId>com.zhq</groupId>
                <artifactId>taskforge-materials</artifactId>
                <version>${project.version}</version>
            </dependency>
```

### 0.4 `taskforge-materials/pom.xml`

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>
    <parent>
        <groupId>com.zhq</groupId>
        <artifactId>TaskForge</artifactId>
        <version>0.0.1-SNAPSHOT</version>
    </parent>
    <artifactId>taskforge-materials</artifactId>
    <name>taskforge-materials</name>
    <description>Materials master data (Sprint R)</description>
    <dependencies>
        <dependency>
            <groupId>com.baomidou</groupId>
            <artifactId>mybatis-plus-spring-boot3-starter</artifactId>
        </dependency>
        <dependency>
            <groupId>org.projectlombok</groupId>
            <artifactId>lombok</artifactId>
            <optional>true</optional>
        </dependency>
        <dependency>
            <groupId>com.alibaba</groupId>
            <artifactId>easyexcel</artifactId>
        </dependency>
        <dependency>
            <groupId>com.zhq</groupId>
            <artifactId>taskforge-common</artifactId>
        </dependency>
    </dependencies>
    <build>
        <plugins>
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-compiler-plugin</artifactId>
            </plugin>
        </plugins>
    </build>
</project>
```

### 0.5 admin 依赖 + MapperScan

`taskforge-admin/pom.xml` 增加：

```xml
        <dependency>
            <groupId>com.zhq</groupId>
            <artifactId>taskforge-materials</artifactId>
        </dependency>
```

`TaskForgeApplication`：

```java
@MapperScan({
        "com.zhq.taskforge.system.mapper",
        "com.zhq.taskforge.project.mapper",
        "com.zhq.taskforge.workflow.mapper",
        "com.zhq.taskforge.quartz.mapper",
        "com.zhq.taskforge.generator.mapper",
        "com.zhq.taskforge.materials.mapper"
})
```

**验证**：`mvn clean install -DskipTests` 能过（空模块也行）。

---

## R1 物料主数据 CRUD + 导入导出

### 1.1 实体 `Materials.java`

路径：`taskforge-materials/src/main/java/com/zhq/taskforge/materials/domain/Materials.java`

```java
package com.zhq.taskforge.materials.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

import lombok.Data;

/**
 * 物料明细，表 pmhub_materials。
 * <p>
 * baseStorehouseCount：表注释为「期初库存」；Sprint R 报废审批通过时按该字段扣减（当当前库存用）。
 */
@Data
@TableName("pmhub_materials")
public class Materials {

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    /** 流水编号；与 materialsTypeId 联合唯一 */
    private Integer code;

    private String materialsName;

    private String projectId;

    /** 物料类别 id，表 NOT NULL */
    private String materialsTypeId;

    private String norms;

    private String model;

    private String unit;

    private BigDecimal unitPrice;

    private String color;

    private String weight;

    private Integer qualityGuaranteePeriod;

    /** 是否有批号 */
    private Integer lotNumber;

    /**
     * 库存数量（当当前可扣库存用）。
     * 报废通过：本字段 -= scrapQty；不足则拒绝扣减。
     */
    private BigDecimal baseStorehouseCount;

    private String remarks;

    private String partCode;

    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    /** 0 未删 / 1 已删（表字段，不用全局 @TableLogic，软删手写） */
    private Integer deleted;
}
```

### 1.2 Excel VO / 查询 VO

```java
package com.zhq.taskforge.materials.domain.vo;

import java.math.BigDecimal;

import com.alibaba.excel.annotation.ExcelProperty;

import lombok.Data;

@Data
public class MaterialsExcelVO {
    @ExcelProperty("编码")
    private Integer code;
    @ExcelProperty("物料名称")
    private String materialsName;
    @ExcelProperty("类别ID")
    private String materialsTypeId;
    @ExcelProperty("规格")
    private String norms;
    @ExcelProperty("型号")
    private String model;
    @ExcelProperty("单位")
    private String unit;
    @ExcelProperty("单价")
    private BigDecimal unitPrice;
    @ExcelProperty("库存")
    private BigDecimal baseStorehouseCount;
    @ExcelProperty("零件编码")
    private String partCode;
    @ExcelProperty("备注")
    private String remarks;
}
```

```java
package com.zhq.taskforge.materials.domain.vo;

import lombok.Data;

@Data
public class MaterialsQueryVO {
    private Long pageNum = 1L;
    private Long pageSize = 10L;
    private String materialsName;
    private Integer code;
}
```

### 1.3 Mapper

```java
package com.zhq.taskforge.materials.mapper;

import org.apache.ibatis.annotations.Mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhq.taskforge.materials.domain.Materials;

@Mapper
public interface MaterialsMapper extends BaseMapper<Materials> {
}
```

### 1.4 Service

```java
package com.zhq.taskforge.materials.service;

import java.util.List;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.materials.domain.Materials;
import com.zhq.taskforge.materials.domain.vo.MaterialsExcelVO;
import com.zhq.taskforge.materials.domain.vo.MaterialsQueryVO;

public interface IMaterialsService {
    Page<Materials> list(MaterialsQueryVO query);

    Materials detail(String id);

    void add(Materials materials);

    void edit(Materials materials);

    void remove(List<String> ids);

    List<MaterialsExcelVO> exportList(MaterialsQueryVO query);

    String importData(List<MaterialsExcelVO> rows, String operName);

    /** 审批中禁止改库存时给 scrap 模块调用 */
    boolean hasApprovingScrap(String materialId);
}
```

`hasApprovingScrap`：R1 可先 `return false`；R3 再注入报废查询，或把「审批中禁改库存」放到 scrap Service / Controller 侧校验。为避免 materials→workflow 依赖，**推荐**：`edit` 里不查报废；由 `MaterialsScrapService` 提供 `assertNotApproving(materialId)`，在 **admin 的 edit 接口**里先调它再调 materials.edit。更干净的做法见下面 Controller。

`MaterialsServiceImpl` 核心逻辑：

```java
package com.zhq.taskforge.materials.service.impl;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.common.exception.ServiceException;
import com.zhq.taskforge.common.utils.SecurityUtils;
import com.zhq.taskforge.materials.domain.Materials;
import com.zhq.taskforge.materials.domain.vo.MaterialsExcelVO;
import com.zhq.taskforge.materials.domain.vo.MaterialsQueryVO;
import com.zhq.taskforge.materials.mapper.MaterialsMapper;
import com.zhq.taskforge.materials.service.IMaterialsService;

@Service
public class MaterialsServiceImpl implements IMaterialsService {

    @Autowired
    private MaterialsMapper materialsMapper;

    @Override
    public Page<Materials> list(MaterialsQueryVO query) {
        long pageNum = query.getPageNum() == null ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() == null ? 10L : query.getPageSize();
        LambdaQueryWrapper<Materials> qw = new LambdaQueryWrapper<Materials>()
                .eq(Materials::getDeleted, 0)
                .like(StringUtils.hasText(query.getMaterialsName()), Materials::getMaterialsName, query.getMaterialsName())
                .eq(query.getCode() != null, Materials::getCode, query.getCode())
                .orderByDesc(Materials::getCreateTime);
        return materialsMapper.selectPage(new Page<>(pageNum, pageSize), qw);
    }

    @Override
    public Materials detail(String id) {
        Materials m = materialsMapper.selectById(id);
        if (m == null || Integer.valueOf(1).equals(m.getDeleted())) {
            throw new ServiceException("物料不存在");
        }
        return m;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void add(Materials materials) {
        validateRequired(materials);
        assertCodeUnique(materials.getCode(), materials.getMaterialsTypeId(), null);
        LocalDateTime now = LocalDateTime.now();
        String user = SecurityUtils.getUsername();
        materials.setId(null);
        materials.setDeleted(0);
        if (materials.getBaseStorehouseCount() == null) {
            materials.setBaseStorehouseCount(BigDecimal.ZERO);
        }
        if (materials.getUnitPrice() == null) {
            materials.setUnitPrice(BigDecimal.ZERO);
        }
        materials.setCreateBy(user);
        materials.setCreateTime(now);
        materials.setUpdateBy(user);
        materials.setUpdateTime(now);
        materialsMapper.insert(materials);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void edit(Materials materials) {
        if (!StringUtils.hasText(materials.getId())) {
            throw new ServiceException("物料ID不能为空");
        }
        Materials db = detail(materials.getId());
        validateRequired(materials);
        assertCodeUnique(materials.getCode(), materials.getMaterialsTypeId(), materials.getId());
        materials.setDeleted(db.getDeleted());
        materials.setCreateBy(db.getCreateBy());
        materials.setCreateTime(db.getCreateTime());
        materials.setUpdateBy(SecurityUtils.getUsername());
        materials.setUpdateTime(LocalDateTime.now());
        materialsMapper.updateById(materials);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的物料");
        }
        LocalDateTime now = LocalDateTime.now();
        String user = SecurityUtils.getUsername();
        for (String id : ids) {
            Materials patch = new Materials();
            patch.setId(id);
            patch.setDeleted(1);
            patch.setUpdateBy(user);
            patch.setUpdateTime(now);
            materialsMapper.updateById(patch);
        }
    }

    @Override
    public List<MaterialsExcelVO> exportList(MaterialsQueryVO query) {
        query.setPageNum(1L);
        query.setPageSize(10000L);
        List<Materials> list = list(query).getRecords();
        List<MaterialsExcelVO> rows = new ArrayList<>();
        for (Materials m : list) {
            MaterialsExcelVO vo = new MaterialsExcelVO();
            vo.setCode(m.getCode());
            vo.setMaterialsName(m.getMaterialsName());
            vo.setMaterialsTypeId(m.getMaterialsTypeId());
            vo.setNorms(m.getNorms());
            vo.setModel(m.getModel());
            vo.setUnit(m.getUnit());
            vo.setUnitPrice(m.getUnitPrice());
            vo.setBaseStorehouseCount(m.getBaseStorehouseCount());
            vo.setPartCode(m.getPartCode());
            vo.setRemarks(m.getRemarks());
            rows.add(vo);
        }
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String importData(List<MaterialsExcelVO> rows, String operName) {
        if (rows == null || rows.isEmpty()) {
            throw new ServiceException("导入数据为空");
        }
        int success = 0;
        StringBuilder msg = new StringBuilder();
        for (MaterialsExcelVO row : rows) {
            if (row.getCode() == null || !StringUtils.hasText(row.getMaterialsTypeId())) {
                throw new ServiceException("编码和类别ID不能为空");
            }
            Materials exists = materialsMapper.selectOne(new LambdaQueryWrapper<Materials>()
                    .eq(Materials::getCode, row.getCode())
                    .eq(Materials::getMaterialsTypeId, row.getMaterialsTypeId())
                    .eq(Materials::getDeleted, 0)
                    .last("limit 1"));
            if (exists == null) {
                Materials m = new Materials();
                m.setCode(row.getCode());
                m.setMaterialsName(StringUtils.hasText(row.getMaterialsName()) ? row.getMaterialsName() : ("物料" + row.getCode()));
                m.setMaterialsTypeId(row.getMaterialsTypeId());
                m.setNorms(row.getNorms());
                m.setModel(row.getModel());
                m.setUnit(row.getUnit());
                m.setUnitPrice(row.getUnitPrice() == null ? BigDecimal.ZERO : row.getUnitPrice());
                m.setBaseStorehouseCount(row.getBaseStorehouseCount() == null ? BigDecimal.ZERO : row.getBaseStorehouseCount());
                m.setPartCode(row.getPartCode());
                m.setRemarks(row.getRemarks());
                add(m);
                success++;
                msg.append("<br/>").append(success).append("、编码 ").append(row.getCode()).append(" 导入成功");
            } else {
                // 计划：编码重复则更新名称和规格
                Materials patch = new Materials();
                patch.setId(exists.getId());
                if (StringUtils.hasText(row.getMaterialsName())) {
                    patch.setMaterialsName(row.getMaterialsName());
                }
                if (StringUtils.hasText(row.getNorms())) {
                    patch.setNorms(row.getNorms());
                }
                patch.setUpdateBy(operName);
                patch.setUpdateTime(LocalDateTime.now());
                materialsMapper.updateById(patch);
                success++;
                msg.append("<br/>").append(success).append("、编码 ").append(row.getCode()).append(" 已更新名称/规格");
            }
        }
        return "全部成功，共 " + success + " 条" + msg;
    }

    @Override
    public boolean hasApprovingScrap(String materialId) {
        // 避免 materials 依赖 workflow：固定 false；禁改库存在 ScrapService 校验后由 Controller 拦截
        return false;
    }

    private void validateRequired(Materials m) {
        if (m == null) {
            throw new ServiceException("参数不能为空");
        }
        if (!StringUtils.hasText(m.getMaterialsName())) {
            throw new ServiceException("物料名称不能为空");
        }
        if (!StringUtils.hasText(m.getMaterialsTypeId())) {
            throw new ServiceException("物料类别不能为空");
        }
        if (m.getCode() == null) {
            throw new ServiceException("物料编码不能为空");
        }
    }

    private void assertCodeUnique(Integer code, String typeId, String excludeId) {
        LambdaQueryWrapper<Materials> qw = new LambdaQueryWrapper<Materials>()
                .eq(Materials::getCode, code)
                .eq(Materials::getMaterialsTypeId, typeId)
                .eq(Materials::getDeleted, 0);
        if (StringUtils.hasText(excludeId)) {
            qw.ne(Materials::getId, excludeId);
        }
        if (materialsMapper.selectCount(qw) > 0) {
            throw new ServiceException("同类别下物料编码已存在");
        }
    }
}
```

### 1.5 Controller

路径：`taskforge-admin/.../controller/materials/MaterialsController.java`

```java
package com.zhq.taskforge.web.controller.materials;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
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
import org.springframework.web.multipart.MultipartFile;

import com.alibaba.excel.EasyExcel;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.common.annotation.Log;
import com.zhq.taskforge.common.constants.PermissionConstants;
import com.zhq.taskforge.common.core.domain.R;
import com.zhq.taskforge.common.enums.BusinessType;
import com.zhq.taskforge.common.utils.SecurityUtils;
import com.zhq.taskforge.materials.domain.Materials;
import com.zhq.taskforge.materials.domain.vo.MaterialsExcelVO;
import com.zhq.taskforge.materials.domain.vo.MaterialsQueryVO;
import com.zhq.taskforge.materials.service.IMaterialsService;
import com.zhq.taskforge.workflow.service.IMaterialsScrapService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;

@RestController
@RequestMapping("/materials")
@Tag(name = "物料主数据")
public class MaterialsController {

    @Autowired
    private IMaterialsService materialsService;

    /** R3 后再注入；R1 可先注释这行和 edit 里的 assert */
    @Autowired(required = false)
    private IMaterialsScrapService materialsScrapService;

    @PostMapping("/list")
    @Operation(summary = "分页列表")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.MATERIALS_LIST + "')")
    public R<Page<Materials>> list(@RequestBody MaterialsQueryVO query) {
        return R.ok(materialsService.list(query));
    }

    @GetMapping("/{id}")
    @Operation(summary = "详情")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.MATERIALS_LIST + "')")
    public R<Materials> detail(@PathVariable String id) {
        return R.ok(materialsService.detail(id));
    }

    @PostMapping
    @Operation(summary = "新增")
    @Log(title = "物料", businessType = BusinessType.INSERT)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.MATERIALS_ADD + "')")
    public R<Void> add(@RequestBody Materials materials) {
        materialsService.add(materials);
        return R.ok();
    }

    @PutMapping
    @Operation(summary = "修改")
    @Log(title = "物料", businessType = BusinessType.UPDATE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.MATERIALS_EDIT + "')")
    public R<Void> edit(@RequestBody Materials materials) {
        if (materialsScrapService != null) {
            materialsScrapService.assertCanEditStock(materials.getId());
        }
        materialsService.edit(materials);
        return R.ok();
    }

    @DeleteMapping("/{ids}")
    @Operation(summary = "软删")
    @Log(title = "物料", businessType = BusinessType.DELETE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.MATERIALS_REMOVE + "')")
    public R<Void> remove(@PathVariable List<String> ids) {
        materialsService.remove(ids);
        return R.ok();
    }

    @GetMapping("/export")
    @Operation(summary = "导出")
    @Log(title = "物料", businessType = BusinessType.EXPORT)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.MATERIALS_EXPORT + "')")
    public void export(MaterialsQueryVO query, HttpServletResponse response) throws Exception {
        List<MaterialsExcelVO> rows = materialsService.exportList(query);
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("utf-8");
        String fileName = URLEncoder.encode("物料数据", StandardCharsets.UTF_8).replace("+", "%20");
        response.setHeader("Content-Disposition", "attachment;filename*=utf-8''" + fileName + ".xlsx");
        EasyExcel.write(response.getOutputStream(), MaterialsExcelVO.class).sheet("物料").doWrite(rows);
    }

    @PostMapping("/import")
    @Operation(summary = "导入（同类别编码存在则更新名称/规格）")
    @Log(title = "物料", businessType = BusinessType.IMPORT)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.MATERIALS_IMPORT + "')")
    public R<String> importData(@RequestParam("file") MultipartFile file) throws Exception {
        List<MaterialsExcelVO> rows = EasyExcel.read(file.getInputStream())
                .head(MaterialsExcelVO.class).sheet().doReadSync();
        return R.ok(materialsService.importData(rows, SecurityUtils.getUsername()));
    }
}
```

> R1 阶段若还没有 `IMaterialsScrapService`，先不要 `@Autowired` 它，edit 里去掉 assert；R3 再加回来。

**验证**：

```text
POST /materials  body: {
  "code": 1001,
  "materialsName": "螺丝M3",
  "materialsTypeId": "type-demo-001",
  "unitPrice": 0.5,
  "baseStorehouseCount": 100
}
POST /materials/list  → 能查到
GET /materials/export → xlsx
把 xlsx 改名称再 POST /materials/import → 提示已更新名称/规格
```

---

## R2 审批配置

### 2.1 领域模型（workflow 包，对齐 pmhub）

```java
package com.zhq.taskforge.workflow.domain;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

import lombok.Data;

@Data
@TableName("pmhub_materials_approval_set")
public class MaterialsApprovalSet {

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    /** 业务类型：物料报废固定 materials_scrap */
    private String type;

    private String approved;

    @TableField(value = "definition_id", updateStrategy = FieldStrategy.IGNORED)
    private String definitionId;

    @TableField(value = "deployment_id", updateStrategy = FieldStrategy.IGNORED)
    private String deploymentId;

    private String createdBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdTime;

    private String updatedBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updatedTime;

    /** 物料 id */
    private String extraId;
}
```

```java
package com.zhq.taskforge.workflow.domain.dto;

import lombok.Data;

@Data
public class MaterialsApprovalSetDTO {
    /** 物料 id */
    private String materialsId;
    /** Flowable processDefinitionKey，如 task_approve 或 materials_scrap */
    private String processDefinitionKey;
}
```

```java
package com.zhq.taskforge.workflow.domain.vo;

import lombok.Data;

@Data
public class MaterialsApprovalSetVO {
    private String materialsId;
    private String type;
    private String definitionId;
    private String deploymentId;
    private String processDefinitionKey;
}
```

### 2.2 Mapper / Service

```java
package com.zhq.taskforge.workflow.mapper;

import org.apache.ibatis.annotations.Mapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhq.taskforge.workflow.domain.MaterialsApprovalSet;

@Mapper
public interface MaterialsApprovalSetMapper extends BaseMapper<MaterialsApprovalSet> {
}
```

```java
package com.zhq.taskforge.workflow.service;

import com.zhq.taskforge.workflow.domain.dto.MaterialsApprovalSetDTO;
import com.zhq.taskforge.workflow.domain.vo.MaterialsApprovalSetVO;

public interface IMaterialsApprovalSetService {
    void save(MaterialsApprovalSetDTO dto);

    MaterialsApprovalSetVO getByMaterialsId(String materialsId);
}
```

实现要点：

```java
@Service
public class MaterialsApprovalSetServiceImpl implements IMaterialsApprovalSetService {

    public static final String TYPE_MATERIALS_SCRAP = "materials_scrap";

    @Autowired private MaterialsApprovalSetMapper mapper;
    @Autowired private RepositoryService repositoryService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void save(MaterialsApprovalSetDTO dto) {
        if (dto == null || !StringUtils.hasText(dto.getMaterialsId())
                || !StringUtils.hasText(dto.getProcessDefinitionKey())) {
            throw new ServiceException("物料ID与流程Key不能为空");
        }
        ProcessDefinition def = repositoryService.createProcessDefinitionQuery()
                .processDefinitionKey(dto.getProcessDefinitionKey())
                .latestVersion()
                .singleResult();
        if (def == null) {
            throw new ServiceException("流程定义不存在，请先部署 key=" + dto.getProcessDefinitionKey());
        }
        if (def.isSuspended()) {
            throw new ServiceException("流程已挂起，不能配置");
        }

        MaterialsApprovalSet old = mapper.selectOne(new LambdaQueryWrapper<MaterialsApprovalSet>()
                .eq(MaterialsApprovalSet::getType, TYPE_MATERIALS_SCRAP)
                .eq(MaterialsApprovalSet::getExtraId, dto.getMaterialsId())
                .last("limit 1"));
        LocalDateTime now = LocalDateTime.now();
        String user = SecurityUtils.getUsername();
        if (old == null) {
            MaterialsApprovalSet row = new MaterialsApprovalSet();
            row.setType(TYPE_MATERIALS_SCRAP);
            row.setExtraId(dto.getMaterialsId());
            row.setDefinitionId(def.getId());
            row.setDeploymentId(def.getDeploymentId());
            row.setApproved("1");
            row.setCreatedBy(user);
            row.setCreatedTime(now);
            row.setUpdatedBy(user);
            row.setUpdatedTime(now);
            mapper.insert(row);
        } else {
            old.setDefinitionId(def.getId());
            old.setDeploymentId(def.getDeploymentId());
            old.setUpdatedBy(user);
            old.setUpdatedTime(now);
            mapper.updateById(old);
        }
    }

    @Override
    public MaterialsApprovalSetVO getByMaterialsId(String materialsId) {
        MaterialsApprovalSet row = mapper.selectOne(new LambdaQueryWrapper<MaterialsApprovalSet>()
                .eq(MaterialsApprovalSet::getType, TYPE_MATERIALS_SCRAP)
                .eq(MaterialsApprovalSet::getExtraId, materialsId)
                .last("limit 1"));
        if (row == null) {
            return null;
        }
        MaterialsApprovalSetVO vo = new MaterialsApprovalSetVO();
        vo.setMaterialsId(materialsId);
        vo.setType(row.getType());
        vo.setDefinitionId(row.getDefinitionId());
        vo.setDeploymentId(row.getDeploymentId());
        ProcessDefinition def = repositoryService.createProcessDefinitionQuery()
                .processDefinitionId(row.getDefinitionId())
                .singleResult();
        if (def != null) {
            vo.setProcessDefinitionKey(def.getKey());
        }
        return vo;
    }
}
```

### 2.3 Controller

```java
@RestController
@RequestMapping("/materials/approvalSet")
@Tag(name = "物料审批配置")
public class MaterialsApprovalSetController {

    @Autowired
    private IMaterialsApprovalSetService service;

    @PostMapping
    @Operation(summary = "保存/覆盖物料报废审批流配置")
    @Log(title = "物料审批配置", businessType = BusinessType.UPDATE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.MATERIALS_APPROVAL_SET + "')")
    public R<Void> save(@RequestBody MaterialsApprovalSetDTO dto) {
        service.save(dto);
        return R.ok();
    }

    @GetMapping("/{materialsId}")
    @Operation(summary = "查询配置")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.MATERIALS_APPROVAL_SET + "')")
    public R<MaterialsApprovalSetVO> get(@PathVariable String materialsId) {
        return R.ok(service.getByMaterialsId(materialsId));
    }
}
```

**验证**：先 `POST /workflow/process/deployBuiltin`（或部署任意 key），再：

```text
POST /materials/approvalSet
{ "materialsId":"<上一步物料id>", "processDefinitionKey":"task_approve" }
→ 成功；再调一次应覆盖 definition_id
传不存在的 key → 「流程定义不存在」
```

---

## R3 发起报废审批

### 3.1 实体 / BO / Mapper

```java
package com.zhq.taskforge.workflow.domain;

// 字段对齐建表 SQL：scrapQty / reason / remark + pmhub 原有字段
@Data
@TableName("pmhub_materials_scrapped_process")
public class WfMaterialsScrappedProcess {
    @TableId(type = IdType.ASSIGN_UUID)
    private String id;
    private String approved; // 0/1/2/3
    private String materialId;
    @TableField(value = "instance_id", updateStrategy = FieldStrategy.IGNORED)
    private String instanceId;
    @TableField(value = "deployment_id", updateStrategy = FieldStrategy.IGNORED)
    private String deploymentId;
    @TableField(value = "definition_id", updateStrategy = FieldStrategy.IGNORED)
    private String definitionId;
    @TableField(value = "task_id", updateStrategy = FieldStrategy.IGNORED)
    private String taskId;
    private BigDecimal scrapQty;
    private String reason;
    private String remark;
    private String type;
    private String url;
    private String createdBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdTime;
    private String updatedBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updatedTime;
}
```

```java
@Data
public class MaterialsScrapStartBo {
    private String materialsId;
    private BigDecimal quantity;
    private String reason;
    /** 审批人用户 id 字符串（复用 task_approve 的 approver 变量） */
    private String approver;
}
```

```java
@Mapper
public interface WfMaterialsScrappedProcessMapper extends BaseMapper<WfMaterialsScrappedProcess> {

    /** 库存足够才扣；返回影响行数 0 表示不足或不存在 */
    @Update("""
            UPDATE pmhub_materials
               SET base_storehouse_count = base_storehouse_count - #{qty},
                   update_by = #{updateBy},
                   update_time = NOW()
             WHERE id = #{id}
               AND deleted = 0
               AND base_storehouse_count >= #{qty}
            """)
    int decreaseStock(@Param("id") String id,
                      @Param("qty") BigDecimal qty,
                      @Param("updateBy") String updateBy);
}
```

### 3.2 `IMaterialsScrapService`

```java
public interface IMaterialsScrapService {
    String start(MaterialsScrapStartBo bo);

    /** 有审批中报废时，禁止改库存相关字段（edit 入口调用） */
    void assertCanEditStock(String materialsId);
}
```

`MaterialsScrapServiceImpl` 要点：

```java
@Service
public class MaterialsScrapServiceImpl implements IMaterialsScrapService {

    public static final String APPROVED_ING = "0";
    public static final String APPROVED_PASS = "1";
    public static final String APPROVED_REJECT = "2";
    public static final String APPROVED_ERROR = "3";

    @Autowired private MaterialsApprovalSetMapper approvalSetMapper;
    @Autowired private WfMaterialsScrappedProcessMapper scrapMapper;
    @Autowired private IMaterialsService materialsService; // workflow 依赖 materials：仅此方向
    @Autowired private IWfProcessService wfProcessService;
    @Autowired private RepositoryService repositoryService;

    @Override
    public void assertCanEditStock(String materialsId) {
        if (!StringUtils.hasText(materialsId)) {
            return;
        }
        Long cnt = scrapMapper.selectCount(new LambdaQueryWrapper<WfMaterialsScrappedProcess>()
                .eq(WfMaterialsScrappedProcess::getMaterialId, materialsId)
                .eq(WfMaterialsScrappedProcess::getApproved, APPROVED_ING));
        if (cnt != null && cnt > 0) {
            throw new ServiceException("该物料有进行中的报废审批，禁止修改库存相关信息");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String start(MaterialsScrapStartBo bo) {
        if (bo == null || !StringUtils.hasText(bo.getMaterialsId())) {
            throw new ServiceException("物料ID不能为空");
        }
        if (bo.getQuantity() == null || bo.getQuantity().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("报废数量必须大于0");
        }
        Materials m = materialsService.detail(bo.getMaterialsId());
        if (m.getBaseStorehouseCount() == null
                || m.getBaseStorehouseCount().compareTo(bo.getQuantity()) < 0) {
            throw new ServiceException("库存不足，无法发起报废");
        }

        MaterialsApprovalSet set = approvalSetMapper.selectOne(new LambdaQueryWrapper<MaterialsApprovalSet>()
                .eq(MaterialsApprovalSet::getType, MaterialsApprovalSetServiceImpl.TYPE_MATERIALS_SCRAP)
                .eq(MaterialsApprovalSet::getExtraId, bo.getMaterialsId())
                .last("limit 1"));
        if (set == null || !StringUtils.hasText(set.getDefinitionId())) {
            throw new ServiceException("未配置审批流程");
        }

        Long pending = scrapMapper.selectCount(new LambdaQueryWrapper<WfMaterialsScrappedProcess>()
                .eq(WfMaterialsScrappedProcess::getMaterialId, bo.getMaterialsId())
                .eq(WfMaterialsScrappedProcess::getApproved, APPROVED_ING));
        if (pending != null && pending > 0) {
            throw new ServiceException("已有未结束的报废审批，请勿重复发起");
        }

        ProcessDefinition def = repositoryService.createProcessDefinitionQuery()
                .processDefinitionId(set.getDefinitionId())
                .singleResult();
        if (def == null) {
            throw new ServiceException("配置的流程定义已不存在，请重新保存审批配置");
        }

        Map<String, Object> vars = new HashMap<>();
        vars.put("approver", StringUtils.hasText(bo.getApprover())
                ? bo.getApprover() : String.valueOf(SecurityUtils.getUserId()));
        vars.put("materialId", m.getId());
        vars.put("scrapQty", bo.getQuantity());
        vars.put("scrapReason", bo.getReason());

        WfStartProcessBo startBo = new WfStartProcessBo();
        startBo.setProcessKey(def.getKey());
        startBo.setBusinessKey(m.getId());
        startBo.setVariables(vars);
        String instanceId = wfProcessService.startProcess(startBo);

        LocalDateTime now = LocalDateTime.now();
        String user = SecurityUtils.getUsername();
        WfMaterialsScrappedProcess row = new WfMaterialsScrappedProcess();
        row.setApproved(APPROVED_ING);
        row.setMaterialId(m.getId());
        row.setInstanceId(instanceId);
        row.setDefinitionId(def.getId());
        row.setDeploymentId(def.getDeploymentId());
        row.setScrapQty(bo.getQuantity());
        row.setReason(bo.getReason());
        row.setType(MaterialsApprovalSetServiceImpl.TYPE_MATERIALS_SCRAP);
        row.setRemark(now + " " + user + " 发起报废审批，数量=" + bo.getQuantity());
        row.setCreatedBy(user);
        row.setCreatedTime(now);
        row.setUpdatedBy(user);
        row.setUpdatedTime(now);
        scrapMapper.insert(row);
        return instanceId;
    }
}
```

> **依赖方向**：`taskforge-workflow/pom.xml` 增加对 `taskforge-materials` 的依赖（仅 scrap/approval 回写库存需要查物料）。`materials` 仍不依赖 `workflow`。

### 3.3 Controller

```java
@RestController
@RequestMapping("/materials/scrap")
@Tag(name = "物料报废")
public class MaterialsScrapController {

    @Autowired
    private IMaterialsScrapService scrapService;

    @PostMapping("/start")
    @Operation(summary = "发起报废审批")
    @Log(title = "物料报废", businessType = BusinessType.INSERT)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.MATERIALS_SCRAP_START + "')")
    public R<String> start(@RequestBody MaterialsScrapStartBo bo) {
        return R.ok(scrapService.start(bo));
    }
}
```

**验证**：

```text
无配置发起 → 「未配置审批流程」
配置后 start → 返回 instanceId；GET /workflow/process/todoList 能看到
再次 start → 「已有未结束的报废审批」
PUT 改该物料库存相关 → 「禁止修改…」（若接了 assertCanEditStock）
```

---

## R4 流程结束回写库存

改 `WfBizStatusSync`：先处理报废关联，再处理任务/项目。

```java
@Component
public class WfBizStatusSync {

    public static final String APPROVED_PASS = "1";
    public static final String APPROVED_REJECT = "2";

    @Autowired private WfTaskProcessMapper wfTaskProcessMapper;
    @Autowired private WfMaterialsScrappedProcessMapper scrapMapper;

    public void onApproved(String processInstanceId) {
        if (finishScrap(processInstanceId, true)) {
            return;
        }
        WfTaskProcess process = finishTaskProcess(processInstanceId, APPROVED_PASS);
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
        if (finishScrap(processInstanceId, false)) {
            return;
        }
        WfTaskProcess process = finishTaskProcess(processInstanceId, APPROVED_REJECT);
        if (process != null && WfProcessServiceImpl.TYPE_TASK.equals(process.getType())) {
            wfTaskProcessMapper.updateTaskStatus(process.getExtraId(), ProjectTaskStatusEnum.NO_STARTED.getStatus());
        }
    }

    /**
     * @return true 表示本实例是物料报废，已处理完
     */
    private boolean finishScrap(String processInstanceId, boolean pass) {
        WfMaterialsScrappedProcess scrap = scrapMapper.selectOne(new LambdaQueryWrapper<WfMaterialsScrappedProcess>()
                .eq(WfMaterialsScrappedProcess::getInstanceId, processInstanceId)
                .last("limit 1"));
        if (scrap == null) {
            return false;
        }
        LocalDateTime now = LocalDateTime.now();
        String user = String.valueOf(SecurityUtils.getUserId());
        if (pass) {
            int rows = scrapMapper.decreaseStock(scrap.getMaterialId(), scrap.getScrapQty(),
                    SecurityUtils.getUsername());
            if (rows == 0) {
                scrap.setApproved(MaterialsScrapServiceImpl.APPROVED_ERROR);
                scrap.setRemark(appendRemark(scrap.getRemark(), now + " 通过失败：库存不足，未扣减"));
                scrap.setInstanceId(null);
                scrap.setUpdatedBy(user);
                scrap.setUpdatedTime(now);
                scrapMapper.updateById(scrap);
                throw new ServiceException("报废通过但库存不足，已标记异常且未扣减");
            }
            scrap.setApproved(MaterialsScrapServiceImpl.APPROVED_PASS);
            scrap.setRemark(appendRemark(scrap.getRemark(), now + " 审批通过，扣减库存 " + scrap.getScrapQty()));
        } else {
            scrap.setApproved(MaterialsScrapServiceImpl.APPROVED_REJECT);
            scrap.setRemark(appendRemark(scrap.getRemark(), now + " 审批驳回，库存不变"));
        }
        scrap.setInstanceId(null);
        scrap.setUpdatedBy(user);
        scrap.setUpdatedTime(now);
        scrapMapper.updateById(scrap);
        return true;
    }

    private WfTaskProcess finishTaskProcess(String processInstanceId, String approved) {
        // … 保持原来的 finish 逻辑 …
    }

    private static String appendRemark(String old, String line) {
        if (old == null || old.isBlank()) {
            return line;
        }
        return old + "\n" + line;
    }
}
```

把原来的 `finish(...)` 改名为 `finishTaskProcess`，内容不变。

**验证**：

```text
1. 库存 100，发起报废 10，approver=自己
2. complete 提交节点 + 审批节点（或按你现有 todo complete）
3. 查物料库存 → 90；报废行 approved=1，instance_id 空
4. 再测驳回路径：库存不变，approved=2
5. 故意把库存改成小于报废数后 complete → approved=3 且抛错回滚 complete（因 isFailOnException=true）
```

---

## R5 操作说明

本指南已把发起/通过/驳回/异常都追加进 `pmhub_materials_scrapped_process.remark`，**不再单独建日志表、不发企微**，满足计划 R5「写在报废关联的备注字段」。

若以后要列表展示，可加：

```text
GET /materials/scrap/list?materialsId=
```

本 Sprint 可不做。

---

## 冒烟清单（整包）

```powershell
mvn clean install -DskipTests
mvn -pl taskforge-admin spring-boot:run
```

| # | 动作 | 期望 |
|---|------|------|
| 1 | 新增物料库存 100 | 200 |
| 2 | 导出再导入改名称 | 更新名称/规格 |
| 3 | 未配置就 scrap/start | 未配置审批流程 |
| 4 | approvalSet 绑 `task_approve` | 200 |
| 5 | scrap/start 数量 10 | 待办可见 |
| 6 | 重复 start | 拒绝 |
| 7 | complete 通过 | 库存 90，approved=1 |
| 8 | 驳回另一单 | 库存不变，approved=2 |

---

## 和计划的小差异（写进注释即可）

1. 库存字段用 `base_storehouse_count`（表无单独「当前库存」列）。  
2. 编码唯一 = **同 `materials_type_id` 下**唯一。  
3. 报废表本库原先没有 → R0 建表。  
4. 审批配置复用 `pmhub_materials_approval_set`，`type=materials_scrap`。  
5. 模块依赖：`admin → materials + workflow`，`workflow → materials`（仅 scrap 回写），`materials` 不依赖 `workflow`。

---

## 下一步

后端 R 验收后，前端见 [frontend/12-sprint-materials.md](../frontend/12-sprint-materials.md)。  
写代码时建议一次只做 R1，过验证再 R2。
