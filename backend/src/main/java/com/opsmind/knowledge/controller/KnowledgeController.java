package com.opsmind.knowledge.controller;

import com.opsmind.auth.entity.SysUser;
import com.opsmind.auth.service.AuthService;
import com.opsmind.common.api.PageResult;
import com.opsmind.common.api.Result;
import com.opsmind.knowledge.entity.KbChunk;
import com.opsmind.knowledge.entity.KbDocument;
import com.opsmind.knowledge.service.KnowledgeService;
import com.opsmind.knowledge.service.VectorStoreService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@Tag(name = "RAG 知识库")
@RestController
@RequestMapping("/api/knowledge")
public class KnowledgeController {

    @Resource
    private KnowledgeService knowledgeService;

    @Resource
    private AuthService authService;

    @Operation(summary = "上传知识文档（PDF/Word/Markdown/TXT）")
    @PostMapping("/upload")
    public Result<KbDocument> upload(@RequestParam("file") MultipartFile file,
                                     @RequestParam(required = false) String title,
                                     @RequestParam(required = false) String category) {
        SysUser user = authService.currentUser();
        return Result.ok(knowledgeService.upload(file, title, category, user));
    }

    @Operation(summary = "文本知识入库（AI 沉淀）")
    @PostMapping("/digest")
    public Result<KbDocument> digest(@RequestParam String title,
                                     @RequestParam String content,
                                     @RequestParam(required = false) String category,
                                     @RequestParam(required = false) Long ticketId) {
        SysUser user = authService.currentUser();
        return Result.ok(knowledgeService.createDigestDraft(title, content,
                category == null ? "OTHER" : category, ticketId, user));
    }

    @Operation(summary = "知识文档分页列表")
    @GetMapping("/documents")
    public Result<PageResult<KbDocument>> documents(@RequestParam(required = false) String keyword,
                                                    @RequestParam(required = false) String status,
                                                    @RequestParam(required = false) String kind,
                                                    @RequestParam(defaultValue = "1") int page,
                                                    @RequestParam(defaultValue = "10") int size) {
        return Result.ok(knowledgeService.page(keyword, status, kind, page, size));
    }

    @Operation(summary = "知识文档详情（含分块）")
    @GetMapping("/documents/{id}")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        KbDocument document = knowledgeService.getDocument(id);
        List<KbChunk> chunks = knowledgeService.chunks(id);
        return Result.ok(Map.of("document", document, "chunks", chunks));
    }

    @Operation(summary = "删除知识文档")
    @DeleteMapping("/documents/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        knowledgeService.delete(id);
        return Result.ok();
    }

    @Operation(summary = "重新向量化")
    @PostMapping("/documents/{id}/reindex")
    public Result<Void> reindex(@PathVariable Long id) {
        knowledgeService.reindex(id);
        return Result.ok();
    }

    @Operation(summary = "审核 AI 沉淀知识（管理员）")
    @PostMapping("/documents/{id}/review")
    public Result<KbDocument> review(@PathVariable Long id,
                                     @RequestParam boolean approved,
                                     @RequestParam(required = false) String comment) {
        return Result.ok(knowledgeService.review(id, approved, comment, authService.currentUser()));
    }

    @Operation(summary = "语义检索（RAG 调试用）")
    @GetMapping("/search")
    public Result<List<VectorStoreService.RetrievedSegment>> search(@RequestParam String q,
                                                                    @RequestParam(required = false) Integer topK) {
        return Result.ok(knowledgeService.retrieve(q, topK));
    }

    @Operation(summary = "知识库统计")
    @GetMapping("/stats")
    public Result<Map<String, Object>> stats() {
        return Result.ok(knowledgeService.stats());
    }
}
