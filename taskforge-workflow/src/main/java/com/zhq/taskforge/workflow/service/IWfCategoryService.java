package com.zhq.taskforge.workflow.service;

import java.util.List;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.workflow.domain.WfCategory;

public interface IWfCategoryService {

    //列表分页查询
    Page<WfCategory> listPage(Long pageNum, Long pageSize, WfCategory query);

    //查询所有，不进行分页
    List<WfCategory> listAll();

    //根据id查询
    WfCategory getById(Long id);

    //根据id删除
    /** 存在模型引用的分类拒绝删除 */
    void deleteById(List<Long> ids);

    //根据id更新
    void updateById(WfCategory wfCategory);

    //根据id新增
    void insert(WfCategory wfCategory);

}
