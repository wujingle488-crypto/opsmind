package com.opsmind.ticket.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 创建工单请求
 */
@Data
public class TicketCreateRequest {

    @NotBlank(message = "工单标题不能为空")
    private String title;

    private String description;

    private String category;

    private String priority;

    /** 处理部门，可不填，由智能派单自动推断 */
    private String dept;

    /** AI 摘要（AI 创建工单时带入） */
    private String aiSummary;

    /** AI 建议方案（AI 创建工单时带入） */
    private String aiSolution;

    /** 来源会话 */
    private Long sessionId;

    /** 附件原始文件名 */
    private String attachmentName;

    /** 附件相对路径（ticket/xxx），由 /api/tickets/analyze 返回 */
    private String attachmentPath;

    /** IMAGE / FILE */
    private String attachmentType;
}
