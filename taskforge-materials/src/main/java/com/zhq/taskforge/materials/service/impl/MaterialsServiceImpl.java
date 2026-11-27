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
                .like(StringUtils.hasText(query.getMaterialsName()), Materials::getMaterialsName,
                        query.getMaterialsName())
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
                m.setMaterialsName(StringUtils.hasText(row.getMaterialsName())
                        ? row.getMaterialsName()
                        : ("物料" + row.getCode()));
                m.setMaterialsTypeId(row.getMaterialsTypeId());
                m.setNorms(row.getNorms());
                m.setModel(row.getModel());
                m.setUnit(row.getUnit());
                m.setUnitPrice(row.getUnitPrice() == null ? BigDecimal.ZERO : row.getUnitPrice());
                m.setBaseStorehouseCount(
                        row.getBaseStorehouseCount() == null ? BigDecimal.ZERO : row.getBaseStorehouseCount());
                m.setPartCode(row.getPartCode());
                m.setRemarks(row.getRemarks());
                add(m);
                success++;
                msg.append("<br/>").append(success).append("、编码 ").append(row.getCode()).append(" 导入成功");
            } else {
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

    private void validateRequired(Materials m) {
        if (m == null) {
            throw new ServiceException("参数不能为空");
        }
        if (!StringUtils.hasText(m.getMaterialsName())) {
            throw new ServiceException("物料名称不能为空");
        }
        if (!StringUtils.hasText(m.getMaterialsTypeId())) {
            throw new ServiceException("物料类别 materialsTypeId 不能为空");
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
