package com.zhq.taskforge.project.service.impl;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.common.exception.ServiceException;
import com.zhq.taskforge.common.utils.SecurityUtils;
import com.zhq.taskforge.project.domain.DocumentData;
import com.zhq.taskforge.project.domain.DocumentType;
import com.zhq.taskforge.project.domain.Project;
import com.zhq.taskforge.project.domain.ProjectFile;
import com.zhq.taskforge.project.domain.vo.DocumentDataQueryVO;
import com.zhq.taskforge.project.domain.vo.DocumentDataVO;
import com.zhq.taskforge.project.mapper.DocumentDataMapper;
import com.zhq.taskforge.project.mapper.DocumentTypeMapper;
import com.zhq.taskforge.project.mapper.ProjectFileMapper;
import com.zhq.taskforge.project.mapper.ProjectMapper;
import com.zhq.taskforge.project.service.IDocumentDataService;

@Service
public class DocumentDataServiceImpl implements IDocumentDataService {

    private static final String DEFAULT_TYPE = "project";

    @Autowired
    private DocumentDataMapper documentDataMapper;

    @Autowired
    private DocumentTypeMapper documentTypeMapper;

    @Autowired
    private ProjectMapper projectMapper;

    @Autowired
    private ProjectFileMapper projectFileMapper;

    @Override
    public Page<DocumentDataVO> list(DocumentDataQueryVO query) {
        long pageNum = query.getPageNum() == null ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() == null ? 10L : query.getPageSize();
        LambdaQueryWrapper<DocumentData> qw = new LambdaQueryWrapper<DocumentData>()
                .eq(DocumentData::getDeleted, 0)
                .eq(StringUtils.hasText(query.getProjectId()), DocumentData::getProjectId, query.getProjectId())
                .eq(StringUtils.hasText(query.getDocumentTypeId()), DocumentData::getDocumentTypeId,
                        query.getDocumentTypeId())
                .like(StringUtils.hasText(query.getDocumentName()), DocumentData::getDocumentName,
                        query.getDocumentName())
                .orderByDesc(DocumentData::getCreatedTime);
        Page<DocumentData> page = documentDataMapper.selectPage(new Page<>(pageNum, pageSize), qw);
        Page<DocumentDataVO> result = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        result.setRecords(toVoList(page.getRecords()));
        return result;
    }

