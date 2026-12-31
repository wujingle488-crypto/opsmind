package com.opsmind.ai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Agent 执行步骤，前端用于展示"AI 正在做什么"
 */
@Data
@TableName("agent_step")
public class AgentStep {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long sessionId;

    private Long messageId;

    private String step;

    private String title;

    private String status;

    private String detail;

    private Integer costMs;

    private Integer seq;

    private LocalDateTime createTime;
}
