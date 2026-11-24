package com.zhq.taskforge.workflow.service.impl;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.common.exception.ServiceException;
import com.zhq.taskforge.common.utils.SecurityUtils;
import com.zhq.taskforge.workflow.domain.WfCategory;
import com.zhq.taskforge.workflow.factory.FlowServiceFactory;
import com.zhq.taskforge.workflow.mapper.WfCategoryMapper;
import com.zhq.taskforge.workflow.service.IWfCategoryService;

@Service 
public class WfCategoryServiceImpl extends FlowServiceFactory
implements IWfCategoryService {

    @Autowired 
    private WfCategoryMapper categoryMapper;

    @Override
    public Page<WfCategory> listPage(Long pageNum, Long pageSize, WfCategory query) {
        LambdaQueryWrapper<WfCategory> qw = new LambdaQueryWrapper<WfCategory>()
        .like(StringUtils.hasText(query.getCategoryName()),WfCategory::getCategoryName,query.getCategoryName())
        .eq(StringUtils.hasText(query.getCode()),WfCategory::getCode,query.getCode())
        .orderByAsc(WfCategory::getCategoryId);
       return  categoryMapper.selectPage(new Page<>(pageNum,pageSize), qw);
    }

    @Override
    public List<WfCategory> listAll() {
        LambdaQueryWrapper<WfCategory> qw = new LambdaQueryWrapper<WfCategory>()
        .orderByAsc(WfCategory::getCategoryId);

        return categoryMapper.selectList(qw);
    }

    @Override
    public WfCategory getById(Long id) {
        WfCategory selectById = categoryMapper.selectById(id);
        if(selectById == null){
            throw new ServiceException("分类为空");
        }
        return selectById;
     
    }

    @Override
    public void deleteById(List<Long> ids) {
        //note:当前分类下存在模型则无法进行删除

        //1.查询所有分类
        List<WfCategory> selectBatchIds = categoryMapper.selectBatchIds(ids);
        for(WfCategory category : selectBatchIds){
            Long count = countModles(category.getCode());
            if(count > 0){
                throw new ServiceException("分类[" + category.getCategoryName() + "]下还有" + count + " 个模型，无法进行删除");
            }
        }
        categoryMapper.deleteBatchIds(ids);
    }

    @Override
    public void updateById(WfCategory wfCategory) {
      //1.检查分类的id不能为空
      if(wfCategory.getCategoryId() == null){
        throw new ServiceException("分类id不能为空");
      }
      //2.检查分类的名称以及code,
      //因为新增方法也需要调用这个方法，所以这里只又分类名称以及code的校验，因为新增的时候是还没有categorId的，是通过雪花算法来进行生成的。
      checkRequired(wfCategory);
      //3.检查分类下是否存在模型
      WfCategory old = getById(wfCategory.getCategoryId());
      //3.1检查编码是否相同
      if(!old.getCode().equals(wfCategory.getCode())){
        if(countModles(old.getCode()) > 0){
            throw new ServiceException("分类[" + old.getCategoryName() + "]下还有模型，无法进行修改");
        }
        checkCodeUnique(wfCategory.getCategoryId(), wfCategory.getCode());
      }
      //4.分装对象
      WfCategory category = new WfCategory();
      category.setCategoryId(wfCategory.getCategoryId());
      category.setCategoryName(wfCategory.getCategoryName());
      category.setCode(wfCategory.getCode());
      category.setRemark(wfCategory.getRemark());
      category.setUpdateBy(SecurityUtils.getUsername());
      category.setUpdateTime(LocalDateTime.now());
      //再updateById中，主键永远不会被当成要修改的值，会放在where后作为查询条件。
      categoryMapper.updateById(category);
    }

    @Override
    public void insert(WfCategory wfCategory) {
        //查询分类名称以及分类code是否存在
        checkRequired(wfCategory);
        //查询分类编码的唯一性
        checkCodeUnique(null,wfCategory.getCode());

        //我们这里传递一个null,防止前端传递了无用的参数，这里会自动采用雪花算法自动生成主键并插入
        wfCategory.setCategoryId(null);
        wfCategory.setCreateBy(SecurityUtils.getUsername());
        wfCategory.setCreateTime(LocalDateTime.now());
        categoryMapper.insert(wfCategory);
    }


    private Long countModles(String code){
        return repositoryService.createModelQuery().modelCategory(code).count();
    }

    private void checkRequired(WfCategory category){
        //hasText：
        // 返回false:null,"",空白字符串（"/t,/n）等这类也算。
        //返回true: 长度大于，不为"",不为空白字符，需要满足这三个条件
        if(!StringUtils.hasText(category.getCategoryName())){
            throw new ServiceException("分类名称不能为空");
        }
        if(!StringUtils.hasText(category.getCode())){
            throw new ServiceException("分类编码不能为空");
        }
    }

    private void checkCodeUnique(Long selfId,String code){
        WfCategory exists = categoryMapper.selectOne(
            new LambdaQueryWrapper<WfCategory>()
            .eq(WfCategory::getCode,code)
            .last("limit 1"));
        
        if(exists != null && !exists.getCategoryId().equals(selfId)){
            throw new ServiceException("分类编码【" + code + "]已经存在");
        }
    }

}
