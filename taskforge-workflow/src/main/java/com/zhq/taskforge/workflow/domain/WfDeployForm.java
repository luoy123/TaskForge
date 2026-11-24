package com.zhq.taskforge.workflow.domain;

import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Data;

/**
 * 部署流程快照表
 * 场景：当今天部署的请假流程v1,绑定的表单中存在请假天数的字段
 * 明天管理员对于表单的字段进行了修改，如果没有快照，此时我们之前的那些表单就会因为
 * 这个字段的缺少而报错。快照：保证了“哪次部署的流程，就用哪次部署钱的表单”.
 * WfDeployForm
 */
@Data
@TableName ("pmhub_wf_deploy_form")
public class WfDeployForm {

    String deployId;
    String formKey;
    String nodeKey;
    String formName;
    String nodeName;
    /** 表单 JSON 快照（库列名 content） */
    String content;

}
