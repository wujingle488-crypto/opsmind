package com.opsmind.stats.controller;

import com.opsmind.common.api.Result;
import com.opsmind.knowledge.service.KnowledgeService;
import com.opsmind.stats.service.StatsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@Tag(name = "数据可视化")
@RestController
@RequestMapping("/api/stats")
public class StatsController {

    @Resource
    private StatsService statsService;

    @Resource
    private KnowledgeService knowledgeService;

    @Operation(summary = "看板概览指标")
    @GetMapping("/overview")
    public Result<Map<String, Object>> overview() {
        return Result.ok(statsService.overview());
    }

    @Operation(summary = "图表数据")
    @GetMapping("/charts")
    public Result<Map<String, Object>> charts() {
        return Result.ok(statsService.charts());
    }

    @Operation(summary = "大屏聚合数据")
    @GetMapping("/dashboard")
    public Result<Map<String, Object>> dashboard() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("overview", statsService.overview());
        data.put("charts", statsService.charts());
        data.put("knowledge", knowledgeService.stats());
        return Result.ok(data);
    }
}
