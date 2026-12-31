package com.opsmind.auth.dto;

import com.opsmind.auth.entity.SysUser;
import com.opsmind.common.enums.RoleEnum;
import lombok.Data;

/**
 * 登录返回的用户信息（不含密码）
 */
@Data
public class UserVO {

    private Long id;
    private String username;
    private String realName;
    private String role;
    private String roleLabel;
    private String dept;
    private String skills;
    private String phone;
    private String email;

    public static UserVO from(SysUser user) {
        UserVO vo = new UserVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setRealName(user.getRealName());
        vo.setRole(user.getRole());
        vo.setRoleLabel(RoleEnum.of(user.getRole()).getLabel());
        vo.setDept(user.getDept());
        vo.setSkills(user.getSkills());
        vo.setPhone(user.getPhone());
        vo.setEmail(user.getEmail());
        return vo;
    }
}
