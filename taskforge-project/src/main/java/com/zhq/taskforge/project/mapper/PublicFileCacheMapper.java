package com.zhq.taskforge.project.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhq.taskforge.project.domain.PublicFileCache;

public interface PublicFileCacheMapper extends BaseMapper<PublicFileCache> {

    @Update("""
            UPDATE pmhub_public_file_cache
               SET hit_count = hit_count + 1,
                   update_time = NOW()
             WHERE file_id = #{fileId}
               AND deleted = 0
            """)
    int incrementHit(@Param("fileId") String fileId);
}
