package com.opsmind.common.enums;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * 工单状态机：状态 + 允许的流转关系
 */
public enum TicketStatus {

    PENDING("待受理"),
    ASSIGNED("处理中"),
    RESOLVED("已解决"),
    CLOSED("已关闭"),
    CANCELED("已取消");

    private final String label;

    TicketStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /**
     * 状态机流转规则表，非法流转在 Service 层直接拒绝
     */
    private static final Map<TicketStatus, Set<TicketStatus>> TRANSITIONS = new EnumMap<>(TicketStatus.class);

    static {
        TRANSITIONS.put(PENDING, EnumSet.of(ASSIGNED, CANCELED));
        TRANSITIONS.put(ASSIGNED, EnumSet.of(RESOLVED, PENDING, CANCELED));
        TRANSITIONS.put(RESOLVED, EnumSet.of(CLOSED, ASSIGNED));
        TRANSITIONS.put(CLOSED, EnumSet.noneOf(TicketStatus.class));
        TRANSITIONS.put(CANCELED, EnumSet.noneOf(TicketStatus.class));
    }

    public boolean canTransitTo(TicketStatus target) {
        return TRANSITIONS.getOrDefault(this, EnumSet.noneOf(TicketStatus.class)).contains(target);
    }

    public boolean isFinal() {
        return this == CLOSED || this == CANCELED;
    }

    public static TicketStatus of(String code) {
        for (TicketStatus status : values()) {
            if (status.name().equalsIgnoreCase(code)) {
                return status;
            }
        }
        return PENDING;
    }
}
