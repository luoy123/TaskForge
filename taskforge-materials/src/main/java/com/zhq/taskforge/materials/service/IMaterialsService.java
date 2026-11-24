package com.zhq.taskforge.materials.service;

import java.util.List;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.materials.domain.Materials;
import com.zhq.taskforge.materials.domain.vo.MaterialsExcelVO;
import com.zhq.taskforge.materials.domain.vo.MaterialsQueryVO;

public interface IMaterialsService {

    Page<Materials> list(MaterialsQueryVO query);

    Materials detail(String id);

    void add(Materials materials);

    void edit(Materials materials);

    void remove(List<String> ids);

    List<MaterialsExcelVO> exportList(MaterialsQueryVO query);

    String importData(List<MaterialsExcelVO> rows, String operName);
}
