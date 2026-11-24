package com.zhq.taskforge.workflow.domain.bo;

import lombok.Data;

//因为flowable中的model是个接口，我们无法进行new对象，然后填入东西，所以我们需要自己来创建一个Bo对象
@Data 
public class WfModelBo {

    //为空= 新建模型 ，存在值 = 更新模型
    private String modelId;

    //模型名称
    private String modelName;

    //分类编码：pmhub_wf_category.code
    private String category;

    private String description;

    private String bpmnXml;

}
