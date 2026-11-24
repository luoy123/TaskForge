package com.zhq.taskforge.project.mapper;

import org.apache.ibatis.annotations.Mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhq.taskforge.project.domain.TaskType;

@Mapper
public interface TaskTypeMapper extends BaseMapper<TaskType> {
}
