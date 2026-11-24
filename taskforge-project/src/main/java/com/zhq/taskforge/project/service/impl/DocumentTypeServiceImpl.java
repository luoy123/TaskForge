package com.zhq.taskforge.project.service.impl;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhq.taskforge.common.exception.ServiceException;
import com.zhq.taskforge.common.utils.SecurityUtils;
import com.zhq.taskforge.project.domain.DocumentData;
import com.zhq.taskforge.project.domain.DocumentType;
import com.zhq.taskforge.project.domain.vo.DocumentTypeVO;
import com.zhq.taskforge.project.mapper.DocumentDataMapper;
import com.zhq.taskforge.project.mapper.DocumentTypeMapper;
import com.zhq.taskforge.project.service.IDocumentTypeService;

@Service
public class DocumentTypeServiceImpl implements IDocumentTypeService {

    @Autowired
    private DocumentTypeMapper documentTypeMapper;

    @Autowired
    private DocumentDataMapper documentDataMapper;

    @Override
    public List<DocumentTypeVO> tree(String typeName) {
        // 先拉全量再组树；按名称过滤时保留命中节点及其祖先，避免子节点「断根」
        List<DocumentType> all = documentTypeMapper.selectList(new LambdaQueryWrapper<DocumentType>()
                .orderByAsc(DocumentType::getSort)
                .orderByAsc(DocumentType::getCreatedTime));
        Map<String, DocumentTypeVO> map = new HashMap<>();
        for (DocumentType t : all) {
            map.put(t.getId(), toVo(t));
        }
        List<DocumentTypeVO> roots = new ArrayList<>();
        for (DocumentTypeVO vo : map.values()) {
            String pid = normalizePid(vo.getPid());
            if (!StringUtils.hasText(pid) || !map.containsKey(pid)) {
                roots.add(vo);
            } else {
                map.get(pid).getChildren().add(vo);
            }
        }
        roots.sort(DocumentTypeServiceImpl::compareType);
        for (DocumentTypeVO root : roots) {
            sortChildren(root);
        }
        if (!StringUtils.hasText(typeName)) {
            return roots;
        }
        String keyword = typeName.trim();
        List<DocumentTypeVO> filtered = new ArrayList<>();
        for (DocumentTypeVO root : roots) {
            DocumentTypeVO kept = keepMatchedBranch(root, keyword);
            if (kept != null) {
                filtered.add(kept);
            }
        }
        return filtered;
    }

    /** 保留名称命中的节点及其祖先路径；没命中返回 null */
    private static DocumentTypeVO keepMatchedBranch(DocumentTypeVO node, String keyword) {
        List<DocumentTypeVO> keptChildren = new ArrayList<>();
        if (node.getChildren() != null) {
            for (DocumentTypeVO child : node.getChildren()) {
                DocumentTypeVO kept = keepMatchedBranch(child, keyword);
                if (kept != null) {
                    keptChildren.add(kept);
                }
            }
        }
        boolean selfHit = node.getTypeName() != null && node.getTypeName().contains(keyword);
        if (!selfHit && keptChildren.isEmpty()) {
            return null;
        }
        DocumentTypeVO copy = new DocumentTypeVO();
        copy.setId(node.getId());
        copy.setTypeName(node.getTypeName());
        copy.setPid(node.getPid());
        copy.setSort(node.getSort());
        copy.setJointName(node.getJointName());
        copy.setType(node.getType());
        copy.setCreatedTime(node.getCreatedTime());
        copy.setChildren(keptChildren);
        return copy;
    }

    private static void sortChildren(DocumentTypeVO node) {
        if (node.getChildren() == null || node.getChildren().isEmpty()) {
            return;
        }
        node.getChildren().sort(DocumentTypeServiceImpl::compareType);
        for (DocumentTypeVO child : node.getChildren()) {
            sortChildren(child);
        }
    }

