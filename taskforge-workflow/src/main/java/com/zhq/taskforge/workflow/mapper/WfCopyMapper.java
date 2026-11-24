package com.zhq.taskforge.workflow.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhq.taskforge.workflow.domain.WfCopy;

@Mapper
public interface WfCopyMapper extends BaseMapper<WfCopy> {

    @Select("select count(1) from sys_user where user_id = #{userId} and del_flag = '0'")
    int countUser(@Param("userId") Long userId);

    @Select("select nick_name from sys_user where user_id = #{userId} and del_flag = '0'")
    String selectNickName(@Param("userId") Long userId);
}
