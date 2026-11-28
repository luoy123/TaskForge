package com.zhq.taskforge.project.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.common.enums.LogTypeEnum;
import com.zhq.taskforge.common.enums.ProjectStatusEnum;
import com.zhq.taskforge.common.enums.ProjectTaskPriorityEnum;
import com.zhq.taskforge.common.enums.ProjectTaskStatusEnum;
import com.zhq.taskforge.common.exception.ServiceException;
import com.zhq.taskforge.common.utils.SecurityUtils;
import com.zhq.taskforge.project.domain.Project;
import com.zhq.taskforge.project.domain.ProjectLog;
import com.zhq.taskforge.project.domain.ProjectMember;
import com.zhq.taskforge.project.domain.ProjectStage;
import com.zhq.taskforge.project.domain.ProjectTask;
import com.zhq.taskforge.project.domain.ProjectTaskNotify;
import com.zhq.taskforge.project.domain.TaskType;
import com.zhq.taskforge.project.domain.vo.ProjectStatisticsResVO;
import com.zhq.taskforge.project.domain.vo.ProjectVO;
import com.zhq.taskforge.project.domain.vo.task.BurnDownChartVO;
import com.zhq.taskforge.project.domain.vo.task.TaskExcelVO;
import com.zhq.taskforge.project.domain.vo.task.TaskExportVO;
import com.zhq.taskforge.project.domain.vo.task.TaskLogVO;
import com.zhq.taskforge.project.domain.vo.task.TaskReqVO;
import com.zhq.taskforge.project.domain.vo.task.TaskResVO;
import com.zhq.taskforge.project.domain.vo.task.TaskStatusStatsVO;
import com.zhq.taskforge.project.mapper.ProjectLogMapper;
import com.zhq.taskforge.project.mapper.ProjectMapper;
import com.zhq.taskforge.project.mapper.ProjectMemberMapper;
import com.zhq.taskforge.project.mapper.ProjectStageMapper;
import com.zhq.taskforge.project.mapper.ProjectTaskMapper;
import com.zhq.taskforge.project.mapper.ProjectTaskNotifyMapper;
import com.zhq.taskforge.project.mapper.TaskTypeMapper;
import com.zhq.taskforge.project.service.IProjectTaskService;
import com.zhq.taskforge.oa.domain.SiteMessage;
import com.zhq.taskforge.oa.service.MessageSender;

/**
 * 项目任务服务实现。
 */
@Service
public class ProjectTaskServiceImpl implements IProjectTaskService {

    @Autowired
    private ProjectTaskMapper projectTaskMapper;
    @Autowired
    private ProjectMapper projectMapper;
    @Autowired
    private ProjectMemberMapper projectMemberMapper;
    @Autowired
    private ProjectLogMapper projectLogMapper;
    @Autowired
    private ProjectStageMapper projectStageMapper;
    @Autowired
    private ProjectTaskNotifyMapper projectTaskNotifyMapper;
    @Autowired
    private TaskTypeMapper taskTypeMapper;
    @Autowired
    private MessageSender messageSender;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String add(TaskReqVO req) {
        if (req.getProjectId() == null || req.getProjectId().isBlank()) {
            throw new ServiceException("项目ID不能为空");
        }
        if (req.getTaskName() == null || req.getTaskName().isBlank()) {
            throw new ServiceException("任务名称不能为空");
        }
        Project project = projectMapper.selectById(req.getProjectId());
        if (project == null) {
            throw new ServiceException("项目不存在");
        }
        if (ProjectStatusEnum.PAUSE.getStatus().equals(project.getStatus())) {
            throw new ServiceException("项目已暂停");
        }

        LocalDateTime now = LocalDateTime.now();
        ProjectTask task = new ProjectTask();
        task.setProjectId(req.getProjectId());
        task.setTaskName(req.getTaskName());
        task.setDescription(req.getDescription());
        task.setTaskPid(req.getTaskPid());
        Long executorId = req.getUserId() != null ? req.getUserId() : SecurityUtils.getUserId();
        task.setUserId(executorId);
        String stageId = req.getProjectStageId() != null ? req.getProjectStageId() : project.getProjectStageId();
        task.setProjectStageId(stageId);
        Integer priority = req.getTaskPriority() != null ? req.getTaskPriority()
                : ProjectTaskPriorityEnum.STAGE_2.getStatus();
        task.setTaskPriority(priority);
        task.setStatus(ProjectTaskStatusEnum.NO_STARTED.getStatus());
        task.setExecuteStatus(ProjectTaskStatusEnum.NO_STARTED.getStatus());
        task.setDeleted(0);
        task.setTaskProcess(BigDecimal.ZERO);
        if (StringUtils.hasText(req.getTaskTypeId())) {
            TaskType tt = taskTypeMapper.selectById(req.getTaskTypeId());
            if (tt == null) {
                throw new ServiceException("任务类型不存在");
            }
            task.setTaskTypeId(req.getTaskTypeId());
        }
        task.setCreatedBy(SecurityUtils.getUsername());
        task.setCreatedTime(now);
        task.setUpdatedBy(SecurityUtils.getUsername());
        task.setUpdatedTime(now);
        projectTaskMapper.insert(task);

        insertMember(task.getId(), 1, SecurityUtils.getUserId());
        saveLog("addTask", task.getId(), req.getProjectId(), req.getTaskName(), "参与了任务", null);
        if (executorId != null && !executorId.equals(SecurityUtils.getUserId())) {
            insertMember(task.getId(), 0, executorId);
            saveLog("invitePartakeTask", task.getId(), req.getProjectId(), req.getTaskName(), "邀请执行人参与任务",
                    executorId);
            messageSender.send(
                    executorId,
                    "任务指派：" + task.getTaskName(),
                    "你被指派为任务执行人：" + task.getTaskName(),
                    SiteMessage.BIZ_TASK_ASSIGN,
                    task.getId());
        }
        return task.getId();
    }

