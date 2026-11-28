package com.zhq.taskforge.system.service.impl;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.zhq.taskforge.common.annotation.DataScope;
import com.zhq.taskforge.common.core.domain.entity.SysUser;
import com.zhq.taskforge.common.datascope.DataScopeContext;
import com.zhq.taskforge.common.exception.ServiceException;
import com.zhq.taskforge.common.utils.SecurityUtils;
import com.zhq.taskforge.common.utils.StringUtils;
import com.zhq.taskforge.system.domain.SysUserRole;
import com.zhq.taskforge.system.domain.vo.UserExcelVO;
import com.zhq.taskforge.system.mapper.SysUserMapper;
import com.zhq.taskforge.system.mapper.SysUserRoleMapper;
import com.zhq.taskforge.system.service.ISysUserService;

@Service
public class SysUserServiceImpl
        extends ServiceImpl<SysUserMapper, SysUser>
        implements ISysUserService {

    /** 自助注册默认角色（库中「普通角色」） */
    public static final Long REGISTER_DEFAULT_ROLE_ID = 2L;

    private final SysConfigServiceImpl sysConfigServiceImpl;

    private final SysRoleServiceImpl sysRoleServiceImpl;

    @Autowired
    SysUserMapper sysUserMapper;

    @Autowired
    SysUserRoleMapper sysUserRoleMapper;

    SysUserServiceImpl(SysRoleServiceImpl sysRoleServiceImpl, SysConfigServiceImpl sysConfigServiceImpl) {
        this.sysRoleServiceImpl = sysRoleServiceImpl;
        this.sysConfigServiceImpl = sysConfigServiceImpl;
    }

    @Override
    public SysUser getUserByName(String name) {
        return this.lambdaQuery().eq(SysUser::getUserName, name).one();
    }

    @Override
    @DataScope(deptAlias = "",userAlias ="",permission = "system:user:list")
    public Page<SysUser> selectUserPage(Long PageNum, Long PageSizes, SysUser sysUser) {
        Page<SysUser> page = new Page<>(PageNum, PageSizes);
        LambdaQueryWrapper<SysUser> qw = new LambdaQueryWrapper<>();
        String scope = DataScopeContext.get();
        if(StringUtils.isNotEmpty(scope)){
            qw.apply(scope);
        }

        if (sysUser != null) {
            boolean hasUserName = StringUtils.isNotEmpty(sysUser.getUserName());
            boolean hasNickName = StringUtils.isNotEmpty(sysUser.getNickName());
            if (hasUserName && hasNickName && sysUser.getUserName().equals(sysUser.getNickName())) {
                // 统一关键词搜索：同时匹配登录名或中文昵称（供拉成员/选审批人/转办弹窗使用）
                String kw = sysUser.getUserName();
                qw.and(w -> w.like(SysUser::getUserName, kw).or().like(SysUser::getNickName, kw));
            } else {
                if (hasUserName) {
                    qw.like(SysUser::getUserName, sysUser.getUserName());
                }
                if (hasNickName) {
                    qw.like(SysUser::getNickName, sysUser.getNickName());
                }
            }
            // 根据状态查询
            if (sysUser.getStatus() != null) {
                qw.eq(SysUser::getStatus, sysUser.getStatus());
            }
            // 根据部门查询
            if (sysUser.getDeptId() != null) {
                qw.eq(SysUser::getDeptId, sysUser.getDeptId());
            }
        }

        qw.orderByDesc(SysUser::getCreateTime);
        Page<SysUser> selectPage = sysUserMapper.selectPage(page, qw);
        selectPage.getRecords().forEach(u -> u.setPassword(null));
        return selectPage;
    }

    @Override
    public boolean checkUserNameUnique(SysUser user) {
        LambdaQueryWrapper<SysUser> qw = new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUserName, user.getUserName());
        if (user.getUserId() != null) {
            qw.ne(SysUser::getUserId, user.getUserId());
        }
        return sysUserMapper.selectCount(qw) == 0;
    }

    @Override
    public boolean checkPhoneUnique(SysUser user) {
        if (!StringUtils.isNotEmpty(user.getPhonenumber())) {
            return true;
        }
        LambdaQueryWrapper<SysUser> qw = new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getPhonenumber, user.getPhonenumber());
        if (user.getUserId() != null) {
            qw.ne(SysUser::getUserId, user.getUserId());
        }
        return sysUserMapper.selectCount(qw) == 0;
    }

    @Override
    public boolean checkUserAllowed(SysUser user) {
        // 无法对超级管理员进行操作
        if (user.getUserId() != null && user.getUserId() == 1L) {
            throw new ServiceException("无法对super admin 进行操作");
        }
        return true;
    }

    @Override
    @Transactional
    public void insertUser(SysUser user) {
        user.setPassword(SecurityUtils.encryptPassword(user.getPassword()));
        user.setCreateTime(LocalDateTime.now());
        sysUserMapper.insert(user);
        insertUserRole(user.getUserId(), user.getRoleIds());
    }

    private void insertUserRole(Long userId, Long[] roleIds) {
        if (roleIds == null)
            return;
        for (Long roleId : roleIds) {
            SysUserRole sysUserRole = new SysUserRole();
            sysUserRole.setRoleId(roleId);
            sysUserRole.setUserId(userId);
            sysUserRoleMapper.insert(sysUserRole);
        }
    }

    @Override
    @Transactional
    public SysUser updateUser(SysUser user) {
        checkUserAllowed(user);
        // 改密码我们只能通过resetPwd来进行修改，编辑时我们不进行修改
        user.setPassword(null);

        user.setUpdateTime(LocalDateTime.now());
        sysUserMapper.updateById(user);
        sysUserRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>()
                .eq(SysUserRole::getUserId, user.getUserId()));

        insertUserRole(user.getUserId(), user.getRoleIds());

        // 返回更新后的user
        user.setPassword(null);
        return user;

    }

    @Override
    @Transactional
    public void deleteUserByUserIds(List<Long> ids) {

        // 1.判断是否为超级管理员
        for (Long id : ids) {
            SysUser checkUser = new SysUser();
            checkUser.setUserId(id);
            checkUserAllowed(checkUser);
        }

        // 2.批量删除user_role
        sysUserRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>()
                .in(SysUserRole::getUserId, ids));

        // 3.调用mapper层方法，走逻辑删除
        this.removeByIds(ids);
    }

    @Override
    public SysUser updateUserStatus(SysUser user) {
        checkUserAllowed(user);
        SysUser update = new SysUser();
        update.setUserId(user.getUserId());
        update.setStatus(user.getStatus());
        update.setUpdateTime(LocalDateTime.now());
        sysUserMapper.updateById(update);
        return update;
    }

    @Override
    public void resetPwd(SysUser user) {
        checkUserAllowed(user);
        SysUser update = new SysUser();
        update.setPassword(SecurityUtils.encryptPassword(user.getPassword()));
        update.setUserId(user.getUserId());
        update.setUpdateTime(LocalDateTime.now());
        sysUserMapper.updateById(update);
    }

    private Long[] selectRoleIdsByUserId(Long userId) {
        List<SysUserRole> list = sysUserRoleMapper.selectList(new LambdaQueryWrapper<SysUserRole>()
                .eq(SysUserRole::getUserId, userId));
        return list.stream().map(SysUserRole::getRoleId).toArray(Long[]::new);
    }

    @Override
    public SysUser selectUserById(Long userId) {
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null) {
            return null;
        }
        user.setRoleIds(selectRoleIdsByUserId(userId));
        user.setPassword(null);
        return user;
    }

    @Override
    public boolean checkEmailUnique(SysUser user) {
        if (!StringUtils.isNotEmpty(user.getEmail())) {
            return true;
        }
        LambdaQueryWrapper<SysUser> qw = new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getEmail, user.getEmail());
        if (user.getUserId() != null) {
            qw.ne(SysUser::getUserId, user.getUserId());
        }
        return sysUserMapper.selectCount(qw) == 0;
    }

    @Override
    public int updateProfile(SysUser sysUser) {
        // 只拼允许改的字段；空串/null 不写库，避免 Swagger 只改手机号时把邮箱等刷空
        SysUser update = new SysUser();
        update.setUserId(sysUser.getUserId());
        if (StringUtils.isNotEmpty(sysUser.getNickName())) {
            update.setNickName(sysUser.getNickName());
        }
        if (StringUtils.isNotEmpty(sysUser.getEmail())) {
            update.setEmail(sysUser.getEmail());
        }
        if (StringUtils.isNotEmpty(sysUser.getPhonenumber())) {
            update.setPhonenumber(sysUser.getPhonenumber());
        }
        if (StringUtils.isNotEmpty(sysUser.getSex())) {
            update.setSex(sysUser.getSex());
        }
        update.setUpdateTime(LocalDateTime.now());
        return sysUserMapper.updateById(update);
    }

    @Override
    public String updateUserPassword(Long userId, String oldPassword, String newPassword) {
        if (userId == null) {
            throw new ServiceException("用户未登录");
        }
        if (!StringUtils.isNotEmpty(oldPassword) || !StringUtils.isNotEmpty(newPassword)) {
            throw new ServiceException("旧密码和新密码不能为空");
        }

        // 以数据库为准做校验（selectUserById 会清空密码，这里直接查库）
        SysUser dbUser = sysUserMapper.selectById(userId);
        if (dbUser == null) {
            throw new ServiceException("用户不存在");
        }

        String passwordHash = dbUser.getPassword();
        if (!SecurityUtils.matchesPassword(oldPassword, passwordHash)) {
            throw new ServiceException("修改密码失败，旧密码错误");
        }
        if (SecurityUtils.matchesPassword(newPassword, passwordHash)) {
            throw new ServiceException("修改密码失败，新密码不能和旧密码相同");
        }

        // 只加密一次，库与缓存共用
        String encrypted = SecurityUtils.encryptPassword(newPassword);
        SysUser update = new SysUser();
        update.setUserId(userId);
        update.setPassword(encrypted);
        update.setUpdateTime(LocalDateTime.now());
        sysUserMapper.updateById(update);
        return encrypted;
    }

    @Override
    public List<SysUser> selectUserList(SysUser sysUser) {
        LambdaQueryWrapper<SysUser> qw = new LambdaQueryWrapper<>();
        if (sysUser != null) {
            if (StringUtils.isNotEmpty(sysUser.getUserName())) {
                qw.like(SysUser::getUserName, sysUser.getUserName());
            }
            if (sysUser.getStatus() != null) {
                qw.eq(SysUser::getStatus, sysUser.getStatus());
            }
            if (sysUser.getDeptId() != null) {
                qw.eq(SysUser::getDeptId, sysUser.getDeptId());
            }
        }
        qw.orderByDesc(SysUser::getCreateTime);
        List<SysUser> list = sysUserMapper.selectList(qw);
        list.forEach(u -> u.setPassword(null));
        return list;
    }

    /**
     * 导入：用户名不存在则插入（密码 = sys.user.initPassword）；已存在则只更新昵称和手机。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public String importUser(List<UserExcelVO> rows, String operName) {
        if (rows == null || rows.isEmpty()) {
            throw new ServiceException("导入用户数据不能为空");
        }
        String initPwd = sysConfigServiceImpl.selectSysConfigByKey("sys.user.initPassword");
        if (!StringUtils.isNotEmpty(initPwd)) {
            throw new ServiceException("缺少参数 sys.user.initPassword，请先在参数设置里配置");
        }

        int success = 0;
        int fail = 0;
        StringBuilder msg = new StringBuilder();
        for (UserExcelVO row : rows) {
            try {
                if (!StringUtils.isNotEmpty(row.getUserName())) {
                    throw new ServiceException("用户名称不能为空");
                }
                SysUser exists = getUserByName(row.getUserName());
                if (exists == null) {
                    SysUser user = new SysUser();
                    user.setUserName(row.getUserName());
                    user.setNickName(StringUtils.isNotEmpty(row.getNickName()) ? row.getNickName() : row.getUserName());
                    user.setPhonenumber(row.getPhonenumber());
                    user.setEmail(row.getEmail());
                    user.setSex(row.getSex());
                    user.setStatus(StringUtils.isNotEmpty(row.getStatus()) ? Integer.valueOf(row.getStatus()) : 0);
                    user.setPassword(initPwd);
                    user.setCreateBy(operName);
                    insertUser(user);
                    success++;
                    msg.append("<br/>").append(success).append("、账号 ").append(row.getUserName()).append(" 导入成功");
                } else {
                    SysUser patch = new SysUser();
                    patch.setUserId(exists.getUserId());
                    if (StringUtils.isNotEmpty(row.getNickName())) {
                        patch.setNickName(row.getNickName());
                    }
                    if (StringUtils.isNotEmpty(row.getPhonenumber())) {
                        patch.setPhonenumber(row.getPhonenumber());
                    }
                    patch.setUpdateBy(operName);
                    patch.setUpdateTime(LocalDateTime.now());
                    sysUserMapper.updateById(patch);
                    success++;
                    msg.append("<br/>").append(success).append("、账号 ").append(row.getUserName()).append(" 已更新昵称/手机");
                }
            } catch (Exception e) {
                fail++;
                msg.append("<br/>失败 ").append(fail).append("、账号 ")
                        .append(row.getUserName()).append("：").append(e.getMessage());
            }
        }
        if (fail > 0) {
            throw new ServiceException("导入完成但有失败：成功 " + success + "，失败 " + fail + msg);
        }
        return "全部成功，共 " + success + " 条" + msg;
    }

    @Override
    public List<SysUser> selectAllocatedList(Long roleId, String userName) {
        if (roleId == null) {
            throw new ServiceException("roleId 不能为空");
        }
        List<SysUser> list = sysUserMapper.selectAllocatedList(roleId, userName);
        list.forEach(u -> u.setPassword(null));
        return list;
    }

    @Override
    public List<SysUser> selectUnallocatedList(Long roleId, String userName) {
        if (roleId == null) {
            throw new ServiceException("roleId 不能为空");
        }
        List<SysUser> list = sysUserMapper.selectUnallocatedList(roleId, userName);
        list.forEach(u -> u.setPassword(null));
        return list;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void insertAuthUsers(Long roleId, List<Long> userIds) {
        if (roleId == null) {
            throw new ServiceException("roleId 不能为空");
        }
        if (userIds == null || userIds.isEmpty()) {
            throw new ServiceException("请选择用户");
        }
        for (Long userId : userIds) {
            Long cnt = sysUserRoleMapper.selectCount(new LambdaQueryWrapper<SysUserRole>()
                    .eq(SysUserRole::getRoleId, roleId)
                    .eq(SysUserRole::getUserId, userId));
            if (cnt != null && cnt > 0) {
                continue;
            }
            SysUserRole ur = new SysUserRole();
            ur.setRoleId(roleId);
            ur.setUserId(userId);
            sysUserRoleMapper.insert(ur);
        }
    }

    @Override
    public void updateUserAvatar(Long userId, String avatar) {
        SysUser u = new SysUser();
        u.setUserId(userId);
        u.setAvatar(avatar);
        u.setUpdateTime(LocalDateTime.now());
        sysUserMapper.updateById(u);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void registerUser(SysUser user) {
        user.setPassword(SecurityUtils.encryptPassword(user.getPassword()));
        user.setCreateTime(LocalDateTime.now());
        user.setStatus(0);
        sysUserMapper.insert(user);
        SysUserRole ur = new SysUserRole();
        ur.setUserId(user.getUserId());
        ur.setRoleId(REGISTER_DEFAULT_ROLE_ID);
        sysUserRoleMapper.insert(ur);
    }

}
