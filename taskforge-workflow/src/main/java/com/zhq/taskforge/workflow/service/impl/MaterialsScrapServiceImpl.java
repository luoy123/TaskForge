package com.zhq.taskforge.workflow.service.impl;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import org.flowable.engine.RepositoryService;
import org.flowable.engine.repository.ProcessDefinition;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhq.taskforge.common.exception.ServiceException;
import com.zhq.taskforge.common.utils.SecurityUtils;
import com.zhq.taskforge.materials.domain.Materials;
import com.zhq.taskforge.materials.service.IMaterialsService;
import com.zhq.taskforge.workflow.domain.MaterialsApprovalSet;
import com.zhq.taskforge.workflow.domain.WfMaterialsScrappedProcess;
import com.zhq.taskforge.workflow.domain.bo.MaterialsScrapStartBo;
import com.zhq.taskforge.workflow.domain.bo.WfStartProcessBo;
import com.zhq.taskforge.workflow.mapper.MaterialsApprovalSetMapper;
import com.zhq.taskforge.workflow.mapper.WfMaterialsScrappedProcessMapper;
import com.zhq.taskforge.workflow.service.IMaterialsScrapService;
import com.zhq.taskforge.workflow.service.IWfProcessService;

@Service
public class MaterialsScrapServiceImpl implements IMaterialsScrapService {

    public static final String APPROVED_ING = "0";
    public static final String APPROVED_PASS = "1";
    public static final String APPROVED_REJECT = "2";
    public static final String APPROVED_ERROR = "3";

    @Autowired
    private MaterialsApprovalSetMapper approvalSetMapper;

    @Autowired
    private WfMaterialsScrappedProcessMapper scrapMapper;

    @Autowired
    private IMaterialsService materialsService;

    @Autowired
    private IWfProcessService wfProcessService;

    @Autowired
    private RepositoryService repositoryService;

    @Override
    public void assertCanEditStock(String materialsId) {
        if (!StringUtils.hasText(materialsId)) {
            return;
        }
        Long cnt = scrapMapper.selectCount(new LambdaQueryWrapper<WfMaterialsScrappedProcess>()
                .eq(WfMaterialsScrappedProcess::getMaterialId, materialsId)
                .eq(WfMaterialsScrappedProcess::getApproved, APPROVED_ING));
        if (cnt != null && cnt > 0) {
            throw new ServiceException("该物料有进行中的报废审批，禁止改库存或删除");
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
                ? bo.getApprover()
                : String.valueOf(SecurityUtils.getUserId()));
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
