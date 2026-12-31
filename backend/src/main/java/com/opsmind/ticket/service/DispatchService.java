package com.opsmind.ticket.service;

import com.opsmind.auth.entity.SysUser;
import com.opsmind.common.enums.TicketCategory;
import com.opsmind.common.enums.TicketPriority;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 智能派单：根据故障类型 + 工程师技能 + 在手工单量计算推荐分
 */
@Service
public class DispatchService {

    @Resource
    private com.opsmind.ticket.mapper.TicketMapper ticketMapper;

    @Resource
    private com.opsmind.auth.service.AuthService authService;

    /** 故障类型默认处理部门 */
    public String deptOf(TicketCategory category) {
        return switch (category) {
            case NETWORK -> "网络运维组";
            case HARDWARE -> "硬件运维组";
            case PRINTER, SOFTWARE, ACCOUNT -> "桌面运维组";
            case OTHER -> "桌面运维组";
        };
    }

    /** 优先级与技能关键词映射，用于匹配工程师技能标签 */
    private List<String> skillKeywords(TicketCategory category) {
        return switch (category) {
            case NETWORK -> List.of("网络", "vpn", "防火墙");
            case PRINTER -> List.of("打印", "打印机");
            case SOFTWARE -> List.of("软件", "办公软件", "office");
            case ACCOUNT -> List.of("账号", "权限", "oa");
            case HARDWARE -> List.of("硬件", "笔记本", "台式机");
            case OTHER -> List.of();
        };
    }

    public DispatchResult recommend(TicketCategory category, String dept) {
        List<SysUser> engineers = authService.listEngineers();
        if (engineers.isEmpty()) {
            return null;
        }
        String targetDept = (dept == null || dept.isBlank()) ? deptOf(category) : dept;
        SysUser best = null;
        int bestScore = Integer.MIN_VALUE;
        for (SysUser engineer : engineers) {
            int score = 0;
            if (targetDept.equals(engineer.getDept())) {
                score += 5;
            }
            String skills = engineer.getSkills() == null ? "" : engineer.getSkills();
            for (String keyword : skillKeywords(category)) {
                if (skills.toLowerCase().contains(keyword)) {
                    score += 3;
                }
            }
            score -= (int) ticketMapper.countOpenByEngineer(engineer.getId());
            if (score > bestScore) {
                bestScore = score;
                best = engineer;
            }
        }
        return new DispatchResult(best, targetDept, bestScore);
    }

    public record DispatchResult(SysUser engineer, String dept, int score) {
    }
}
