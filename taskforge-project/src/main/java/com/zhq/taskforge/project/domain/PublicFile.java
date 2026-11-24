package com.zhq.taskforge.project.domain;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

import lombok.Data;

/** 公共网盘条目，表 pmhub_public_file */
@Data
@TableName("pmhub_public_file")
public class PublicFile implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public static final int TYPE_FILE = 0;
    public static final int TYPE_DIR = 1;

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    private String parentId;

    /** 0 文件 / 1 文件夹 */
    private Integer fileType;

    private String fileName;

    private Long fileSize;

    private String extension;

    private String fileUrl;

    private String pathName;

    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    private Integer deleted;
}
