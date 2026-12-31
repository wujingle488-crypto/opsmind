package com.opsmind.ai.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * MCP 客户端：按 JSON-RPC 2.0 协议调用 MCP 服务端暴露的工具。
 * 与 McpController 配套，用于演示"工具可以来自标准协议，而不是只写在本地"。
 */
@Slf4j
@Component
public class McpToolClient {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    private final String endpoint;

    public McpToolClient(@Value("${server.port:8080}") int port) {
        this.endpoint = "http://127.0.0.1:" + port + "/mcp";
    }

    /** 调用 MCP 工具，返回文本结果；失败时返回 null，由调用方降级 */
    public String call(String tool, Map<String, Object> arguments) {
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("jsonrpc", "2.0");
            body.put("id", System.currentTimeMillis());
            body.put("method", "tools/call");
            body.put("params", Map.of("name", tool, "arguments", arguments));

            HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint))
                    .timeout(Duration.ofSeconds(40))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            JsonNode root = objectMapper.readTree(response.body());
            JsonNode contents = root.path("result").path("content");
            if (contents.isArray() && contents.size() > 0) {
                log.info("MCP 工具 {} 调用成功", tool);
                return contents.get(0).path("text").asText("");
            }
            log.warn("MCP 返回内容为空：{}", response.body());
            return null;
        } catch (Exception e) {
            log.warn("MCP 工具 {} 调用失败：{}", tool, e.getMessage());
            return null;
        }
    }

    /** 列出服务端已注册的工具，可在答辩时现场演示协议能力 */
    public List<String> listTools() {
        try {
            Map<String, Object> body = Map.of("jsonrpc", "2.0", "id", 1, "method", "tools/list");
            HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            return objectMapper.readTree(response.body()).path("result").path("tools")
                    .findValuesAsText("name");
        } catch (Exception e) {
            log.warn("MCP 工具列表获取失败：{}", e.getMessage());
            return List.of();
        }
    }
}
