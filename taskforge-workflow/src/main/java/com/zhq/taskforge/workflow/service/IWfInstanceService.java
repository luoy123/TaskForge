package com.zhq.taskforge.workflow.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.workflow.domain.vo.WfInstanceVo;

/**
 * 流程实例：我的申请 / 详情 / 取消。
 */
public interface IWfInstanceService {

    Page<WfInstanceVo> myList(Long pageNum, Long pageSize);

    /** 发起人、办理过的人、admin 才能看 */
    WfInstanceVo detail(String procInsId);

    /** 只有发起人能取消，且实例必须还在运行 */
    void cancel(String procInsId, String reason);
}
