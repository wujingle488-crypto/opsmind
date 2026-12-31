package com.opsmind.ticket.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("ticket_notice")
public class TicketNotice {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long ticketId;

    private String ticketNo;

    private String title;

    private String priority;

    private Long engineerId;

    /** 0 未读，1 已读 */
    private Integer readFlag;

    private LocalDateTime createTime;
}
