package com.zhq.taskforge.system.domain.bo;

import java.util.List;

import lombok.Data;

/**
 * 给某个角色批量绑用户（增量：已有关系跳过，不删其它用户）。
 */
@Data
public class AuthRoleBo {

    private Long roleId;

    private List<Long> userIds;
}
