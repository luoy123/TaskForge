package com.zhq.taskforge.workflow.service;

import java.util.List;

import org.flowable.task.api.Task;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.workflow.domain.WfCopy;

/**
 * 流程抄送。
 */
public interface IWfCopyService {

    /** 给 userIds 每人写一条抄送记录；userIds 为空直接返回 */
    void makeCopy(Task task, List<Long> userIds);

    /** 抄送给当前用户的 */
    Page<WfCopy> myCopyList(Long pageNum, Long pageSize, String processName);
}
