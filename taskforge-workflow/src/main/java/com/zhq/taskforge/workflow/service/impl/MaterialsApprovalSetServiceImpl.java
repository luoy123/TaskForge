package com.zhq.taskforge.workflow.service.impl;

import java.time.LocalDateTime;

import org.flowable.engine.RepositoryService;
import org.flowable.engine.repository.ProcessDefinition;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhq.taskforge.common.exception.ServiceException;
import com.zhq.taskforge.common.utils.SecurityUtils;
import com.zhq.taskforge.workflow.domain.MaterialsApprovalSet;
import com.zhq.taskforge.workflow.domain.dto.MaterialsApprovalSetDTO;
import com.zhq.taskforge.workflow.domain.vo.MaterialsApprovalSetVO;
import com.zhq.taskforge.workflow.mapper.MaterialsApprovalSetMapper;
import com.zhq.taskforge.workflow.service.IMaterialsApprovalSetService;

@Service
public class MaterialsApprovalSetServiceImpl implements IMaterialsApprovalSetService {

    public static final String TYPE_MATERIALS_SCRAP = "materials_scrap";

    @Autowired
    private MaterialsApprovalSetMapper mapper;

    @Autowired
    private RepositoryService repositoryService;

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
