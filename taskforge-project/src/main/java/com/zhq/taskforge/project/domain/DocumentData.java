package com.zhq.taskforge.project.domain;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

import lombok.Data;

/** 文档记录，表 pmhub_document_data（Sprint S 补了 project_id/content/file_id/deleted） */
@Data
@TableName("pmhub_document_data")
public class DocumentData implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    private String moduleName;

    private Integer moduleType;

    private String documentType;

    /** 标题 */
    private String documentName;

    private Integer sort;

    private Boolean audited;

    private String templateId;

    /** 业务类型标记，默认 project */
    private String type;

    private String documentTypeId;

    private String projectId;

    private String content;

    private String fileId;

    /** 0 未删 / 1 已删 */
    private Integer deleted;

    private String createdBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdTime;

    private String updatedBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updatedTime;
}
