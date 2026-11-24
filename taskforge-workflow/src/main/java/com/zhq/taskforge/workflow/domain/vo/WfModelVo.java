package com.zhq.taskforge.workflow.domain.vo;

import java.util.Date;

import lombok.Data;

/*展示给前端看的 */
@Data 
public class WfModelVo {

    private String modelId;

    private String modelKey;
    private String modelName;
    private String category;
    private String description;

    private Integer version;
    private Boolean deployed;


    private Date createTime;
    private Date lastUpdateTime;

    /**只有详情接口才返回 */
    private String bpmnxml;
    

}
