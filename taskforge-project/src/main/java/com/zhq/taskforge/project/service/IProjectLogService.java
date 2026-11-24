package com.zhq.taskforge.project.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.zhq.taskforge.project.domain.vo.ProjectLogReqVO;
import com.zhq.taskforge.project.domain.vo.task.TaskLogVO;

public interface IProjectLogService {

    IPage<TaskLogVO> list(ProjectLogReqVO req);
}
