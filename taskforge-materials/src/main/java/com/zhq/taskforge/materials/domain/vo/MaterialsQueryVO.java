package com.zhq.taskforge.materials.domain.vo;

import lombok.Data;

@Data
public class MaterialsQueryVO {

    private Long pageNum = 1L;

    private Long pageSize = 10L;

    private String materialsName;

    private Integer code;
}
