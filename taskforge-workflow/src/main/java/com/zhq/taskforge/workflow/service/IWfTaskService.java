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
