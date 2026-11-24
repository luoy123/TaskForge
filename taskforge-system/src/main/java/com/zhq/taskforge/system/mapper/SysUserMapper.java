package com.zhq.taskforge.system.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhq.taskforge.common.core.domain.entity.SysUser;

@Mapper
public interface SysUserMapper extends BaseMapper<SysUser> {

    /** 已拥有 roleId 的用户 */
    List<SysUser> selectAllocatedList(@Param("roleId") Long roleId, @Param("userName") String userName);

    /** 尚未拥有 roleId 的用户 */
    List<SysUser> selectUnallocatedList(@Param("roleId") Long roleId, @Param("userName") String userName);
}
