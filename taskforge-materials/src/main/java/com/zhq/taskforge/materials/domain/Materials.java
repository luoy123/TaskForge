package com.zhq.taskforge.materials.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

import lombok.Data;

/**
 * 物料明细，表 pmhub_materials。
 * <p>
 * baseStorehouseCount：表注释为「期初库存」；Sprint R 报废审批通过时按该字段扣减（当当前库存用）。
 */
@Data
@TableName("pmhub_materials")
public class Materials {

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    /** 流水编号；与 materialsTypeId 联合唯一 */
    private Integer code;

    private String materialsName;

    private String projectId;

    /** 物料类别 id，表 NOT NULL */
    private String materialsTypeId;

    private String norms;

    private String model;

    private String unit;

    private BigDecimal unitPrice;

    private String color;

    private String weight;

    private Integer qualityGuaranteePeriod;

    /** 是否有批号 */
    private Integer lotNumber;

    /**
     * 库存数量（当当前可扣库存用）。
     * 报废通过：本字段 -= scrapQty；不足则拒绝扣减。
     */
    private BigDecimal baseStorehouseCount;

    private String remarks;

    private String partCode;

    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    /** 0 未删 / 1 已删（表字段，软删手写，勿依赖全局 @TableLogic） */
    private Integer deleted;
}
