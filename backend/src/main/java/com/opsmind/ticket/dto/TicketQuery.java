package com.opsmind.ticket.dto;

import lombok.Data;

/**
 * 工单列表查询条件
 */
@Data
public class TicketQuery {

    private Integer page = 1;

    private Integer size = 10;

    private String status;

    private String category;

    private String priority;

    private String keyword;

    /** mine=只看与我相关 */
    private Boolean mine;

    /** 按角色过滤：USER 只看自己报的，ENGINEER 只看派给自己的 */
    private Long reporterId;

    private Long engineerId;
}