    private void insertMember(String taskId, int creator, Long userId) {
        LocalDateTime now = LocalDateTime.now();
        ProjectMember member = new ProjectMember();
        member.setPtId(taskId);
        member.setUserId(userId);
        member.setJoinedTime(now);
        member.setCreatedBy(SecurityUtils.getUsername());
        member.setCreatedTime(now);
        member.setUpdatedBy(SecurityUtils.getUsername());
        member.setUpdatedTime(now);
        member.setType("task");
        member.setCreator(creator);
        projectMemberMapper.insert(member);
    }

    private void saveLog(String operateType, String taskId, String projectId, String taskName, String remark,
            Long toUserId) {
        LocalDateTime now = LocalDateTime.now();
        ProjectLog log = new ProjectLog();
        log.setLogType(LogTypeEnum.TRENDS.getStatus());
        log.setOperateType(operateType);
        log.setType(ProjectStatusEnum.TASK.getStatusName());
        log.setPtId(taskId);
        log.setProjectId(projectId);
        log.setUserId(SecurityUtils.getUserId());
        log.setRemark(remark);
        log.setContent(taskName);
        if (toUserId != null) {
            log.setToUserId(toUserId);
        }
        log.setCreatedTime(now);
        log.setCreatedBy(SecurityUtils.getUsername());
        log.setUpdatedTime(now);
        log.setUpdatedBy(SecurityUtils.getUsername());
        projectLogMapper.insert(log);
    }

    @Override
    public TaskResVO detail(String taskId) {
        TaskResVO detail = projectTaskMapper.detail(taskId);
        if (detail == null) {
            throw new ServiceException("任务不存在");
        }
        detail.setStatusName(ProjectTaskStatusEnum.getStatusNameByStatus(detail.getStatus()));
        detail.setPriorityName(ProjectTaskPriorityEnum.getStatusNameByStatus(detail.getTaskPriority()));
        return detail;
    }

    @Override
    public IPage<TaskResVO> list(TaskReqVO req) {
        if (req.getProjectId() == null) {
            throw new ServiceException("项目ID不能为空");
        }
        long pageNum = req.getPageNum() == null ? 1L : req.getPageNum();
        long pageSize = req.getPageSize() == null ? 10L : req.getPageSize();
        Page<TaskResVO> page = new Page<>(pageNum, pageSize);
        IPage<TaskResVO> result = projectTaskMapper.selectTaskList(page, req);
        for (TaskResVO task : result.getRecords()) {
            task.setStatusName(ProjectTaskStatusEnum.getStatusNameByStatus(task.getStatus()));
            task.setPriorityName(ProjectTaskPriorityEnum.getStatusNameByStatus(task.getTaskPriority()));
        }
        return result;
    }

