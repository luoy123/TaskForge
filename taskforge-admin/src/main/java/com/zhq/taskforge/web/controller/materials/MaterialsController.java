package com.zhq.taskforge.web.controller.materials;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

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
        if (materialsScrapService != null && materials != null && materials.getId() != null) {
            Materials db = materialsService.detail(materials.getId());
            if (stockChanged(db.getBaseStorehouseCount(), materials.getBaseStorehouseCount())) {
                materialsScrapService.assertCanEditStock(materials.getId());
            }
        }
        materialsService.edit(materials);
        return R.ok();
    }

    @DeleteMapping("/{ids}")
    @Operation(summary = "软删")
    @Log(title = "物料", businessType = BusinessType.DELETE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.MATERIALS_REMOVE
            + "', 'materials:materials:delete')")
    public R<Void> remove(@PathVariable List<String> ids) {
        if (materialsScrapService != null && ids != null) {
            for (String id : ids) {
                materialsScrapService.assertCanEditStock(id);
            }
        }
        materialsService.remove(ids);
        return R.ok();
    }

    private static boolean stockChanged(BigDecimal oldVal, BigDecimal newVal) {
        if (Objects.equals(oldVal, newVal)) {
            return false;
        }
        if (oldVal == null || newVal == null) {
            return true;
        }
        return oldVal.compareTo(newVal) != 0;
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
