package com.zhq.taskforge.workflow.service;

import java.util.List;

import org.flowable.bpmn.model.BpmnModel;

import com.zhq.taskforge.workflow.domain.WfDeployForm;

public interface IWfDeployFormService {


    /** 保存部署的表单 */
    //扫描开始节点以及任务节点的formKey,将表单的内容写入到pmhub_wf_deploy_form中，没有formKey的则进行跳过
    void saveDeployForms(String deployId,BpmnModel model);

    //查询同一个部署Id下的所有表单
    List<WfDeployForm> listByDeployId(String deployId);

    //通过id进行删除
    void deleteByDeployId(String deployId);

}
