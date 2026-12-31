package com.opsmind.common.config;

import cn.dev33.satoken.stp.StpInterface;
import com.opsmind.auth.entity.SysUser;
import com.opsmind.auth.mapper.SysUserMapper;
import com.opsmind.common.enums.RoleEnum;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Sa-Token 权限数据源：角色与权限点从数据库读取
 */
@Component
public class StpInterfaceImpl implements StpInterface {

    @Resource
    private SysUserMapper sysUserMapper;

    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        SysUser user = sysUserMapper.selectById(Long.valueOf(loginId.toString()));
        List<String> permissions = new ArrayList<>();
        if (user == null) {
            return permissions;
        }
        switch (RoleEnum.of(user.getRole())) {
            case ADMIN -> {
                permissions.add("*");
                permissions.add("ticket:assign");
                permissions.add("kb:review");
            }
            case ENGINEER -> {
                permissions.add("ticket:handle");
                permissions.add("kb:digest");
                permissions.add("kb:read");
            }
            case USER -> permissions.add("ticket:create");
        }
        return permissions;
    }

    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        SysUser user = sysUserMapper.selectById(Long.valueOf(loginId.toString()));
        List<String> roles = new ArrayList<>();
        if (user != null) {
            roles.add(user.getRole());
        }
        return roles;
    }
}
