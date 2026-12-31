package com.opsmind.ai.service;

import com.opsmind.auth.entity.SysUser;
import com.opsmind.common.enums.TicketCategory;
import com.opsmind.common.enums.TicketStatus;
import com.opsmind.knowledge.service.VectorStoreService;
import com.opsmind.ticket.entity.Ticket;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 离线回答生成器
 * 大模型不可用（没有 API Key / 网络不通）时，用「检索结果 + 模板」生成回答，
 * 保证演示过程中 AI 链路始终可用，同时用于答辩时对比"纯规则"与"RAG + Agent"的效果差异。
 */
@Component
public class LocalAnswerBuilder {

    public String build(String intent, String question, List<VectorStoreService.RetrievedSegment> segments,
                        List<Ticket> similarTickets, List<Ticket> myTickets, SysUser user) {
        if ("QUERY_TICKET".equals(intent)) {
            return buildTicketAnswer(myTickets);
        }
        StringBuilder answer = new StringBuilder();
        if (segments.isEmpty()) {
            answer.append("我在企业知识库中没有检索到与该问题直接相关的资料。\n\n");
            answer.append("为了避免误导，建议你补充以下信息后重试：\n");
            answer.append("1. 故障发生的具体时间与影响范围（只有你一台电脑还是同楼层多人）；\n");
            answer.append("2. 报错提示的完整截图或错误码；\n");
            answer.append("3. 已经尝试过的操作。\n\n");
            answer.append("如果问题影响正常工作，可以点击下方【转人工】，我会把本次对话整理成工单交给运维人员处理。");
            return answer.toString();
        }

        Set<String> steps = new LinkedHashSet<>();
        List<String> titles = new ArrayList<>();
        for (VectorStoreService.RetrievedSegment segment : segments) {
            if (!titles.contains(segment.title())) {
                titles.add(segment.title());
            }
            steps.addAll(extractSteps(segment.text()));
            if (steps.size() >= 6) {
                break;
            }
        }

        answer.append("根据公司内部资料，建议按以下顺序排查：\n\n");
        int index = 1;
        for (String step : steps) {
            answer.append(index++).append(". ").append(step).append("\n");
        }
        if (steps.isEmpty()) {
            answer.append("1. ").append(shorten(segments.get(0).text(), 200)).append("\n");
        }
        answer.append("\n**参考资料**：");
        answer.append(titles.stream().map(t -> "《" + t + "》").reduce((a, b) -> a + "、" + b).orElse(""));
        answer.append("\n");

        if (!similarTickets.isEmpty()) {
            answer.append("\n**相关历史工单**：");
            answer.append(similarTickets.stream()
                    .map(t -> t.getTicketNo() + "（" + TicketCategory.of(t.getCategory()).getLabel() + "）")
                    .reduce((a, b) -> a + "、" + b).orElse(""));
            answer.append("\n");
        }
        answer.append("\n如果以上步骤执行后问题仍未解决，可以点击下方【转人工】，"
                + "我会把本次对话内容整理成工单并自动派给最合适的运维人员。");
        return answer.toString();
    }

    private String buildTicketAnswer(List<Ticket> tickets) {
        if (tickets == null || tickets.isEmpty()) {
            return "你目前还没有提交过工单。如果需要报修，可以直接描述故障现象，我帮你创建工单。";
        }
        StringBuilder answer = new StringBuilder("为你查到最近的 " + tickets.size() + " 条工单：\n\n");
        for (Ticket ticket : tickets) {
            answer.append("- **").append(ticket.getTicketNo()).append("** ")
                    .append(ticket.getTitle()).append("｜状态：")
                    .append(TicketStatus.of(ticket.getStatus()).getLabel())
                    .append("｜处理人：")
                    .append(StringUtils.hasText(ticket.getEngineerName()) ? ticket.getEngineerName() : "待分配");
            if (StringUtils.hasText(ticket.getSolution())) {
                answer.append("\n  解决方案：").append(shorten(ticket.getSolution(), 80));
            }
            answer.append("\n");
        }
        return answer.toString();
    }

    /** 从知识片段中抽取「1. xxx」形式的操作步骤 */
    private List<String> extractSteps(String text) {
        List<String> steps = new ArrayList<>();
        for (String line : text.split("\n")) {
            String trimmed = line.trim();
            if (trimmed.length() < 6) {
                continue;
            }
            if (trimmed.matches("^\\d+[.、)）].{4,}") || trimmed.matches("^[-*]\\s.{4,}")) {
                String step = trimmed.replaceFirst("^\\d+[.、)）]\\s*", "").replaceFirst("^[-*]\\s*", "");
                if (!steps.contains(step)) {
                    steps.add(shorten(step, 90));
                }
            }
        }
        return steps;
    }

    private String shorten(String text, int max) {
        if (text == null) {
            return "";
        }
        String clean = text.replaceAll("\\s+", " ").trim();
        return clean.length() <= max ? clean : clean.substring(0, max) + "…";
    }
}
