package com.zhq.taskforge.project.service.impl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.common.enums.LogTypeEnum;
import com.zhq.taskforge.common.exception.ServiceException;
import com.zhq.taskforge.project.domain.vo.ProjectLogReqVO;
import com.zhq.taskforge.project.domain.vo.task.TaskLogVO;
import com.zhq.taskforge.project.mapper.ProjectLogMapper;
import com.zhq.taskforge.project.service.IProjectLogService;

@Service
public class ProjectLogServiceImpl implements IProjectLogService {

    @Autowired
    private ProjectLogMapper projectLogMapper;

    @Override
    public IPage<TaskLogVO> list(ProjectLogReqVO req) {
        if (req == null || !StringUtils.hasText(req.getProjectId())) {
            throw new ServiceException("projectId 不能为空");
        }
        long pageNum = req.getPageNum() == null ? 1L : req.getPageNum();
        long pageSize = req.getPageSize() == null ? 10L : req.getPageSize();
        IPage<TaskLogVO> page = projectLogMapper.selectProjectLogPage(
                new Page<>(pageNum, pageSize), req.getProjectId(), req.getLogType());
        if (page.getRecords() != null) {
            for (TaskLogVO vo : page.getRecords()) {
                vo.setLogTypeName(LogTypeEnum.getStatusNameByStatus(vo.getLogType()));
            }
        }
        return page;
    }
}