    @Override
    @Transactional (rollbackFor = Exception.class)
    public void edit(TaskReqVO req) {
        if (req.getTaskId() == null || req.getTaskId().isBlank()) {
            throw new ServiceException("任务ID不能为空");
        }
        ProjectTask old = projectTaskMapper.selectById(req.getTaskId());
        if (old == null || Integer.valueOf(1).equals(old.getDeleted())) {
            throw new ServiceException("任务不存在");
        }
        Project project = projectMapper.selectById(old.getProjectId());
        if (project == null) {
            throw new ServiceException("项目不存在");
        }
        if (ProjectStatusEnum.PAUSE.getStatus().equals(project.getStatus())) {
            throw new ServiceException("项目已暂停,无法操作任务");
        }
        ProjectTask task = new ProjectTask();
        task.setId(req.getTaskId());
        if (req.getTaskName() != null) {
            task.setTaskName(req.getTaskName());
        }
        if (req.getDescription() != null) {
            task.setDescription(req.getDescription());
        }
        if (req.getTaskPriority() != null) {
            if (ProjectTaskPriorityEnum.getStatusNameByStatus(req.getTaskPriority()) == null) {
                throw new ServiceException("任务优先级不合法");
            }
            task.setTaskPriority(req.getTaskPriority());
        }
        if (req.getStatus() != null && !req.getStatus().equals(old.getStatus())) {
            // 已逾期由 TaskOverdueJob 维护，待认领由认领流程维护，都不允许手动改成
            if (!isManualStatus(req.getStatus())) {
                throw new ServiceException("任务状态不合法，只能修改为未开始、进行中或已完成");
            }
            // 审批中禁止手改状态（与 workflow 模块查同表，不依赖 workflow）
            String approved = projectTaskMapper.selectApproved(req.getTaskId(), "task");
            if ("0".equals(approved)) {
                throw new ServiceException("该任务需要审批，任务状态不允许手动修改");
            }
            task.setStatus(req.getStatus());
        }
        if (req.getExecuteStatus() != null) {
            task.setExecuteStatus(req.getExecuteStatus());
        }
        if (req.getUserId() != null) {
            task.setUserId(req.getUserId());
        }
        if (req.getProjectStageId() != null) {
            ProjectStage stage = projectStageMapper.selectById(req.getProjectStageId());
            if (stage == null) {
                throw new ServiceException("阶段不存在");
            }
            if (!old.getProjectId().equals(stage.getProjectId())) {
                throw new ServiceException("阶段不属于当前项目");
            }
            task.setProjectStageId(req.getProjectStageId());
        }
        task.setUpdatedBy(SecurityUtils.getUsername());
        task.setUpdatedTime(LocalDateTime.now());
        projectTaskMapper.updateById(task);
        String content = buildChangeContent(old, req);
        if(content != null && !content.isBlank()){
            saveLog("editTask", req.getTaskId(), old.getProjectId(), content, "编辑了任务", null);
        }
    }

    private boolean isManualStatus(Integer status) {
        return ProjectTaskStatusEnum.NO_STARTED.getStatus().equals(status)
                || ProjectTaskStatusEnum.DOING.getStatus().equals(status)
                || ProjectTaskStatusEnum.FINISHED.getStatus().equals(status);
    }