    @Override
    public DocumentDataVO detail(String id) {
        List<DocumentDataVO> one = toVoList(List.of(requireData(id)));
        return one.isEmpty() ? null : one.get(0);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void add(DocumentData data) {
        validateRequired(data);
        DocumentType type = requireType(data.getDocumentTypeId());
        requireProject(data.getProjectId());
        assertFileBelongs(data.getFileId(), data.getProjectId());

        LocalDateTime now = LocalDateTime.now();
        String user = SecurityUtils.getUsername();
        data.setId(null);
        data.setDeleted(0);
        data.setAudited(data.getAudited() == null ? Boolean.FALSE : data.getAudited());
        if (!StringUtils.hasText(data.getType())) {
            data.setType(DEFAULT_TYPE);
        }
        if (data.getSort() == null) {
            data.setSort(0);
        }
        data.setDocumentType(type.getTypeName());
        data.setCreatedBy(user);
        data.setCreatedTime(now);
        data.setUpdatedBy(user);
        data.setUpdatedTime(now);
        documentDataMapper.insert(data);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void edit(DocumentData data) {
        if (data == null || !StringUtils.hasText(data.getId())) {
            throw new ServiceException("文档ID不能为空");
        }
        DocumentData db = requireData(data.getId());
        validateRequired(data);
        DocumentType type = requireType(data.getDocumentTypeId());
        requireProject(data.getProjectId());
        assertFileBelongs(data.getFileId(), data.getProjectId());

        db.setDocumentName(data.getDocumentName());
        db.setDocumentTypeId(data.getDocumentTypeId());
        db.setDocumentType(type.getTypeName());
        db.setProjectId(data.getProjectId());
        db.setContent(data.getContent());
        db.setFileId(StringUtils.hasText(data.getFileId()) ? data.getFileId() : null);
        db.setSort(data.getSort() == null ? 0 : data.getSort());
        if (StringUtils.hasText(data.getType())) {
            db.setType(data.getType());
        }
        db.setUpdatedBy(SecurityUtils.getUsername());
        db.setUpdatedTime(LocalDateTime.now());
        documentDataMapper.updateById(db);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的文档");
        }
        // 全局 logic-delete-field=deleted：须用 deleteById，updateById 改不了 deleted
        for (String id : ids) {
            requireData(id);
            documentDataMapper.deleteById(id);
        }
    }

    private void validateRequired(DocumentData data) {
        if (data == null) {
            throw new ServiceException("参数不能为空");
        }
        if (!StringUtils.hasText(data.getDocumentName())) {
            throw new ServiceException("文档标题不能为空");
        }
        if (!StringUtils.hasText(data.getDocumentTypeId())) {
            throw new ServiceException("文档类型不能为空");
        }
        if (!StringUtils.hasText(data.getProjectId())) {
            throw new ServiceException("项目不能为空");
        }
    }

    private DocumentData requireData(String id) {
        DocumentData d = documentDataMapper.selectById(id);
        if (d == null || Integer.valueOf(1).equals(d.getDeleted())) {
            throw new ServiceException("文档不存在");
        }
        return d;
    }

    private DocumentType requireType(String typeId) {
        DocumentType t = documentTypeMapper.selectById(typeId);
        if (t == null) {
            throw new ServiceException("文档类型不存在");
        }
        return t;
    }

    private void requireProject(String projectId) {
        Project p = projectMapper.selectById(projectId);
        if (p == null || Integer.valueOf(1).equals(p.getDeleted())) {
            throw new ServiceException("项目不存在");
        }
    }

    private void assertFileBelongs(String fileId, String projectId) {
        if (!StringUtils.hasText(fileId)) {
            return;
        }
        ProjectFile file = projectFileMapper.selectById(fileId);
        if (file == null || Integer.valueOf(1).equals(file.getDeleted())) {
            throw new ServiceException("关联附件不存在");
        }
        if (!projectId.equals(file.getProjectId())) {
            throw new ServiceException("附件必须属于同一项目");
        }
    }

    /** 批量补项目名 / 附件名 / 类型名，避免列表 N+1 */
    private List<DocumentDataVO> toVoList(List<DocumentData> list) {
        List<DocumentDataVO> rows = new ArrayList<>();
        if (list == null || list.isEmpty()) {
            return rows;
        }
        Set<String> projectIds = new HashSet<>();
        Set<String> fileIds = new HashSet<>();
        Set<String> typeIds = new HashSet<>();
        for (DocumentData d : list) {
            if (StringUtils.hasText(d.getProjectId())) {
                projectIds.add(d.getProjectId());
            }
            if (StringUtils.hasText(d.getFileId())) {
                fileIds.add(d.getFileId());
            }
            if (!StringUtils.hasText(d.getDocumentType()) && StringUtils.hasText(d.getDocumentTypeId())) {
                typeIds.add(d.getDocumentTypeId());
            }
        }
        Map<String, String> projectNames = new HashMap<>();
        if (!projectIds.isEmpty()) {
            for (Project p : projectMapper.selectBatchIds(projectIds)) {
                if (p != null) {
                    projectNames.put(p.getId(), p.getProjectName());
                }
            }
        }
        Map<String, String> fileNames = new HashMap<>();
        if (!fileIds.isEmpty()) {
            for (ProjectFile f : projectFileMapper.selectBatchIds(fileIds)) {
                if (f != null && !Integer.valueOf(1).equals(f.getDeleted())) {
                    fileNames.put(f.getId(), f.getFileName());
                }
            }
        }
        Map<String, String> typeNames = new HashMap<>();
        if (!typeIds.isEmpty()) {
            for (DocumentType t : documentTypeMapper.selectBatchIds(typeIds)) {
                if (t != null) {
                    typeNames.put(t.getId(), t.getTypeName());
                }
            }
        }
        for (DocumentData d : list) {
            DocumentDataVO vo = new DocumentDataVO();
            vo.setId(d.getId());
            vo.setDocumentName(d.getDocumentName());
            vo.setDocumentTypeId(d.getDocumentTypeId());
            vo.setDocumentTypeName(StringUtils.hasText(d.getDocumentType())
                    ? d.getDocumentType()
                    : typeNames.get(d.getDocumentTypeId()));
            vo.setProjectId(d.getProjectId());
            vo.setProjectName(projectNames.get(d.getProjectId()));
            vo.setContent(d.getContent());
            vo.setFileId(d.getFileId());
            vo.setFileName(fileNames.get(d.getFileId()));
            vo.setSort(d.getSort());
            vo.setType(d.getType());
            vo.setCreatedTime(d.getCreatedTime());
            vo.setUpdatedTime(d.getUpdatedTime());
            rows.add(vo);
        }
        return rows;
    }
}
