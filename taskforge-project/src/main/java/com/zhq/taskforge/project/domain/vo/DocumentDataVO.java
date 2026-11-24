package com.zhq.taskforge.project.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;

import lombok.Data;

@Data
public class DocumentDataVO {

    private String id;

    private String documentName;

    private String documentTypeId;

    private String documentTypeName;

    private String projectId;

    private String projectName;

    private String content;

    private String fileId;

    private String fileName;

    private Integer sort;

    private String type;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private java.time.LocalDateTime createdTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private java.time.LocalDateTime updatedTime;
}
