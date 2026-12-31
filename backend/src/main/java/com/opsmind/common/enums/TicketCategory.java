package com.opsmind.common.enums;

/**
 * 故障分类
 */
public enum TicketCategory {

    NETWORK("网络故障"),
    PRINTER("打印机故障"),
    SOFTWARE("软件故障"),
    ACCOUNT("账号权限"),
    HARDWARE("硬件故障"),
    OTHER("其他问题");

    private final String label;

    TicketCategory(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static TicketCategory of(String code) {
        for (TicketCategory category : values()) {
            if (category.name().equalsIgnoreCase(code)) {
                return category;
            }
        }
        return OTHER;
    }

    /**
     * 根据自然语言描述做关键词兜底分类（大模型不可用时的规则引擎）
     */
    public static TicketCategory detectByKeyword(String text) {
        if (text == null) {
            return OTHER;
        }
        String t = text.toLowerCase();
        if (containsAny(t, "vpn", "内网", "网络", "断网", "dns", "wifi", "网线", "共享盘", "ip地址", "代理")) {
            return NETWORK;
        }
        if (containsAny(t, "打印", "打印机", "扫描", "复印", "墨盒", "卡纸")) {
            return PRINTER;
        }
        if (containsAny(t, "office", "word", "excel", "软件", "安装", "乱码", "闪退", "客户端", "系统更新")) {
            return SOFTWARE;
        }
        if (containsAny(t, "密码", "账号", "登录", "权限", "锁定", "邮箱", "oa")) {
            return ACCOUNT;
        }
        if (containsAny(t, "蓝屏", "死机", "电池", "硬盘", "内存", "风扇", "开不了机", "黑屏")) {
            return HARDWARE;
        }
        return OTHER;
    }

    private static boolean containsAny(String text, String... keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword)) {
                return true;
            }
        }
        return false;
    }
}
