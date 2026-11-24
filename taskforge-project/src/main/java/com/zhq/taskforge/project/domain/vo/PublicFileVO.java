package com.zhq.taskforge.project.domain.vo;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonFormat;

import lombok.Data;

@Data
public class PublicFileVO {

    private String id;

    private String parentId;

    private Integer fileType;

    private String fileName;

    private Long fileSize;

    private String extension;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
