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
