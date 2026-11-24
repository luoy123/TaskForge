package com.zhq.taskforge.project.service.impl;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.common.exception.ServiceException;
import com.zhq.taskforge.common.utils.SecurityUtils;
import com.zhq.taskforge.project.domain.ProjectTask;
import com.zhq.taskforge.project.domain.TaskType;
import com.zhq.taskforge.project.mapper.ProjectTaskMapper;
import com.zhq.taskforge.project.mapper.TaskTypeMapper;
import com.zhq.taskforge.project.service.ITaskTypeService;

@Service
public class TaskTypeServiceImpl implements ITaskTypeService {

    @Autowired
    private TaskTypeMapper taskTypeMapper;

    @Autowired
    private ProjectTaskMapper projectTaskMapper;

    @Override
    public Page<TaskType> list(Long pageNum, Long pageSize, String typeName) {
        LambdaQueryWrapper<TaskType> qw = new LambdaQueryWrapper<TaskType>()
                .like(StringUtils.hasText(typeName), TaskType::getTypeName, typeName)
                .orderByAsc(TaskType::getSort)
                .orderByAsc(TaskType::getId);
        return taskTypeMapper.selectPage(new Page<>(pageNum, pageSize), qw);
    }

    @Override
    public List<TaskType> listAll() {
        return taskTypeMapper.selectList(new LambdaQueryWrapper<TaskType>()
                .orderByAsc(TaskType::getSort)
                .orderByAsc(TaskType::getId));
    }

    @Override
    public void add(TaskType type) {
        if (!StringUtils.hasText(type.getTypeName())) {
            throw new ServiceException("类型名称不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        type.setId(null);
        if (type.getSort() == null) {
            type.setSort(1);
        }
        type.setCreatedBy(SecurityUtils.getUsername());
        type.setCreatedTime(now);
        type.setUpdatedBy(SecurityUtils.getUsername());
        type.setUpdatedTime(now);
        taskTypeMapper.insert(type);
    }

    @Override
    public void edit(TaskType type) {
        if (!StringUtils.hasText(type.getId())) {
            throw new ServiceException("类型 id 不能为空");
        }
        if (!StringUtils.hasText(type.getTypeName())) {
            throw new ServiceException("类型名称不能为空");
        }
        TaskType old = taskTypeMapper.selectById(type.getId());
        if (old == null) {
            throw new ServiceException("任务类型不存在");
        }
        TaskType upd = new TaskType();
        upd.setId(type.getId());
        upd.setTypeName(type.getTypeName());
        if (type.getSort() != null) {
            upd.setSort(type.getSort());
        }
        upd.setUpdatedBy(SecurityUtils.getUsername());
        upd.setUpdatedTime(LocalDateTime.now());
        taskTypeMapper.updateById(upd);
    }

    @Override
    public void delete(List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的类型");
        }
        for (String id : ids) {
            long used = projectTaskMapper.selectCount(new LambdaQueryWrapper<ProjectTask>()
                    .eq(ProjectTask::getTaskTypeId, id)
                    .eq(ProjectTask::getDeleted, 0));
            if (used > 0) {
                TaskType t = taskTypeMapper.selectById(id);
                String name = t == null ? id : t.getTypeName();
                throw new ServiceException("类型「" + name + "」已被任务引用，不能删除");
            }
            taskTypeMapper.deleteById(id);
        }
    }
}
