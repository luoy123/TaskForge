package com.zhq.taskforge.project.domain;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

import lombok.Data;

/** 分享链接，表 pmhub_public_file_link（Sprint T 补了 token/expire/status） */
@Data
@TableName("pmhub_public_file_link")
public class PublicFileLink implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public static final String OBJECT_TYPE_SHARE = "share";
    public static final int STATUS_OK = 0;
    public static final int STATUS_DISABLED = 1;

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    private String objectId;

    private String objectType;

    private String fileId;

    private String token;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime expireTime;

    /** 0 正常 / 1 停用 */
    private Integer status;

    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    private Integer deleted;
}
