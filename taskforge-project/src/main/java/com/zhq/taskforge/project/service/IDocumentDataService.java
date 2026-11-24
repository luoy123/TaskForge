package com.zhq.taskforge.project.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.project.domain.DocumentData;
import com.zhq.taskforge.project.domain.vo.DocumentDataQueryVO;
import com.zhq.taskforge.project.domain.vo.DocumentDataVO;

public interface IDocumentDataService {

    Page<DocumentDataVO> list(DocumentDataQueryVO query);

    DocumentDataVO detail(String id);

    void add(DocumentData data);

    void edit(DocumentData data);

    void remove(java.util.List<String> ids);
}
