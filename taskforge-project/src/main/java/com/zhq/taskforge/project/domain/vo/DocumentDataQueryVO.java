package com.zhq.taskforge.project.domain.vo;

import lombok.Data;

@Data
public class DocumentDataQueryVO {

    private Long pageNum;

    private Long pageSize;

    private String projectId;

    private String documentTypeId;

    /** 标题模糊 */
    private String documentName;
}
