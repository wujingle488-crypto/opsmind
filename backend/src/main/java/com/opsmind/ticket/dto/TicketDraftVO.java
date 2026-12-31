package com.opsmind.ticket.dto;

import lombok.Data;

/**
 * 附件识别结果：AI 从用户上传的描述文件或故障截图中抽取的工单草稿
 */
@Data
public class TicketDraftVO {

    private String title;

    private String category;

    private String priority;

    private String description;

    /** AI 生成的故障摘要 */
    private String summary;

    /** 给用户的提示：如离线模式、未配置视觉模型等 */
    private String hint;

    /** llm 大模型识别 / local 本地规则识别 */
    private String mode;

    private String attachmentName;

    private String attachmentPath;

    private String attachmentType;
}
