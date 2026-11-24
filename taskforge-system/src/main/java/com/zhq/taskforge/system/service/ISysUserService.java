package com.zhq.taskforge.system.service;

import java.util.List;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.zhq.taskforge.common.core.domain.entity.SysUser;
import com.zhq.taskforge.system.domain.vo.UserExcelVO;

public interface ISysUserService extends IService<SysUser> {

    public SysUser getUserByName(String name);

    // 查询
    public Page<SysUser> selectUserPage(Long PageNum, Long PageSizes, SysUser sysUser);

    public SysUser selectUserById(Long userId);

    /** 导出用：与列表相同条件，不分页 */
    List<SysUser> selectUserList(SysUser query);

    // 校验
    public boolean checkUserNameUnique(SysUser user);

    public boolean checkPhoneUnique(SysUser user);

    public boolean checkUserAllowed(SysUser user);

    // 写操作
    public void insertUser(SysUser user);

    public SysUser updateUser(SysUser user);

    public void deleteUserByUserIds(List<Long> ids);

    public SysUser updateUserStatus(SysUser user);

    public void resetPwd(SysUser user);

    public boolean checkEmailUnique(SysUser user);

    public int updateProfile(SysUser sysUser);

    /**
     * 个人中心修改密码（不走超管校验）。
     *
     * @return 加密后的新密码哈希，供 Controller 更新 Redis 缓存
     */
    public String updateUserPassword(Long userId, String oldPassword, String newPassword);

    /**
     * 导入用户：不存在则插入（初始密码 sys.user.initPassword）；已存在则只更新昵称和手机。
     */
    String importUser(List<UserExcelVO> rows, String operName);

    List<SysUser> selectAllocatedList(Long roleId, String userName);

    List<SysUser> selectUnallocatedList(Long roleId, String userName);

    /** 给角色增量绑定用户；已有关系跳过 */
    void insertAuthUsers(Long roleId, List<Long> userIds);

    void updateUserAvatar(Long userId, String avatar);

    /** 自助注册（默认角色 REGISTER_DEFAULT_ROLE_ID） */
    void registerUser(SysUser user);
}
