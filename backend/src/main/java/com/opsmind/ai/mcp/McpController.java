package com.opsmind.ai.mcp;

import com.opsmind.ticket.entity.Ticket;
import com.opsmind.ticket.service.TicketService;
import com.opsmind.knowledge.service.KnowledgeService;
import com.opsmind.knowledge.service.VectorStoreService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * MCP 服务端（HTTP + JSON-RPC 2.0）
 * 把企业内部能力按 Model Context Protocol 标准暴露，任何支持 MCP 的客户端都可直接接入。
 */
@Slf4j
@RestController
@RequestMapping("/mcp")
@RequiredArgsConstructor
public class McpController {

    private final KnowledgeService knowledgeService;
    private final TicketService ticketService;

    @PostMapping
    public Map<String, Object> handle(@RequestBody Map<String, Object> request) {
        Object id = request.get("id");
        String method = String.valueOf(request.get("method"));
        log.info("MCP 请求：{}", method);
        Map<String, Object> result = switch (method) {
            case "initialize" -> Map.of(
                    "protocolVersion", "2024-11-05",
                    "capabilities", Map.of("tools", Map.of("listChanged", false)),
                    "serverInfo", Map.of("name", "opsmind-mcp", "version", "1.0.0"));
            case "tools/list" -> Map.of("tools", toolDefinitions());
            case "tools/call" -> callTool(request);
            default -> Map.of("isError", true, "content", List.of(text("不支持的 MCP 方法：" + method)));
        };
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("jsonrpc", "2.0");
        response.put("id", id);
        response.put("result", result);
        return response;
    }

    private List<Map<String, Object>> toolDefinitions() {
        List<Map<String, Object>> tools = new ArrayList<>();
        tools.add(Map.of(
                "name", "kb_search",
                "description", "检索 OpsMind 企业内部知识库，返回与问题最相关的制度与手册片段",
                "inputSchema", Map.of(
                        "type", "object",
                        "properties", Map.of("query", Map.of("type", "string",
                                "description", "需要检索的问题或关键词")),
                        "required", List.of("query"))));
        tools.add(Map.of(
                "name", "ticket_status",
                "description", "根据工单编号查询工单状态、处理人与优先级",
                "inputSchema", Map.of(
                        "type", "object",
                        "properties", Map.of("ticketNo", Map.of("type", "string",
                                "description", "工单编号，例如 TK202612180001")),
                        "required", List.of("ticketNo"))));
        return tools;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> callTool(Map<String, Object> request) {
        Map<String, Object> params = (Map<String, Object>) request.getOrDefault("params", Map.of());
        String name = String.valueOf(params.get("name"));
        Map<String, Object> arguments = (Map<String, Object>) params.getOrDefault("arguments", Map.of());
        String text;
        switch (name) {
            case "kb_search" -> {
                String query = String.valueOf(arguments.getOrDefault("query", ""));
                List<VectorStoreService.RetrievedSegment> segments = knowledgeService.retrieveReranked(query);
                if (segments.isEmpty()) {
                    text = "知识库中没有检索到相关内容。";
                } else {
                    StringBuilder sb = new StringBuilder();
                    for (VectorStoreService.RetrievedSegment segment : segments) {
                        sb.append("《").append(segment.title()).append("》")
                                .append("（相似度 ").append(String.format("%.2f", segment.score())).append("）：")
                                .append(segment.text()).append("\n---\n");
                    }
                    text = sb.toString();
                }
            }
            case "ticket_status" -> {
                String ticketNo = String.valueOf(arguments.getOrDefault("ticketNo", ""));
                Ticket ticket = ticketService.findByNo(ticketNo);
                text = ticket == null
                        ? "未找到编号为 " + ticketNo + " 的工单。"
                        : String.format("工单 %s：%s，状态 %s，处理人 %s，优先级 %s",
                        ticket.getTicketNo(), ticket.getTitle(), ticket.getStatus(),
                        ticket.getEngineerName() == null ? "待分配" : ticket.getEngineerName(),
                        ticket.getPriority());
            }
            default -> {
                return Map.of("isError", true, "content", List.of(text("未知工具：" + name)));
            }
        }
        return Map.of("isError", false, "content", List.of(text(text)));
    }

    private Map<String, Object> text(String value) {
        return Map.of("type", "text", "text", value);
    }
}
