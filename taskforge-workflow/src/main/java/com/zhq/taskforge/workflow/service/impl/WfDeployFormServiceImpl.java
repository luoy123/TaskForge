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
    private WfFormMapper wfFormMapper;

    @Autowired
    private WfDeployFormMapper wfDeployFormMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveDeployForms(String deployId, BpmnModel model) {
        // 1. 删除该 deployId 下旧快照，防止重复
        deleteByDeployId(deployId);
        // 2. 遍历开始节点
        for (StartEvent node : model.getMainProcess().findFlowElementsOfType(StartEvent.class)) {
            insertIfBound(deployId, node, node.getFormKey());
        }
        // 3. 遍历用户任务节点
        for (UserTask node : model.getMainProcess().findFlowElementsOfType(UserTask.class)) {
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
            throw new ServiceException("节点【" + node.getName() + "】下绑定的表单[" + formKey + "]不存在");
        }
        WfDeployForm wfDeployForm = new WfDeployForm();
        wfDeployForm.setDeployId(deployId);
        wfDeployForm.setFormKey(formKey);
        wfDeployForm.setFormName(form.getFormName());
        wfDeployForm.setNodeKey(node.getId());
        wfDeployForm.setNodeName(node.getName());
        wfDeployForm.setContent(form.getContent());
        wfDeployFormMapper.insert(wfDeployForm);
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
