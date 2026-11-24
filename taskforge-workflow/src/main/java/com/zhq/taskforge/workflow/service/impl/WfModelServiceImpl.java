package com.zhq.taskforge.workflow.service.impl;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

import org.flowable.bpmn.model.BpmnModel;
import org.flowable.engine.repository.Deployment;
import org.flowable.engine.repository.Model;
import org.flowable.engine.repository.ModelQuery;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.common.exception.ServiceException;
import com.zhq.taskforge.common.utils.SecurityUtils;
import com.zhq.taskforge.workflow.domain.WfCategory;
import com.zhq.taskforge.workflow.domain.WfModelDeploy;
import com.zhq.taskforge.workflow.domain.bo.WfModelBo;
import com.zhq.taskforge.workflow.domain.vo.WfModelVo;
import com.zhq.taskforge.workflow.factory.FlowServiceFactory;
import com.zhq.taskforge.workflow.mapper.WfCategoryMapper;
import com.zhq.taskforge.workflow.mapper.WfModelDeployMapper;
import com.zhq.taskforge.workflow.service.IWfDeployFormService;
import com.zhq.taskforge.workflow.service.IWfModelService;
import com.zhq.taskforge.workflow.utils.BpmnUtils;


@Service 
public class WfModelServiceImpl extends FlowServiceFactory implements  IWfModelService{

    public static final int NOT_DEPLOYED = 0;
    public static final int DEPLOYED = 1;

    @Autowired
    private WfModelDeployMapper wfModelDeployMapper;

    @Autowired
    private WfCategoryMapper wfCategoryMapper;

    @Autowired
    private IWfDeployFormService wfDeployFormService;

    @Override
    public Page<WfModelVo> list(Long pageNum, Long pageSize, WfModelBo query) {
       //1.模型存在Flowable中的act_re_model表中，所以无法直接用mybatis-plus表中，需要手动的查询 + 拼接。
       ModelQuery modelQuery = repositoryService.createModelQuery().latestVersion().orderByCreateTime().desc();
       //2.拼接分类名
       if(StringUtils.hasText(query.getModelName())){
        modelQuery.modelNameLike("%" + query.getModelName() + "%");
       }
       //3.拼接分类名称
       if(StringUtils.hasText(query.getCategory())){
        modelQuery.modelCategory(query.getCategory());
       }
       //4.调用一次count拿到总数，为0则直接返回，否则进行一次查询
       Page<WfModelVo> page = new Page<WfModelVo>(pageNum,pageSize);
       long count = modelQuery.count();
       page.setTotal(count);
       if(count == 0){
        return page;
       }
       //5.调用查询
       int offset = (int)((pageNum-1) * pageSize);
       List<Model> modelPage = modelQuery.listPage( offset, pageSize.intValue());
       //6.转化成vo对象
       page.setRecords(modelPage.stream().map(this::toVo).collect(Collectors.toList()));
       return page;
    }

