package com.zhq.taskforge.workflow.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Data;

/**
 * 发起人取消的实例记录（pmhub_wf_cancel）。
 */
@Data
@TableName("pmhub_wf_cancel")
public class WfCancel {

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    private String instId;
}