    @Override
    public void delete(String taskId) {
        if (taskId == null || taskId.isBlank()) {
            throw new ServiceException("任务ID不能为空");
        }
        ProjectTask task = projectTaskMapper.selectById(taskId);
        if (task == null || (task.getDeleted() != null && task.getDeleted() == 1)) {
            throw new ServiceException("任务不存在");
        }
        LambdaQueryWrapper<ProjectTask> qw = new LambdaQueryWrapper<>();
        qw.eq(ProjectTask::getTaskPid, taskId).eq(ProjectTask::getDeleted, 0);
        if (projectTaskMapper.selectCount(qw) > 0) {
            throw new ServiceException("任务下存在子任务，不能删除");
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = projectTaskMapper.softDelete(taskId, now, SecurityUtils.getUsername(), now);
        if (rows == 0) {
            throw new ServiceException("任务不存在或已删除");
        }
        saveLog("deleteTask", taskId, task.getProjectId(), task.getTaskName(), "删除了任务", null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String addChildTask(TaskReqVO req) {
        if (req.getTaskId() == null || req.getTaskId().isBlank()) {
            throw new ServiceException("父任务ID不能为空");
        }
        ProjectTask parent = projectTaskMapper.selectById(req.getTaskId());
        if (parent == null || Integer.valueOf(1).equals(parent.getDeleted())) {
            throw new ServiceException("父任务不存在");
        }
        req.setTaskPid(parent.getId());
        if (req.getProjectId() == null || req.getProjectId().isBlank()) {
            req.setProjectId(parent.getProjectId());
        }
        req.setTaskId(null);
        return add(req);
    }

    @Override
    public List<TaskResVO> queryChildTask(String parentTaskId) {
        if (parentTaskId == null || parentTaskId.isBlank()) {
            throw new ServiceException("父任务ID不能为空");
        }
        List<TaskResVO> list = projectTaskMapper.queryChildTask(parentTaskId);
        for (TaskResVO task : list) {
            task.setStatusName(ProjectTaskStatusEnum.getStatusNameByStatus(task.getStatus()));
            task.setPriorityName(ProjectTaskPriorityEnum.getStatusNameByStatus(task.getTaskPriority()));
        }
        return list;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addComment(TaskReqVO req) {
        if (req.getTaskId() == null || req.getTaskId().isBlank() || req.getComment() == null
                || req.getComment().isBlank()) {
            throw new ServiceException("任务ID和评论不能为空");
        }
        ProjectTask task = projectTaskMapper.selectById(req.getTaskId());
        if (task == null || Integer.valueOf(1).equals(task.getDeleted())) {
            throw new ServiceException("任务不存在");
        }
        String projectId = req.getProjectId() != null ? req.getProjectId() : task.getProjectId();
        LocalDateTime now = LocalDateTime.now();
        ProjectLog log = new ProjectLog();
        log.setLogType(LogTypeEnum.COMMENT.getStatus());
        log.setOperateType("comment");
        log.setType(ProjectStatusEnum.TASK.getStatusName());
        log.setPtId(req.getTaskId());
        log.setProjectId(projectId);
        log.setUserId(SecurityUtils.getUserId());
        log.setContent(req.getComment());
        log.setRemark("添加了评论");
        log.setCreatedBy(SecurityUtils.getUsername());
        log.setCreatedTime(now);
        log.setUpdatedBy(SecurityUtils.getUsername());
        log.setUpdatedTime(now);
        projectLogMapper.insert(log);
    }

    @Override
    public List<TaskLogVO> queryTaskLogList(TaskReqVO req) {
        if (req.getTaskId() == null || req.getTaskId().isBlank()) {
            throw new ServiceException("任务ID不能为空");
        }
        //2.校验logType
        if (req.getLogType() != null && req.getLogType() != -1 && req.getLogType() != 1 && req.getLogType() != 2
                && req.getLogType() != 3) {
            throw new ServiceException("logType 不合法");
        }
       //3.调用mapper
       List<TaskLogVO> selectTaskLogList = projectLogMapper.selectTaskLogList(req.getTaskId(), req.getLogType());
        //4.设置名称
        for (TaskLogVO log : selectTaskLogList) {
            log.setLogTypeName(LogTypeEnum.getStatusNameByStatus(log.getLogType()));
        }
        return selectTaskLogList;
    }

    @Override
    public List<TaskExportVO> export(List<String> taskIds) {
        // TODO G4 export:
        // 1. taskIds 为空 → ServiceException
        if (taskIds == null || taskIds.isEmpty()) {
            throw new ServiceException("taskIds 不能为空");
        }
        // 2. List<TaskExportVO> list = projectTaskMapper.export(taskIds);
        List<TaskExportVO> list = projectTaskMapper.export(taskIds);
        // 3. for 每条补 statusName / executeStatusName / taskPriorityName（用枚举
        for (TaskExportVO task : list) {
            task.setStatusName(ProjectTaskStatusEnum.getStatusNameByStatus(task.getStatus()));
            task.setExecuteStatusName(ProjectTaskStatusEnum.getStatusNameByStatus(task.getExecuteStatus()));
            task.setTaskPriorityName(ProjectTaskPriorityEnum.getStatusNameByStatus(task.getTaskPriority()));
        }
        // 4. return list;
        return list;
    }

    @Override
    public List<TaskExportVO> exportAll() {
        // TODO G4 exportAll:
        // 1. list = projectTaskMapper.exportAll(SecurityUtils.getUserId());
        List<TaskExportVO> list = projectTaskMapper.exportAll(SecurityUtils.getUserId());
        // 2. 同样补三种 Name
        for (TaskExportVO task : list) {
            task.setStatusName(ProjectTaskStatusEnum.getStatusNameByStatus(task.getStatus()));
            task.setExecuteStatusName(ProjectTaskStatusEnum.getStatusNameByStatus(task.getExecuteStatus()));
            task.setTaskPriorityName(ProjectTaskPriorityEnum.getStatusNameByStatus(task.getTaskPriority()));
        }
        // 3. return list;
        return list;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String importTask(List<TaskExcelVO> rows) {
        // TODO G4 importTask — 计划规则：
        // 1. rows 空 → 抛「导入任务数据不能为空」
        if (rows == null || rows.isEmpty()) {
            throw new ServiceException("导入任务数据不能为空");
        }
        // 2. int ok=0, skip=0; for (TaskExcelVO row : rows) {
        // Long userId = projectTaskMapper.selectUserIdByUsername(row.getUsername());
        // if (userId == null) { skip++; continue; }
        // Project 按 projectCode 查；没有则 skip
        // 执行人须是该项目 type=project 的成员；否则 skip
        // 阶段：projectStageMapper 按 projectId orderByAsc stageCode，取第一条
        // insert ProjectTask（优先级 Integer.valueOf(row.getTaskPriority())；时间可先不解析或简单解析）
        // insertMember 创建者 + 必要时执行人；saveLog("importTask", ...)
        // ok++;
        // }

        int ok = 0, skip = 0;
        for (TaskExcelVO row : rows) {
            Long userId = projectTaskMapper.selectUserIdByUsername(row.getUsername());
            if (userId == null) {
                skip++;
                continue;
            }
            Project project = projectMapper
                    .selectOne(new LambdaQueryWrapper<Project>().eq(Project::getProjectCode, row.getProjectCode()));
            if (project == null) {
                skip++;
                continue;
            }
            ProjectMember projectMember = projectMemberMapper
                    .selectOne(new LambdaQueryWrapper<ProjectMember>().eq(ProjectMember::getPtId, project.getId())
                            .eq(ProjectMember::getUserId, userId).eq(ProjectMember::getType, "project"));
            if (projectMember == null) {
                skip++;
                continue;
            }
            ProjectStage stage = projectStageMapper.selectOne(new LambdaQueryWrapper<ProjectStage>()
                    .eq(ProjectStage::getProjectId, project.getId())
                    .orderByAsc(ProjectStage::getStageCode)
                    .last("LIMIT 1"));
            if (stage == null) {
                skip++;
                continue;
            }
            Integer priority;
            try {
                priority = Integer.valueOf(row.getTaskPriority());
            } catch (Exception e) {
                skip++;
                continue;
            }
            LocalDateTime now = LocalDateTime.now();
            ProjectTask projectTask = new ProjectTask();
            projectTask.setProjectId(project.getId());
            projectTask.setTaskName(row.getTaskName());
            projectTask.setTaskPriority(priority);
            projectTask.setTaskPid(null);
            projectTask.setUserId(userId);
            projectTask.setProjectStageId(stage.getId());
            projectTask.setStatus(ProjectTaskStatusEnum.NO_STARTED.getStatus());
            projectTask.setExecuteStatus(ProjectTaskStatusEnum.NO_STARTED.getStatus());
            projectTask.setDeleted(0);
            projectTask.setTaskProcess(BigDecimal.ZERO);
            projectTask.setCreatedBy(SecurityUtils.getUsername());
            projectTask.setCreatedTime(now);
            projectTask.setUpdatedBy(SecurityUtils.getUsername());
            projectTask.setUpdatedTime(now);
            projectTaskMapper.insert(projectTask);
            insertMember(projectTask.getId(), 1, SecurityUtils.getUserId());
            saveLog("importTask", projectTask.getId(), project.getId(), row.getTaskName(), "导入任务", null);
            if (!userId.equals(SecurityUtils.getUserId())) {
                insertMember(projectTask.getId(), 0, userId);
                saveLog("invitePartakeTask", projectTask.getId(), project.getId(), row.getTaskName(), "邀请执行人参与任务",
                        userId);
            }
            ok++;
        }
        // 3. return "成功 " + ok + " 条，跳过 " + skip + " 条";
        // 注意：单行失败用 continue，不要让整批因一行炸；查不到用户/项目用 continue
        return "成功 " + ok + " 条，跳过 " + skip + " 条";
    }

    @Override
    public IPage<TaskResVO> queryMyTaskList(TaskReqVO req) {
        long pageNum = req.getPageNum() == null ? 1L : req.getPageNum();
        long pageSize = req.getPageSize() == null ? 10L : req.getPageSize();
        Page<TaskResVO> page = new Page<TaskResVO>(pageNum, pageSize);
        int type = req.getType() == null ? 1 : req.getType();
        String scope = StringUtils.hasText(req.getScope()) ? req.getScope().trim().toLowerCase() : "all";
        if (!"all".equals(scope) && !"today".equals(scope) && !"overdue".equals(scope)) {
            throw new ServiceException("不支持的任务筛选维度：" + scope);
        }

        LocalDateTime todayStart = LocalDate.now().atStartOfDay();
        LocalDateTime todayEnd = todayStart.plusDays(1);
        LocalDateTime now = LocalDateTime.now();
        Integer finishedStatus = ProjectTaskStatusEnum.FINISHED.getStatus();

        IPage<TaskResVO> result;
        if (type == 0) {
            result = projectTaskMapper.queryMyProjectTaskList(
                    page, req.getProjectId(), SecurityUtils.getUserId(),
                    scope, todayStart, todayEnd, now, finishedStatus);
        } else if (type == 3) {
            result = projectTaskMapper.queryMyCreatedTaskList(
                    page, req.getProjectId(), SecurityUtils.getUsername(),
                    scope, todayStart, todayEnd, now, finishedStatus);
        } else if (type == 1) {
            result = projectTaskMapper.queryMyExecutedTaskList(
                    page, req.getProjectId(), SecurityUtils.getUserId(),
                    scope, todayStart, todayEnd, now, finishedStatus);
        } else {
            throw new ServiceException("不支持的任务列表类型：" + type);
        }

        // sql中存放的是数字状态/优先级，需要补齐前端展示文案
        for (TaskResVO vo : result.getRecords()) {
            vo.setStatusName(ProjectTaskStatusEnum.getStatusNameByStatus(vo.getStatus()));
            vo.setPriorityName(ProjectTaskPriorityEnum.getStatusNameByStatus(vo.getTaskPriority()));
        }
        return result;

    }

    @Override
    public TaskStatusStatsVO queryTaskStatusStats(String projectId) {
        if (projectId == null || projectId.isBlank()) {
            throw new ServiceException("项目ID不能为空");
        }
        LambdaQueryWrapper<ProjectTask> qw = new LambdaQueryWrapper<ProjectTask>();
        qw.eq(ProjectTask::getProjectId, projectId).eq(ProjectTask::getDeleted, 0);
        List<ProjectTask> list = projectTaskMapper.selectList(qw);

        // 2.构造TaskStatusStatsVo对象
        TaskStatusStatsVO vo = new TaskStatusStatsVO();
        if (list == null || list.isEmpty()) {
            vo.setTotal(0);
            vo.setToBeAssign(0);
            vo.setUnDone(0);
            vo.setDone(0);
            vo.setOverdue(0);
            vo.setExpireToday(0);
            vo.setTimeUndetermined(0);
            return vo;
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDate today = LocalDate.now();
        Integer finished = ProjectTaskStatusEnum.FINISHED.getStatus();

        vo.setTotal(list.size());
        // 还没有执行人的任务数量
        vo.setToBeAssign((int) list.stream().filter(task -> task.getUserId() == null).count());
        vo.setDone((int) list.stream().filter(task -> finished.equals(task.getStatus())).count());
        vo.setUnDone(vo.getTotal() - vo.getDone());
        vo.setOverdue((int) list.stream().filter(
                task -> task.getCloseTime() != null && task.getCloseTime().isBefore(now)
                        && !finished.equals(task.getStatus()))
                .count());
        vo.setExpireToday((int) list.stream().filter(
                task -> task.getCloseTime() != null && task.getCloseTime().toLocalDate().equals(today)).count());
        vo.setTimeUndetermined((int) list.stream().filter(
                task -> task.getEndTime() == null).count());
        return vo;
    }

    @Override
    public List<BurnDownChartVO> burnDownChart(String projectId) {
        if (projectId == null || projectId.isBlank()) {
            throw new ServiceException("项目ID不能为空");
        }
        LambdaQueryWrapper<ProjectTask> qw = new LambdaQueryWrapper<ProjectTask>();
        qw.eq(ProjectTask::getProjectId, projectId)
                .eq(ProjectTask::getDeleted, 0);
        List<ProjectTask> taskList = projectTaskMapper.selectList(qw);
        // 2.没有任务则返回空数组
        if (taskList == null || taskList.isEmpty()) {
            return Collections.emptyList();
        }
        Integer finished = ProjectTaskStatusEnum.FINISHED.getStatus();
        ArrayList<BurnDownChartVO> out = new ArrayList<BurnDownChartVO>();
        LocalDate today = LocalDate.now();
        for (int i = 6; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            BurnDownChartVO burnDownChartVO = new BurnDownChartVO();
            burnDownChartVO.setDate(d.toString());
            burnDownChartVO.setTaskNum(taskList.size());
            burnDownChartVO.setUnDoneTaskNum((int) taskList.stream()
                    .filter(task -> !finished.equals(task.getStatus()))
                    .count());
            out.add(burnDownChartVO);
        }
        return out;
    }

    @Override
    public ProjectStatisticsResVO statistics() {
        ProjectStatisticsResVO vo = new ProjectStatisticsResVO();
        Long currentUserId = SecurityUtils.getUserId();

        // 与首页「最近参与项目」保持同一口径：仅统计当前用户参与且未删除的项目及其下任务
        List<ProjectMember> memberships = projectMemberMapper.selectList(
                new LambdaQueryWrapper<ProjectMember>()
                        .eq(ProjectMember::getType, ProjectStatusEnum.PROJECT.getStatusName())
                        .eq(ProjectMember::getUserId, currentUserId));
        if (memberships == null || memberships.isEmpty()) {
            vo.setProjectNum(0L);
            vo.setTaskNum(0L);
            vo.setTodayTaskNum(0L);
            vo.setOverdueTaskNum(0L);
            return vo;
        }
        List<String> myProjectIds = memberships.stream()
                .map(ProjectMember::getPtId)
                .filter(StringUtils::hasText)
                .distinct()
                .toList();
        if (myProjectIds.isEmpty()) {
            vo.setProjectNum(0L);
            vo.setTaskNum(0L);
            vo.setTodayTaskNum(0L);
            vo.setOverdueTaskNum(0L);
            return vo;
        }

        List<Project> activeProjects = projectMapper.selectList(
                new LambdaQueryWrapper<Project>()
                        .in(Project::getId, myProjectIds)
                        .eq(Project::getDeleted, 0));
        List<String> activeProjectIds = activeProjects.stream()
                .map(Project::getId)
                .toList();
        vo.setProjectNum((long) activeProjectIds.size());
        if (activeProjectIds.isEmpty()) {
            vo.setTaskNum(0L);
            vo.setTodayTaskNum(0L);
            vo.setOverdueTaskNum(0L);
            return vo;
        }

        LambdaQueryWrapper<ProjectTask> tq = new LambdaQueryWrapper<ProjectTask>();
        tq.eq(ProjectTask::getDeleted, 0).in(ProjectTask::getProjectId, activeProjectIds);
        vo.setTaskNum(projectTaskMapper.selectCount(tq));

        LocalDateTime start = LocalDate.now().atStartOfDay();// 今天的00：00：00
        LocalDateTime end = start.plusDays(1);
        LambdaQueryWrapper<ProjectTask> today = new LambdaQueryWrapper<ProjectTask>();
        today.eq(ProjectTask::getDeleted, 0)
                .in(ProjectTask::getProjectId, activeProjectIds)
                .ge(ProjectTask::getBeginTime, start)
                .lt(ProjectTask::getBeginTime, end);
        vo.setTodayTaskNum(projectTaskMapper.selectCount(today));

        LambdaQueryWrapper<ProjectTask> overdue = new LambdaQueryWrapper<ProjectTask>();
        overdue.eq(ProjectTask::getDeleted, 0)
                .in(ProjectTask::getProjectId, activeProjectIds)
                .lt(ProjectTask::getCloseTime, LocalDateTime.now())
                .ne(ProjectTask::getStatus, ProjectTaskStatusEnum.FINISHED.getStatus());
        vo.setOverdueTaskNum(projectTaskMapper.selectCount(overdue));

        return vo;
    }

    @Override
    public List<ProjectVO> queryDoingProject() {
        List<ProjectVO> list = projectTaskMapper.selectDoingProjectList(SecurityUtils.getUserId());
        if (list == null) {
            return Collections.emptyList();
        }
        for (ProjectVO vo : list) {
            vo.setStatusName(ProjectStatusEnum.getStatusNameByStatus(vo.getStatus()));
        }
        return list;
    }

    @Override
    public List<ProjectVO> queryMyProjectOptions() {
        List<ProjectVO> list = projectTaskMapper.selectMyProjectOptions(SecurityUtils.getUserId());
        if (list == null) {
            return Collections.emptyList();
        }
        for (ProjectVO vo : list) {
            vo.setStatusName(ProjectStatusEnum.getStatusNameByStatus(vo.getStatus()));
        }
        return list;
    }

    /**
     * 只判断四个字段: 任务名称，任务状态，优先级，执行人
     * @param old
     * @param req
     * @return
     */
    private String buildChangeContent(ProjectTask old, TaskReqVO req){
        List<String> change = new ArrayList<>();

        //1.任务名称
        if(req.getTaskName() != null && !Objects.equals(req.getTaskName(),old.getTaskName())){
            change.add("任务名称：" + nvl(old.getTaskName()) + " -> " + req.getTaskName());
        }
        //2.任务状态
        if(req.getStatus() != null && !Objects.equals(req.getStatus(),old.getStatus())){
            change.add("任务状态：" + nvl(ProjectTaskStatusEnum.getStatusNameByStatus(old.getStatus())) + " -> " + nvl(ProjectTaskStatusEnum.getStatusNameByStatus(req.getStatus())));
        }
        //3.优先级
        if(req.getTaskPriority() != null && !Objects.equals(req.getTaskPriority(),old.getTaskPriority())){
            change.add("优先级：" + nvl(ProjectTaskPriorityEnum.getStatusNameByStatus(old.getTaskPriority())) + " -> " + nvl(ProjectTaskPriorityEnum.getStatusNameByStatus(req.getTaskPriority())));
        }
        //4.执行人
        if(req.getUserId() != null && !Objects.equals(req.getUserId(),old.getUserId())){
            change.add("执行人：" + nvl(projectTaskMapper.selectNickNameByUserId(old.getUserId())) + " -> " + nvl(projectTaskMapper.selectNickNameByUserId(req.getUserId())));
        }
        return String.join(";", change);
    }

    //防NULL兜底策略
    private String nvl(String s){
        return s == null ? "无" : s;
    }

    @Override 
    public List<ProjectTaskNotify> queryNotifyList(String taskId){
        //1.taskId校验
        if(taskId == null || taskId.isBlank()){
            throw new ServiceException("任务Id不能为空");
        }
        //2.任务查询
        ProjectTask task = projectTaskMapper.selectById(taskId);
        if (task == null || Integer.valueOf(1).equals(task.getDeleted())) {
            throw new ServiceException("任务不存在");
        }
        //3.查询改任务的通知列表
        LambdaQueryWrapper<ProjectTaskNotify> qw = new LambdaQueryWrapper<ProjectTaskNotify>()
        .eq(ProjectTaskNotify::getTaskId, taskId)
        .orderByDesc(ProjectTaskNotify::getCloseTime);
        List<ProjectTaskNotify> list = projectTaskNotifyMapper.selectList(qw);
        return list;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void claim(String taskId) {
        if (!StringUtils.hasText(taskId)) {
            throw new ServiceException("任务ID不能为空");
        }
        ProjectTask task = projectTaskMapper.selectById(taskId);
        if (task == null || Integer.valueOf(1).equals(task.getDeleted())) {
            throw new ServiceException("任务不存在");
        }
        if (!ProjectTaskStatusEnum.NO_CLAIMED.getStatus().equals(task.getStatus())) {
            throw new ServiceException("只有待认领的任务才能认领");
        }

        Long uid = SecurityUtils.getUserId();
        Long cnt = projectMemberMapper.selectCount(new LambdaQueryWrapper<ProjectMember>()
                .eq(ProjectMember::getPtId, taskId)
                .eq(ProjectMember::getType, "task")
                .eq(ProjectMember::getUserId, uid));
        if (cnt == null || cnt == 0) {
            insertMember(taskId, 0, uid);
        }

        ProjectTask upd = new ProjectTask();
        upd.setId(taskId);
        upd.setStatus(ProjectTaskStatusEnum.NO_STARTED.getStatus());
        upd.setUserId(uid);
        upd.setUpdatedBy(SecurityUtils.getUsername());
        upd.setUpdatedTime(LocalDateTime.now());
        projectTaskMapper.updateById(upd);

        saveLog("claimTask", taskId, task.getProjectId(), task.getTaskName(), "认领了任务", null);
    }

}
