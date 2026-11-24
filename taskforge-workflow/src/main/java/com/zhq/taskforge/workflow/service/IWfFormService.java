package com.zhq.taskforge.workflow.service;

import java.util.List;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.workflow.domain.WfForm;

public interface IWfFormService {

    /** 列表查询，不要携带context */
    public Page<WfForm> list(Long pageNum, Long pageSize, WfForm wfForm);

    //根据Id查询
    public WfForm getById(Long formId);

    /**
     * 添加
     */
    public void add(WfForm wfForm);

    //修改
    public void edit(WfForm wfForm);

    //删除
    public void delete(List<Long> formIds);
    
} 
