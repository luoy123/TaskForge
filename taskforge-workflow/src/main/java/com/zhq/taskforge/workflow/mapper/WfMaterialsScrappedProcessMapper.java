package com.zhq.taskforge.workflow.mapper;

import java.math.BigDecimal;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhq.taskforge.workflow.domain.WfMaterialsScrappedProcess;

@Mapper
public interface WfMaterialsScrappedProcessMapper extends BaseMapper<WfMaterialsScrappedProcess> {

    /** 库存足够才扣；返回 0 表示不足或不存在 */
    @Update("""
            UPDATE pmhub_materials
               SET base_storehouse_count = base_storehouse_count - #{qty},
                   update_by = #{updateBy},
                   update_time = NOW()
             WHERE id = #{id}
               AND deleted = 0
               AND base_storehouse_count >= #{qty}
            """)
    int decreaseStock(@Param("id") String id,
            @Param("qty") BigDecimal qty,
            @Param("updateBy") String updateBy);
}
