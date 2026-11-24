package com.zhq.taskforge.project.domain.vo;

import lombok.Data;

/**
 * 项目动态列表入参。
 */
@Data
public class ProjectLogReqVO {

    private String projectId;

    /** 1 动态 / 2 交付物 / 3 评论；null = 全部 */
    private Integer logType;

    private Long pageNum = 1L;

    private Long pageSize = 10L;
}
