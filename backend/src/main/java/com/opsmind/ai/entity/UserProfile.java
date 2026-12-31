package com.opsmind.ai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户长期画像（跨会话记忆）
 * 由近 30 天工单与部门信息统计生成，每次对话注入提示词，模拟 langmem 的 namespace 画像能力。
 */
@Data
@TableName("user_profile")
public class UserProfile {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String content;

    private LocalDateTime updateTime;
}
