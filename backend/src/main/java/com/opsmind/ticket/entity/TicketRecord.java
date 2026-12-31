package com.opsmind.ticket.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 工单流转记录
 */
@Data
@TableName("ticket_record")
public class TicketRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long ticketId;

    /** CREATE / ASSIGN / RESOLVE / CLOSE / CANCEL / COMMENT / EVALUATE */
    private String action;

    private String fromStatus;

    private String toStatus;

    private String content;

    private Long operatorId;

    private String operatorName;

    private LocalDateTime createTime;
}
