package com.opsmind.ticket.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 工单
 */
@Data
@TableName("ticket")
public class Ticket {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String ticketNo;

    private String title;

    private String description;

    /** NETWORK / PRINTER / SOFTWARE / ACCOUNT / HARDWARE / OTHER */
    private String category;

    /** HIGH / MEDIUM / LOW */
    private String priority;

    /** PENDING / ASSIGNED / RESOLVED / CLOSED / CANCELED */
    private String status;

    /** AI / MANUAL */
    private String source;

    private Long reporterId;

    private String reporterName;

    private Long engineerId;

    private String engineerName;

    private String dept;

    /** AI 生成的故障摘要 */
    private String aiSummary;

    /** AI 给出的解决方案 */
    private String aiSolution;

    /** 人工最终解决方案 */
    private String solution;

    /** AI 是否自助解决：1 是 */
    private Integer aiResolved;

    private Long sessionId;

    /** 附件原始文件名（用户上传的故障描述文件或截图） */
    private String attachmentName;

    /** 附件相对路径，格式 ticket/xxx.png */
    private String attachmentPath;

    /** IMAGE 图片 / FILE 文档 */
    private String attachmentType;

    private Integer score;

    private String remark;

    private LocalDateTime createTime;

    private LocalDateTime assignTime;

    private LocalDateTime finishTime;

    private LocalDateTime closeTime;

    private LocalDateTime updateTime;

    @TableLogic
    private Integer deleted;
}
