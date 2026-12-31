package com.opsmind.auth.service;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.opsmind.auth.dto.LoginRequest;
import com.opsmind.auth.dto.RegisterRequest;
import com.opsmind.auth.dto.UserVO;
import com.opsmind.auth.entity.SysUser;
import com.opsmind.auth.mapper.SysUserMapper;
import com.opsmind.common.enums.RoleEnum;
import com.opsmind.common.exception.BizException;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.util.DigestUtils;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 登录、注册、个人中心
 */
@Service
public class AuthService {

    @Resource
    private SysUserMapper sysUserMapper;

    public Map<String, Object> login(LoginRequest request) {
        SysUser user = sysUserMapper.selectOne(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getUsername, request.getUsername()));
        if (user == null) {
            throw new BizException("账号不存在");
        }
        if (!user.getPassword().equals(md5(request.getPassword()))) {
            throw new BizException("密码错误");
        }
        if (user.getStatus() != null && user.getStatus() == 0) {
            throw new BizException("账号已被禁用，请联系管理员");
        }
        StpUtil.login(user.getId());
        Map<String, Object> data = new HashMap<>();
        data.put("token", StpUtil.getTokenValue());
        data.put("user", UserVO.from(user));
        return data;
    }

    public void register(RegisterRequest request) {
        Long count = sysUserMapper.selectCount(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getUsername, request.getUsername()));
        if (count != null && count > 0) {
            throw new BizException("账号已存在");
        }
        SysUser user = new SysUser();
        user.setUsername(request.getUsername());
        user.setPassword(md5(request.getPassword()));
        user.setRealName(request.getRealName());
        user.setRole(RoleEnum.USER.name());
        user.setDept(request.getDept());
        user.setPhone(request.getPhone());
        user.setEmail(request.getEmail());
        user.setStatus(1);
        user.setCreateTime(LocalDateTime.now());
        sysUserMapper.insert(user);
    }

    public void logout() {
        StpUtil.logout();
    }

    public SysUser currentUser() {
        SysUser user = sysUserMapper.selectById(StpUtil.getLoginIdAsLong());
        if (user == null) {
            throw new BizException(401, "用户不存在");
        }
        return user;
    }

    public UserVO currentUserVO() {
        return UserVO.from(currentUser());
    }

    public void updateProfile(String realName, String phone, String email, String dept) {
        SysUser user = currentUser();
        if (StringUtils.hasText(realName)) {
            user.setRealName(realName);
        }
        user.setPhone(phone);
        user.setEmail(email);
        if (StringUtils.hasText(dept)) {
            user.setDept(dept);
        }
        user.setUpdateTime(LocalDateTime.now());
        sysUserMapper.updateById(user);
    }

    public void changePassword(String oldPassword, String newPassword) {
        SysUser user = currentUser();
        if (!user.getPassword().equals(md5(oldPassword))) {
            throw new BizException("原密码不正确");
        }
        user.setPassword(md5(newPassword));
        user.setUpdateTime(LocalDateTime.now());
        sysUserMapper.updateById(user);
    }

    /** 用户管理：管理员查看全部用户 */
    public List<SysUser> listUsers(String role, String keyword) {
        return sysUserMapper.selectList(Wrappers.<SysUser>lambdaQuery()
                .eq(StringUtils.hasText(role), SysUser::getRole, role)
                .and(StringUtils.hasText(keyword), w -> w.like(SysUser::getRealName, keyword)
                        .or().like(SysUser::getUsername, keyword))
                .orderByAsc(SysUser::getId));
    }

    /** 智能派单使用的候选运维人员 */
    public List<SysUser> listEngineers() {
        return sysUserMapper.selectList(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getRole, RoleEnum.ENGINEER.name())
                .eq(SysUser::getStatus, 1));
    }

    public void updateUserStatus(Long id, Integer status) {
        SysUser user = sysUserMapper.selectById(id);
        if (user == null) {
            throw new BizException("用户不存在");
        }
        user.setStatus(status);
        user.setUpdateTime(LocalDateTime.now());
        sysUserMapper.updateById(user);
    }

    public static String md5(String text) {
        return DigestUtils.md5DigestAsHex(text.getBytes(StandardCharsets.UTF_8));
    }
}
