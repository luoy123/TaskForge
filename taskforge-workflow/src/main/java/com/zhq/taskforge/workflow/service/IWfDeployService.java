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
