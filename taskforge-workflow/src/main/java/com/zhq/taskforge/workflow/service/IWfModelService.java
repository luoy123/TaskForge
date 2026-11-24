package com.zhq.taskforge.workflow.service;

import java.util.List;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.workflow.domain.bo.WfModelBo;
import com.zhq.taskforge.workflow.domain.vo.WfModelVo;

public interface IWfModelService {

    //分页查询，但是不用查询bpmnxml
    Page<WfModelVo> list(Long pageNum,Long pageSize,WfModelBo query);

    //2.查询单个模型
    WfModelVo getModel(String modelId);

    //3.新增/修改模型
    String save(WfModelBo bo);

    //4.部署模型
    String deploy(String modelId);

    //5.删除模型
    void delete(List<String> ids);

}
