package com.opsmind.common.enums;

/**
 * 用户角色
 */
public enum RoleEnum {

    ADMIN("管理员"),
    ENGINEER("运维人员"),
    USER("普通用户");

    private final String label;

    RoleEnum(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static RoleEnum of(String code) {
        for (RoleEnum role : values()) {
            if (role.name().equalsIgnoreCase(code)) {
                return role;
            }
        }
        return USER;
    }
}
