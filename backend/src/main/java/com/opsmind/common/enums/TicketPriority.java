package com.opsmind.common.enums;

/**
 * 工单优先级
 */
public enum TicketPriority {

    HIGH("高"),
    MEDIUM("中"),
    LOW("低");

    private final String label;

    TicketPriority(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static TicketPriority of(String code) {
        for (TicketPriority priority : values()) {
            if (priority.name().equalsIgnoreCase(code)) {
                return priority;
            }
        }
        return MEDIUM;
    }

    /**
     * 规则兜底：包含「紧急/无法工作/全部/宕机」等词判定为高优先级
     */
    public static TicketPriority detectByKeyword(String text) {
        if (text == null) {
            return MEDIUM;
        }
        String t = text.toLowerCase();
        if (t.contains("紧急") || t.contains("无法工作") || t.contains("全部") || t.contains("宕机")
                || t.contains("所有人") || t.contains("开会") || t.contains("安全")) {
            return HIGH;
        }
        if (t.contains("安装") || t.contains("咨询") || t.contains("新员工") || t.contains("不影响")) {
            return LOW;
        }
        return MEDIUM;
    }
}
