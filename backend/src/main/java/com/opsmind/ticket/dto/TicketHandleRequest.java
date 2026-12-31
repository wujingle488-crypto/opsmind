package com.opsmind.ticket.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 处理工单相关请求
 */
@Data
public class TicketHandleRequest {

    @NotNull(message = "工单ID不能为空")
    private Long ticketId;

    /** 派单：处理人ID */
    private Long engineerId;

    /** 解决：解决方案 */
    private String solution;

    /** 关闭/评价：评分 1-5 */
    private Integer score;

    /** 关闭/评价：评价内容 */
    private String remark;

    /** 备注/沟通内容 */
    private String content;
}
