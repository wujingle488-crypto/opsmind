package com.opsmind.stats.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.opsmind.common.enums.TicketCategory;
import com.opsmind.common.enums.TicketStatus;
import com.opsmind.ticket.entity.Ticket;
import com.opsmind.ticket.mapper.TicketMapper;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 数据可视化统计
 */
@Service
public class StatsService {

    @Resource
    private TicketMapper ticketMapper;

    public Map<String, Object> overview() {
        Map<String, Object> data = new HashMap<>();
        long all = ticketMapper.countAll();
        long aiResolved = ticketMapper.countAiResolved();
        data.put("total", all);
        data.put("unfinished", ticketMapper.countUnfinished());
        data.put("aiResolved", aiResolved);
        data.put("aiResolveRate", all == 0 ? 0 : Math.round(aiResolved * 1000.0 / all) / 10.0);
        data.put("avgScore", ticketMapper.avgScore() == null ? 0 : ticketMapper.avgScore());
        data.put("avgHandleHours", avgHandleHours());
        return data;
    }

    public Map<String, Object> charts() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("category", translate(ticketMapper.countByCategory(), "CATEGORY"));
        data.put("status", translate(ticketMapper.countByStatus(), "STATUS"));
        data.put("priority", translate(ticketMapper.countByPriority(), "PRIORITY"));
        data.put("source", translate(ticketMapper.countBySource(), "SOURCE"));
        data.put("trend", trend(7));
        data.put("engineers", engineerRank());
        return data;
    }

    /** 最近 N 天工单趋势 */
    private List<Map<String, Object>> trend(int days) {
        LocalDate today = LocalDate.now();
        LocalDateTime from = today.minusDays(days - 1L).atStartOfDay();
        List<Ticket> tickets = ticketMapper.selectList(Wrappers.<Ticket>lambdaQuery()
                .ge(Ticket::getCreateTime, from));
        Map<String, Long> counter = tickets.stream()
                .filter(t -> t.getCreateTime() != null)
                .collect(Collectors.groupingBy(t -> t.getCreateTime().toLocalDate().toString(), Collectors.counting()));
        List<Map<String, Object>> result = new ArrayList<>();
        for (int i = days - 1; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("day", day.format(DateTimeFormatter.ofPattern("MM-dd")));
            item.put("value", counter.getOrDefault(day.toString(), 0L));
            result.add(item);
        }
        return result;
    }

    /** 工程师处理量排行 */
    private List<Map<String, Object>> engineerRank() {
        List<Ticket> tickets = ticketMapper.selectList(Wrappers.<Ticket>lambdaQuery()
                .isNotNull(Ticket::getEngineerName));
        Map<String, List<Ticket>> grouped = tickets.stream()
                .collect(Collectors.groupingBy(Ticket::getEngineerName));
        List<Map<String, Object>> result = new ArrayList<>();
        grouped.forEach((name, list) -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", name);
            item.put("value", list.size());
            double hours = list.stream()
                    .filter(t -> t.getAssignTime() != null && t.getFinishTime() != null)
                    .mapToDouble(t -> Duration.between(t.getAssignTime(), t.getFinishTime()).toMinutes() / 60.0)
                    .average().orElse(0);
            item.put("hours", Math.round(hours * 10) / 10.0);
            result.add(item);
        });
        result.sort((a, b) -> Integer.compare(
                ((Number) b.get("value")).intValue(), ((Number) a.get("value")).intValue()));
        return result;
    }

    private double avgHandleHours() {
        List<Ticket> tickets = ticketMapper.selectList(Wrappers.<Ticket>lambdaQuery()
                .isNotNull(Ticket::getFinishTime));
        double avgMinutes = tickets.stream()
                .filter(t -> t.getCreateTime() != null && t.getFinishTime() != null)
                .mapToDouble(t -> Duration.between(t.getCreateTime(), t.getFinishTime()).toMinutes())
                .average().orElse(0);
        return Math.round(avgMinutes / 60 * 10) / 10.0;
    }

    /** 把分类/状态编码翻译成中文，方便前端直接展示 */
    private List<Map<String, Object>> translate(List<Map<String, Object>> rows, String type) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            String code = String.valueOf(row.get("label"));
            String label = switch (type) {
                case "CATEGORY" -> TicketCategory.of(code).getLabel();
                case "STATUS" -> TicketStatus.of(code).getLabel();
                case "PRIORITY" -> com.opsmind.common.enums.TicketPriority.of(code).getLabel();
                case "SOURCE" -> "AI".equalsIgnoreCase(code) ? "AI 自助" : "人工提交";
                default -> code;
            };
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", label);
            item.put("value", row.get("cnt"));
            result.add(item);
        }
        return result;
    }
}
