package com.opsmind.ai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.opsmind.ai.entity.UserProfile;
import com.opsmind.ai.mapper.UserProfileMapper;
import com.opsmind.auth.entity.SysUser;
import com.opsmind.common.enums.TicketCategory;
import com.opsmind.ticket.entity.Ticket;
import com.opsmind.ticket.mapper.TicketMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 长记忆：维护跨会话的用户画像。
 * 每次对话前按用户历史工单实时统计（部门、高频故障类型、最近未解决工单），不额外调用大模型，成本为零。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserProfileService {

    private final UserProfileMapper profileMapper;
    private final TicketMapper ticketMapper;

    /** 读取画像，不存在则按历史数据生成并落库 */
    public String load(SysUser user) {
        if (user == null) {
            return "";
        }
        String content = build(user);
        UserProfile profile = profileMapper.selectOne(new LambdaQueryWrapper<UserProfile>()
                .eq(UserProfile::getUserId, user.getId()));
        if (profile == null) {
            profile = new UserProfile();
            profile.setUserId(user.getId());
            profile.setContent(content);
            profile.setUpdateTime(LocalDateTime.now());
            profileMapper.insert(profile);
        } else if (!content.equals(profile.getContent())) {
            profile.setContent(content);
            profile.setUpdateTime(LocalDateTime.now());
            profileMapper.updateById(profile);
        }
        return content;
    }

    private String build(SysUser user) {
        List<Ticket> tickets = ticketMapper.selectList(new LambdaQueryWrapper<Ticket>()
                .eq(Ticket::getReporterId, user.getId())
                .orderByDesc(Ticket::getCreateTime)
                .last("limit 20"));
        if (tickets.isEmpty()) {
            return String.format("姓名：%s，部门：%s，角色：%s，历史工单：暂无",
                    user.getRealName(), user.getDept() == null ? "未填写" : user.getDept(), roleLabel(user.getRole()));
        }
        Map<String, Long> categoryCount = tickets.stream()
                .collect(Collectors.groupingBy(t -> TicketCategory.of(t.getCategory()).getLabel(), Collectors.counting()));
        String top = categoryCount.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue(), a.getValue()))
                .limit(3)
                .map(e -> e.getKey() + "(" + e.getValue() + "次)")
                .collect(Collectors.joining("、"));
        String unfinished = tickets.stream()
                .filter(t -> !"CLOSED".equals(t.getStatus()) && !"RESOLVED".equals(t.getStatus()))
                .map(Ticket::getTitle)
                .findFirst().orElse("无");
        return String.format("姓名：%s，部门：%s，角色：%s；历史工单 %d 条，高频故障类型：%s；最近未完成工单：%s",
                user.getRealName(), user.getDept() == null ? "未填写" : user.getDept(), roleLabel(user.getRole()),
                tickets.size(), top, unfinished);
    }

    private String roleLabel(String role) {
        return switch (role == null ? "USER" : role) {
            case "ADMIN" -> "管理员";
            case "ENGINEER" -> "运维人员";
            default -> "普通员工";
        };
    }
}
