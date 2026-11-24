package com.zhq.taskforge.project.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.zhq.taskforge.project.domain.vo.ProjectStatisticsResVO;
import com.zhq.taskforge.project.domain.ProjectTaskNotify;
import com.zhq.taskforge.project.domain.vo.ProjectVO;
import com.zhq.taskforge.project.domain.vo.task.BurnDownChartVO;
import com.zhq.taskforge.project.domain.vo.task.TaskExcelVO;
import com.zhq.taskforge.project.domain.vo.task.TaskExportVO;
import com.zhq.taskforge.project.domain.vo.task.TaskLogVO;
import com.zhq.taskforge.project.domain.vo.task.TaskReqVO;
import com.zhq.taskforge.project.domain.vo.task.TaskResVO;
import com.zhq.taskforge.project.domain.vo.task.TaskStatusStatsVO;

/**
 * 项目任务（Sprint F / G4）。
 */
public interface IProjectTaskService {

    String add(TaskReqVO req);

    TaskResVO detail(String taskId);

    IPage<TaskResVO> list(TaskReqVO req);

    void edit(TaskReqVO req);

    void delete(String taskId);

    String addChildTask(TaskReqVO req);

    List<TaskResVO> queryChildTask(String parentTaskId);

    void addComment(TaskReqVO req);

    List<TaskLogVO> queryTaskLogList(TaskReqVO req);

    /** 按任务 id 列表导出数据（G4） */
    List<TaskExportVO> export(List<String> taskIds);

    /** 导出当前用户参与的任务（G4） */
    List<TaskExportVO> exportAll();

    /** 导入任务（G4）；返回如「成功 x 条，跳过 y 条」 */
    String importTask(List<TaskExcelVO> rows);

    IPage<TaskResVO> queryMyTaskList(TaskReqVO req);

    TaskStatusStatsVO queryTaskStatusStats(String projectId);

    List<BurnDownChartVO> burnDownChart(String projectId);

    ProjectStatisticsResVO statistics();

    /** I4：进行中的项目 */
    List<ProjectVO> queryDoingProject();

    /** I4：下拉用——我参与的项目 */
    List<ProjectVO> queryMyProjectOptions();

    /** 查询通知列表 */
    List<ProjectTaskNotify> queryNotifyList(String taskId);

    /**
     * 认领待认领任务（status=4 → 0），当前用户成为执行人。
     */
    void claim(String taskId);

}
