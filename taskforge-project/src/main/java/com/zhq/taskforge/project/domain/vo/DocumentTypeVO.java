package com.zhq.taskforge.project.domain.vo;

import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;

import lombok.Data;

@Data
public class DocumentTypeVO {

    private String id;

    private String typeName;

    /** 父节点，空串表示根 */
    private String pid;

    private Integer sort;

    private String jointName;

    private String type;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private java.time.LocalDateTime createdTime;

    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private List<DocumentTypeVO> children = new ArrayList<>();
}
