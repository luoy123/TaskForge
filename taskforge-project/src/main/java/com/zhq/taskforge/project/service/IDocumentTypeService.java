package com.zhq.taskforge.project.service;

import java.util.List;

import com.zhq.taskforge.project.domain.DocumentType;
import com.zhq.taskforge.project.domain.vo.DocumentTypeVO;

public interface IDocumentTypeService {

    /** 树形列表（含 children） */
    List<DocumentTypeVO> tree(String typeName);

    void add(DocumentType type);

    void edit(DocumentType type);

    void remove(String id);
}