    private static int compareType(DocumentTypeVO a, DocumentTypeVO b) {
        int sa = a.getSort() == null ? 0 : a.getSort();
        int sb = b.getSort() == null ? 0 : b.getSort();
        if (sa != sb) {
            return Integer.compare(sa, sb);
        }
        String ta = a.getCreatedTime() == null ? "" : a.getCreatedTime().toString();
        String tb = b.getCreatedTime() == null ? "" : b.getCreatedTime().toString();
        return ta.compareTo(tb);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void add(DocumentType type) {
        if (type == null || !StringUtils.hasText(type.getTypeName())) {
            throw new ServiceException("类型名称不能为空");
        }
        String pid = normalizePid(type.getPid());
        if (StringUtils.hasText(pid)) {
            DocumentType parent = documentTypeMapper.selectById(pid);
            if (parent == null) {
                throw new ServiceException("父类型不存在");
            }
        } else {
            pid = null;
        }
        assertNameUnique(type.getTypeName(), pid, null);
        LocalDateTime now = LocalDateTime.now();
        String user = SecurityUtils.getUsername();
        type.setId(null);
        type.setPid(pid);
        if (type.getSort() == null) {
            type.setSort(0);
        }
        type.setCreatedBy(user);
        type.setCreatedTime(now);
        type.setUpdatedBy(user);
        type.setUpdatedTime(now);
        documentTypeMapper.insert(type);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void edit(DocumentType type) {
        if (type == null || !StringUtils.hasText(type.getId())) {
            throw new ServiceException("类型ID不能为空");
        }
        if (!StringUtils.hasText(type.getTypeName())) {
            throw new ServiceException("类型名称不能为空");
        }
        DocumentType db = documentTypeMapper.selectById(type.getId());
        if (db == null) {
            throw new ServiceException("文档类型不存在");
        }
        String pid = normalizePid(type.getPid());
        if (StringUtils.hasText(pid)) {
            if (pid.equals(type.getId())) {
                throw new ServiceException("父类型不能是自己");
            }
            DocumentType parent = documentTypeMapper.selectById(pid);
            if (parent == null) {
                throw new ServiceException("父类型不存在");
            }
            if (isDescendant(type.getId(), pid)) {
                throw new ServiceException("不能把父类型设为自己的子节点");
            }
        } else {
            pid = null;
        }
        assertNameUnique(type.getTypeName(), pid, type.getId());
        db.setTypeName(type.getTypeName());
        db.setPid(pid);
        db.setSort(type.getSort() == null ? 0 : type.getSort());
        db.setJointName(type.getJointName());
        db.setType(type.getType());
        db.setUpdatedBy(SecurityUtils.getUsername());
        db.setUpdatedTime(LocalDateTime.now());
        documentTypeMapper.updateById(db);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(String id) {
        if (!StringUtils.hasText(id)) {
            throw new ServiceException("类型ID不能为空");
        }
        DocumentType db = documentTypeMapper.selectById(id);
        if (db == null) {
            throw new ServiceException("文档类型不存在");
        }
        Long children = documentTypeMapper.selectCount(new LambdaQueryWrapper<DocumentType>()
                .eq(DocumentType::getPid, id));
        if (children != null && children > 0) {
            throw new ServiceException("存在子类型，请先删除子节点");
        }
        Long docs = documentDataMapper.selectCount(new LambdaQueryWrapper<DocumentData>()
                .eq(DocumentData::getDocumentTypeId, id)
                .eq(DocumentData::getDeleted, 0));
        if (docs != null && docs > 0) {
            throw new ServiceException("该类型下仍有文档，无法删除");
        }
        documentTypeMapper.deleteById(id);
    }

    private void assertNameUnique(String name, String pid, String excludeId) {
        LambdaQueryWrapper<DocumentType> qw = new LambdaQueryWrapper<DocumentType>()
                .eq(DocumentType::getTypeName, name);
        if (StringUtils.hasText(pid)) {
            qw.eq(DocumentType::getPid, pid);
        } else {
            qw.and(w -> w.isNull(DocumentType::getPid).or().eq(DocumentType::getPid, ""));
        }
        if (StringUtils.hasText(excludeId)) {
            qw.ne(DocumentType::getId, excludeId);
        }
        if (documentTypeMapper.selectCount(qw) > 0) {
            throw new ServiceException("同一父节点下类型名称已存在");
        }
    }

    /** 判断 candidatePid 是否是 rootId 的子孙 */
    private boolean isDescendant(String rootId, String candidatePid) {
        String cur = candidatePid;
        int guard = 0;
        while (StringUtils.hasText(cur) && guard++ < 64) {
            if (rootId.equals(cur)) {
                return true;
            }
            DocumentType t = documentTypeMapper.selectById(cur);
            if (t == null) {
                return false;
            }
            cur = normalizePid(t.getPid());
        }
        return false;
    }

    private static String normalizePid(String pid) {
        if (!StringUtils.hasText(pid) || "0".equals(pid)) {
            return null;
        }
        return pid.trim();
    }

    private static DocumentTypeVO toVo(DocumentType t) {
        DocumentTypeVO vo = new DocumentTypeVO();
        vo.setId(t.getId());
        vo.setTypeName(t.getTypeName());
        vo.setPid(normalizePid(t.getPid()) == null ? "" : t.getPid());
        vo.setSort(t.getSort());
        vo.setJointName(t.getJointName());
        vo.setType(t.getType());
        vo.setCreatedTime(t.getCreatedTime());
        return vo;
    }
}
