package com.zhq.taskforge.project.service;

import java.util.List;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.project.domain.TaskType;

public interface ITaskTypeService {

    Page<TaskType> list(Long pageNum, Long pageSize, String typeName);

    List<TaskType> listAll();

    void add(TaskType type);

    void edit(TaskType type);

    /** 有任务引用则拒绝 */
    void delete(List<String> ids);
}
