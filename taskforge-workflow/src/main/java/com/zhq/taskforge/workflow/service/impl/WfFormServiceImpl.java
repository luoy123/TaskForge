package com.zhq.taskforge.workflow.service.impl;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.common.exception.ServiceException;
import com.zhq.taskforge.common.utils.SecurityUtils;
import com.zhq.taskforge.workflow.domain.WfForm;
import com.zhq.taskforge.workflow.mapper.WfFormMapper;
import com.zhq.taskforge.workflow.service.IWfFormService;


@Service 
public class WfFormServiceImpl implements IWfFormService{

    @Autowired 
    private WfFormMapper wfFormMapper;

    @Override
    public Page<WfForm> list(Long pageNum, Long pageSize, WfForm wfForm) {

        //1.除了 content 列，其他列都查，列表不拉 longtext
       LambdaQueryWrapper<WfForm> qw =  new LambdaQueryWrapper<WfForm>()
        .select(WfForm.class, field -> !"content".equals(field.getColumn()))
        .like(StringUtils.hasText(wfForm.getFormName()), WfForm::getFormName, wfForm.getFormName())
        .orderByDesc(WfForm::getCreateTime);

      return wfFormMapper.selectPage(new Page<>(pageNum,pageSize), qw);
    }

    @Override
    public WfForm getById(Long formId) {
       WfForm form = wfFormMapper.selectById(formId);
       if(form == null){
        throw new ServiceException("表单不存在");
       }
       return form;
    }

    @Override
    public void add(WfForm wfForm) {
       checkForm(wfForm);

       wfForm.setFormId(null);
       wfForm.setCreateBy(SecurityUtils.getUsername());
       wfForm.setCreateTime(LocalDateTime.now());
        
       wfFormMapper.insert(wfForm);
    }

    @Override
    public void edit(WfForm wfForm) {
        //1.检查id
        if(wfForm.getFormId() == null){
            throw new ServiceException("表单id不能为空");
        }
        checkForm(wfForm);
        getById(wfForm.getFormId());

        //2.封装对象
        WfForm form = new WfForm();
        form.setFormId(wfForm.getFormId());
        form.setContent(wfForm.getContent());
        form.setFormName(wfForm.getFormName());
        form.setRemark(wfForm.getRemark());
        form.setUpdateBy(SecurityUtils.getUsername());
        form.setUpdateTime(LocalDateTime.now());
        wfFormMapper.updateById(form);
    }

    @Override
    public void delete(List<Long> formIds) {
        wfFormMapper.deleteBatchIds(formIds);
    }

    private void checkForm(WfForm wfForm){
        if(!StringUtils.hasText(wfForm.getFormName())){
            throw new ServiceException("表单名称不能为空");
        }
        if(!StringUtils.hasText(wfForm.getContent()) || !JSON.isValid(wfForm.getContent())){
            throw new ServiceException("表单内容必须是合法的JSON");
        }
    }
}