    @Override
    public WfModelVo getModel(String modelId) {
        //1.查询模型基本信息
       Model model =  getModelOrThrow(modelId);

        //2.转成vo对象，同时获取xml字节数组
        WfModelVo modelVo = toVo(model);
        byte[] source = repositoryService.getModelEditorSource(modelId);
        modelVo.setBpmnxml(source == null ? null : new String(source, StandardCharsets.UTF_8));
        return modelVo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String save(WfModelBo bo) {
        BpmnModel bpmnModel = BpmnUtils.parse(bo.getBpmnXml());
        String processKey = bpmnModel.getMainProcess().getId();
        String processName = bpmnModel.getMainProcess().getName();
        checkCategory(bo.getCategory());

        Model model;
        if(StringUtils.hasText(bo.getModelId())){
            model = getModelOrThrow(bo.getModelId());
            if(!model.getKey().equals(processKey)){
                throw new ServiceException("流程标识不能修改：原来是 " + model.getKey() + "，XML 里是 " + processKey);
            }
        }else{
            if (repositoryService.createModelQuery().modelKey(processKey).count() > 0) {
                throw new ServiceException("流程标识 " + processKey + " 已有模型，请带上 modelId 更新");
            }
            model = repositoryService.newModel();
            model.setKey(processKey);
            model.setVersion(1);
        }

            String name = StringUtils.hasText(bo.getModelName()) ? bo.getModelName() : processName;
        if (!StringUtils.hasText(name)) {
            throw new ServiceException("模型名称不能为空（也可以在 XML 的 process 上写 name）");
        }
        model.setName(name);
        model.setCategory(bo.getCategory());
        model.setMetaInfo(bo.getDescription());
        repositoryService.saveModel(model);
        repositoryService.addModelEditorSource(model.getId(), bo.getBpmnXml().getBytes(StandardCharsets.UTF_8));
        markDeployed(model.getId(), NOT_DEPLOYED);
        return model.getId();
    
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String deploy(String modelId) {
        // 1. 模型必须存在，且已经保存过 XML
        Model model = getModelOrThrow(modelId);
        byte[] source = repositoryService.getModelEditorSource(modelId);
        if (source == null || source.length == 0) {
            throw new ServiceException("模型还没有保存 XML");
        }

        // 2. 先解析一遍，确认 XML 合法；后面写表单快照也要用
        BpmnModel bpmnModel = BpmnUtils.parse(new String(source, StandardCharsets.UTF_8));

        // 3. 资源名必须以 .bpmn20.xml 结尾，否则 Flowable 不当它是流程文件
        Deployment deployment = repositoryService.createDeployment()
                .name(model.getName())
                .key(model.getKey())
                .category(model.getCategory())
                .addBytes(model.getKey() + ".bpmn20.xml", source)
                .deploy();

        // 4. 回写模型上的 deploymentId，并把我们自己的关联表标成已部署
        model.setDeploymentId(deployment.getId());
        repositoryService.saveModel(model);
        markDeployed(modelId, DEPLOYED);

        // 5. 扫描节点上的 formKey，把表单内容快照进 pmhub_wf_deploy_form
        wfDeployFormService.saveDeployForms(deployment.getId(), bpmnModel);
        return deployment.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(List<String> ids) {
        for (String modelId : ids) {
            Model model = getModelOrThrow(modelId);
            // 已有流程定义（部署过）就不能删模型，先去部署管理删部署
            long definitions = repositoryService.createProcessDefinitionQuery()
                    .processDefinitionKey(model.getKey())
                    .count();
            if (definitions > 0) {
                throw new ServiceException("模型 " + model.getKey() + " 已有部署版本，请先在部署管理里删除");
            }
            repositoryService.deleteModel(modelId);
            wfModelDeployMapper.delete(new LambdaQueryWrapper<WfModelDeploy>()
                    .eq(WfModelDeploy::getModelId, modelId));
        }
    }

    /**
     * 更新 / 插入 pmhub_wf_model_deploy 的 deployed 标记。
     * save 后标 0，deploy 后标 1。
     */
    private void markDeployed(String modelId, int deployed) {
        String username = SecurityUtils.getUsername();
        LocalDateTime now = LocalDateTime.now();
        WfModelDeploy record = wfModelDeployMapper.selectOne(new LambdaQueryWrapper<WfModelDeploy>()
                .eq(WfModelDeploy::getModelId, modelId)
                .last("limit 1"));
        if (record == null) {
            record = new WfModelDeploy();
            record.setModelId(modelId);
            record.setDeployed(deployed);
            record.setCreatedBy(username);
            record.setCreatedTime(now);
            record.setUpdatedBy(username);
            record.setUpdatedTime(now);
            wfModelDeployMapper.insert(record);
        } else {
            record.setDeployed(deployed);
            record.setUpdatedBy(username);
            record.setUpdatedTime(now);
            wfModelDeployMapper.updateById(record);
        }
    }

    private Model getModelOrThrow(String modelId){
        Model model = repositoryService.getModel(modelId);
        if(model == null){
            throw new ServiceException("流程模型不存在");
        }
        return model;
    }

    /** 分类编码必须在 pmhub_wf_category 里存在（Flowable 的 category 存的是 code） */
    private void checkCategory(String code) {
        if (!StringUtils.hasText(code)) {
            throw new ServiceException("请选择流程分类");
        }
        Long count = wfCategoryMapper.selectCount(new LambdaQueryWrapper<WfCategory>()
                .eq(WfCategory::getCode, code));
        if (count == 0) {
            throw new ServiceException("流程分类不存在：" + code);
        }
    }

    private WfModelVo toVo(Model model){
        WfModelVo vo = new WfModelVo();
        vo.setModelId(model.getId());
        vo.setModelKey(model.getKey());
        vo.setModelName(model.getName());
        vo.setCategory(model.getCategory());
        vo.setDescription(model.getMetaInfo());
        vo.setVersion(model.getVersion());
        vo.setCreateTime(model.getCreateTime());
        vo.setLastUpdateTime(model.getLastUpdateTime());

        
        WfModelDeploy record = wfModelDeployMapper.selectOne(new LambdaQueryWrapper<WfModelDeploy>()
                .eq(WfModelDeploy::getModelId, model.getId())
                .last("limit 1"));
        vo.setDeployed(record != null && Integer.valueOf(DEPLOYED).equals(record.getDeployed()));
        return vo;
    }

}
