package com.zhq.taskforge.workflow.domain;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;

import lombok.Data;

/**
 * 分类流程，code会写进Flowable模型/ 部署的category中。
 * WfCategory
 */

@Data 
@TableName("pmhub_wf_category")
public class WfCategory {

    @TableId (type = IdType.ASSIGN_ID)
    //雪花算法Id有19位，而js的number类型只有16位，此时可能会有后面几位被阶段，所以需要String类型
    @JsonSerialize (using = ToStringSerializer.class)
    private Long categoryId;

    private String categoryName;
    private String code;
    private String remark;
    private String createBy;

    @JsonFormat (pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat (pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    @TableLogic (value = "0",delval = "2")
    private String delFlag;
}
