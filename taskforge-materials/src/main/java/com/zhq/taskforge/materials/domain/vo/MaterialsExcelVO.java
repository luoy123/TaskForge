package com.zhq.taskforge.materials.domain.vo;

import java.math.BigDecimal;

import com.alibaba.excel.annotation.ExcelProperty;

import lombok.Data;

@Data
public class MaterialsExcelVO {

    @ExcelProperty("编码")
    private Integer code;

    @ExcelProperty("物料名称")
    private String materialsName;

    @ExcelProperty("类别ID")
    private String materialsTypeId;

    @ExcelProperty("规格")
    private String norms;

    @ExcelProperty("型号")
    private String model;

    @ExcelProperty("单位")
    private String unit;

    @ExcelProperty("单价")
    private BigDecimal unitPrice;

    @ExcelProperty("库存")
    private BigDecimal baseStorehouseCount;

    @ExcelProperty("零件编码")
    private String partCode;

    @ExcelProperty("备注")
    private String remarks;
}
