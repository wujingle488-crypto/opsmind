package com.opsmind.ticket.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import com.opsmind.auth.entity.SysUser;
import com.opsmind.auth.service.AuthService;
import com.opsmind.common.api.PageResult;
import com.opsmind.common.api.Result;
import com.opsmind.ticket.dto.TicketCreateRequest;
import com.opsmind.ticket.dto.TicketDetailVO;
import com.opsmind.ticket.dto.TicketDraftVO;
import com.opsmind.ticket.dto.TicketHandleRequest;
import com.opsmind.ticket.dto.TicketQuery;
import com.opsmind.ticket.entity.Ticket;
import com.opsmind.ticket.service.TicketIntakeService;
import com.opsmind.ticket.service.TicketService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Path;

@Tag(name = "工单管理")
@RestController
@RequestMapping("/api/tickets")
public class TicketController {

    @Resource
    private TicketService ticketService;

    @Resource
    private AuthService authService;

    @Resource
    private TicketIntakeService ticketIntakeService;

    @Resource
    private com.opsmind.ai.service.KnowledgeAgent knowledgeAgent;

    @Resource
    private com.opsmind.ticket.service.TicketNoticeService ticketNoticeService;

    @Operation(summary = "创建工单")
    @PostMapping
    public Result<Ticket> create(@Valid @RequestBody TicketCreateRequest request) {
        SysUser user = authService.currentUser();
        return Result.ok(ticketService.create(request, user, "MANUAL"));
    }

    @Operation(summary = "上传故障描述文件 / 故障截图，AI 识别后生成工单草稿")
    @PostMapping("/analyze")
    public Result<TicketDraftVO> analyze(@RequestParam("file") MultipartFile file) {
        authService.currentUser();
        return Result.ok(ticketIntakeService.analyze(file));
    }

    @Operation(summary = "预览或下载工单附件")
    @GetMapping("/{id}/attachment")
    public ResponseEntity<org.springframework.core.io.Resource> attachment(@PathVariable Long id) {
        SysUser user = authService.currentUser();
        Ticket ticket = ticketService.detail(id, user).getTicket();
        if (ticket.getAttachmentPath() == null) {
            throw new com.opsmind.common.exception.BizException("该工单没有附件");
        }
        Path path = ticketIntakeService.resolve(ticket.getAttachmentPath());
        if (!java.nio.file.Files.exists(path)) {
            throw new com.opsmind.common.exception.BizException("附件已不存在");
        }
        String name = ticket.getAttachmentName() == null ? path.getFileName().toString() : ticket.getAttachmentName();
        MediaType mediaType = "IMAGE".equals(ticket.getAttachmentType())
                ? MediaTypeFactory.getMediaType(name).orElse(MediaType.APPLICATION_OCTET_STREAM)
                : MediaType.APPLICATION_OCTET_STREAM;
        try {
            String encoded = java.net.URLEncoder.encode(name, java.nio.charset.StandardCharsets.UTF_8)
                    .replace("+", "%20");
            org.springframework.core.io.Resource resource = new FileSystemResource(path);
            return ResponseEntity.ok()
                    .contentType(mediaType)
                    .header("Content-Disposition", "inline; filename*=UTF-8''" + encoded)
                    .body(resource);
        } catch (Exception e) {
            throw new com.opsmind.common.exception.BizException("附件读取失败");
        }
    }

    @Operation(summary = "工单分页列表")
    @GetMapping
    public Result<PageResult<Ticket>> page(TicketQuery query) {
        return Result.ok(ticketService.page(query, authService.currentUser()));
    }

    @Operation(summary = "运维人员未读派单通知")
    @GetMapping("/notices")
    public Result<java.util.List<com.opsmind.ticket.entity.TicketNotice>> notices() {
        return Result.ok(ticketNoticeService.unread(authService.currentUser()));
    }

    @Operation(summary = "将当前运维人员的派单通知标为已读")
    @PostMapping("/notices/read")
    public Result<Void> readNotices() {
        ticketNoticeService.markRead(authService.currentUser());
        return Result.ok();
    }

    @Operation(summary = "工单详情")
    @GetMapping("/{id}")
    public Result<TicketDetailVO> detail(@PathVariable Long id) {
        return Result.ok(ticketService.detail(id, authService.currentUser()));
    }

    @Operation(summary = "人工派单（管理员）")
    @SaCheckRole("ADMIN")
    @PostMapping("/{id}/assign")
    public Result<Ticket> assign(@PathVariable Long id, @RequestParam Long engineerId) {
        return Result.ok(ticketService.assign(id, engineerId, authService.currentUser()));
    }

    @Operation(summary = "智能派单（管理员）")
    @SaCheckRole("ADMIN")
    @PostMapping("/{id}/auto-assign")
    public Result<Ticket> autoAssign(@PathVariable Long id) {
        return Result.ok(ticketService.autoAssign(id, authService.currentUser()));
    }

    @Operation(summary = "提交解决方案")
    @PostMapping("/resolve")
    public Result<Ticket> resolve(@Valid @RequestBody TicketHandleRequest request) {
        return Result.ok(ticketService.resolve(request, authService.currentUser()));
    }

    @Operation(summary = "关闭工单并评价")
    @PostMapping("/close")
    public Result<Ticket> close(@Valid @RequestBody TicketHandleRequest request) {
        return Result.ok(ticketService.close(request, authService.currentUser()));
    }

    @Operation(summary = "取消工单")
    @PostMapping("/{id}/cancel")
    public Result<Ticket> cancel(@PathVariable Long id) {
        return Result.ok(ticketService.cancel(id, authService.currentUser()));
    }

    @Operation(summary = "工单沟通留言")
    @PostMapping("/{id}/comment")
    public Result<Void> comment(@PathVariable Long id, @RequestParam String content) {
        ticketService.comment(id, content, authService.currentUser());
        return Result.ok();
    }

    @Operation(summary = "知识总结：AI 把处理过程沉淀为知识条目（待审核）")
    @SaCheckRole(value = {"ADMIN", "ENGINEER"}, mode = cn.dev33.satoken.annotation.SaMode.OR)
    @PostMapping("/{id}/summarize")
    public Result<com.opsmind.knowledge.entity.KbDocument> summarize(@PathVariable Long id) {
        Ticket ticket = ticketService.getTicket(id);
        return Result.ok(knowledgeAgent.summarize(ticket, ticketService.records(id), authService.currentUser()));
    }
}
