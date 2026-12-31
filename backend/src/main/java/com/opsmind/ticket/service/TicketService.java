package com.opsmind.ticket.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.opsmind.auth.entity.SysUser;
import com.opsmind.auth.mapper.SysUserMapper;
import com.opsmind.common.api.PageResult;
import com.opsmind.common.enums.RoleEnum;
import com.opsmind.common.enums.TicketCategory;
import com.opsmind.common.enums.TicketPriority;
import com.opsmind.common.enums.TicketStatus;
import com.opsmind.common.exception.BizException;
import com.opsmind.ticket.dto.TicketCreateRequest;
import com.opsmind.ticket.dto.TicketDetailVO;
import com.opsmind.ticket.dto.TicketHandleRequest;
import com.opsmind.ticket.dto.TicketQuery;
import com.opsmind.ticket.entity.Ticket;
import com.opsmind.ticket.entity.TicketRecord;
import com.opsmind.ticket.mapper.TicketMapper;
import com.opsmind.ticket.mapper.TicketRecordMapper;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 工单业务：创建、流转、派单、处理、评价
 */
@Service
public class TicketService {

    @Resource
    private TicketMapper ticketMapper;

    @Resource
    private TicketRecordMapper ticketRecordMapper;

    @Resource
    private SysUserMapper sysUserMapper;

    @Resource
    private DispatchService dispatchService;

    @Resource
    private com.opsmind.ticket.mq.TicketAssignPublisher ticketAssignPublisher;

    /**
     * 创建工单。source = MANUAL / AI
     */
    @Transactional(rollbackFor = Exception.class)
    public Ticket create(TicketCreateRequest request, SysUser reporter, String source) {
        TicketCategory category = StringUtils.hasText(request.getCategory())
                ? TicketCategory.of(request.getCategory())
                : TicketCategory.detectByKeyword(request.getTitle() + " " + request.getDescription());
        TicketPriority priority = StringUtils.hasText(request.getPriority())
                ? TicketPriority.of(request.getPriority())
                : TicketPriority.detectByKeyword(request.getDescription());

        Ticket ticket = new Ticket();
        ticket.setTicketNo(nextTicketNo());
        ticket.setTitle(request.getTitle());
        ticket.setDescription(request.getDescription());
        ticket.setCategory(category.name());
        ticket.setPriority(priority.name());
        ticket.setStatus(TicketStatus.PENDING.name());
        ticket.setSource(source);
        ticket.setReporterId(reporter.getId());
        ticket.setReporterName(reporter.getRealName());
        ticket.setDept(StringUtils.hasText(request.getDept()) ? request.getDept() : dispatchService.deptOf(category));
        ticket.setAiSummary(request.getAiSummary());
        ticket.setAiSolution(request.getAiSolution());
        ticket.setAiResolved(0);
        ticket.setSessionId(request.getSessionId());
        if (request.getAttachmentPath() != null && request.getAttachmentPath().startsWith("ticket/")) {
            ticket.setAttachmentName(request.getAttachmentName());
            ticket.setAttachmentPath(request.getAttachmentPath());
            ticket.setAttachmentType(request.getAttachmentType());
        }
        ticket.setCreateTime(LocalDateTime.now());
        ticket.setUpdateTime(LocalDateTime.now());
        ticketMapper.insert(ticket);

        addRecord(ticket, "CREATE", null, TicketStatus.PENDING.name(),
                "AI".equals(source) ? "AI 助手根据对话内容自动创建工单" : "用户手动创建工单", reporter);
        return ticket;
    }

    /** 列表查询，按角色做数据隔离 */
    public PageResult<Ticket> page(TicketQuery query, SysUser user) {
        Page<Ticket> page = new Page<>(query.getPage(), query.getSize());
        var wrapper = Wrappers.<Ticket>lambdaQuery()
                .eq(StringUtils.hasText(query.getStatus()), Ticket::getStatus, query.getStatus())
                .eq(StringUtils.hasText(query.getCategory()), Ticket::getCategory, query.getCategory())
                .eq(StringUtils.hasText(query.getPriority()), Ticket::getPriority, query.getPriority())
                .and(StringUtils.hasText(query.getKeyword()), w -> w
                        .like(Ticket::getTitle, query.getKeyword())
                        .or().like(Ticket::getTicketNo, query.getKeyword())
                        .or().like(Ticket::getDescription, query.getKeyword()));

        RoleEnum role = RoleEnum.of(user.getRole());
        boolean mine = Boolean.TRUE.equals(query.getMine());
        if (mine || role == RoleEnum.USER) {
            wrapper.eq(Ticket::getReporterId, user.getId());
        } else if (role == RoleEnum.ENGINEER) {
            wrapper.and(w -> w.eq(Ticket::getEngineerId, user.getId())
                    .or().isNull(Ticket::getEngineerId));
        }
        wrapper.orderByDesc(Ticket::getCreateTime);
        IPage<Ticket> result = ticketMapper.selectPage(page, wrapper);
        return PageResult.of(result);
    }

    public TicketDetailVO detail(Long id, SysUser user) {
        Ticket ticket = getTicket(id);
        checkReadable(ticket, user);
        TicketDetailVO vo = new TicketDetailVO();
        vo.setTicket(ticket);
        vo.setCategoryLabel(TicketCategory.of(ticket.getCategory()).getLabel());
        vo.setPriorityLabel(TicketPriority.of(ticket.getPriority()).getLabel());
        vo.setStatusLabel(TicketStatus.of(ticket.getStatus()).getLabel());
        vo.setRecords(records(id));
        return vo;
    }

    public List<TicketRecord> records(Long ticketId) {
        return ticketRecordMapper.selectList(Wrappers.<TicketRecord>lambdaQuery()
                .eq(TicketRecord::getTicketId, ticketId)
                .orderByAsc(TicketRecord::getCreateTime));
    }

    /** 人工派单（管理员） */
    @Transactional(rollbackFor = Exception.class)
    public Ticket assign(Long ticketId, Long engineerId, SysUser operator) {
        Ticket ticket = getTicket(ticketId);
        SysUser engineer = sysUserMapper.selectById(engineerId);
        if (engineer == null || !RoleEnum.ENGINEER.name().equals(engineer.getRole())) {
            throw new BizException("指定的处理人不存在或不是运维人员");
        }
        return doAssign(ticket, engineer, operator);
    }

    /** 智能派单：按技能匹配 + 负载均衡推荐工程师 */
    @Transactional(rollbackFor = Exception.class)
    public Ticket autoAssign(Long ticketId, SysUser operator) {
        Ticket ticket = getTicket(ticketId);
        DispatchService.DispatchResult result = dispatchService.recommend(
                TicketCategory.of(ticket.getCategory()), ticket.getDept());
        if (result == null || result.engineer() == null) {
            throw new BizException("暂无可用的运维人员");
        }
        ticket.setDept(result.dept());
        return doAssign(ticket, result.engineer(), operator);
    }

    private Ticket doAssign(Ticket ticket, SysUser engineer, SysUser operator) {
        TicketStatus from = TicketStatus.of(ticket.getStatus());
        if (!from.canTransitTo(TicketStatus.ASSIGNED)) {
            throw new BizException("当前状态【" + from.getLabel() + "】不允许派单");
        }
        ticket.setStatus(TicketStatus.ASSIGNED.name());
        ticket.setEngineerId(engineer.getId());
        ticket.setEngineerName(engineer.getRealName());
        ticket.setAssignTime(LocalDateTime.now());
        ticket.setUpdateTime(LocalDateTime.now());
        ticketMapper.updateById(ticket);
        addRecord(ticket, "ASSIGN", from.name(), TicketStatus.ASSIGNED.name(),
                "派单给 " + engineer.getDept() + " " + engineer.getRealName(), operator);
        ticketAssignPublisher.publishAfterCommit(ticket);
        return ticket;
    }

    /** 运维人员处理完成（提交解决方案） */
    @Transactional(rollbackFor = Exception.class)
    public Ticket resolve(TicketHandleRequest request, SysUser operator) {
        Ticket ticket = getTicket(request.getTicketId());
        TicketStatus from = TicketStatus.of(ticket.getStatus());
        if (!from.canTransitTo(TicketStatus.RESOLVED)) {
            throw new BizException("当前状态【" + from.getLabel() + "】不允许标记为已解决");
        }
        if (!StringUtils.hasText(request.getSolution())) {
            throw new BizException("请填写解决方案");
        }
        ticket.setStatus(TicketStatus.RESOLVED.name());
        ticket.setSolution(request.getSolution());
        ticket.setFinishTime(LocalDateTime.now());
        ticket.setUpdateTime(LocalDateTime.now());
        ticketMapper.updateById(ticket);
        addRecord(ticket, "RESOLVE", from.name(), TicketStatus.RESOLVED.name(), request.getSolution(), operator);
        return ticket;
    }

    /** 用户关闭工单并评价 */
    @Transactional(rollbackFor = Exception.class)
    public Ticket close(TicketHandleRequest request, SysUser operator) {
        Ticket ticket = getTicket(request.getTicketId());
        if (!operator.getId().equals(ticket.getReporterId())) {
            throw new BizException("只有报障人可以确认解决并评价");
        }
        TicketStatus from = TicketStatus.of(ticket.getStatus());
        if (!from.canTransitTo(TicketStatus.CLOSED)) {
            throw new BizException("当前状态【" + from.getLabel() + "】不允许关闭");
        }
        ticket.setStatus(TicketStatus.CLOSED.name());
        ticket.setCloseTime(LocalDateTime.now());
        ticket.setUpdateTime(LocalDateTime.now());
        if (request.getScore() != null) {
            ticket.setScore(request.getScore());
        }
        ticket.setRemark(request.getRemark());
        ticketMapper.updateById(ticket);
        addRecord(ticket, "CLOSE", from.name(), TicketStatus.CLOSED.name(),
                "用户确认解决" + (request.getScore() == null ? "" : "，评分 " + request.getScore() + " 分"), operator);
        return ticket;
    }

    /** AI 自助解决（用户在 AI 会话中点击“已解决”） */
    @Transactional(rollbackFor = Exception.class)
    public Ticket aiResolve(Long ticketId, String solution) {
        Ticket ticket = getTicket(ticketId);
        ticket.setAiResolved(1);
        if (TicketStatus.of(ticket.getStatus()).canTransitTo(TicketStatus.RESOLVED)) {
            ticket.setStatus(TicketStatus.RESOLVED.name());
            ticket.setSolution(solution);
            ticket.setFinishTime(LocalDateTime.now());
        }
        ticket.setUpdateTime(LocalDateTime.now());
        ticketMapper.updateById(ticket);
        addRecord(ticket, "AI_RESOLVE", null, ticket.getStatus(), "AI 建议方案已解决该问题，未占用人工工时", null);
        return ticket;
    }

    @Transactional(rollbackFor = Exception.class)
    public Ticket cancel(Long ticketId, SysUser operator) {
        Ticket ticket = getTicket(ticketId);
        TicketStatus from = TicketStatus.of(ticket.getStatus());
        if (!from.canTransitTo(TicketStatus.CANCELED)) {
            throw new BizException("当前状态不允许取消");
        }
        ticket.setStatus(TicketStatus.CANCELED.name());
        ticket.setUpdateTime(LocalDateTime.now());
        ticketMapper.updateById(ticket);
        addRecord(ticket, "CANCEL", from.name(), TicketStatus.CANCELED.name(), "工单已取消", operator);
        return ticket;
    }

    @Transactional(rollbackFor = Exception.class)
    public void comment(Long ticketId, String content, SysUser operator) {
        Ticket ticket = getTicket(ticketId);
        if (!StringUtils.hasText(content)) {
            throw new BizException("请输入沟通内容");
        }
        addRecord(ticket, "COMMENT", ticket.getStatus(), ticket.getStatus(), content, operator);
    }

    public Ticket getTicket(Long id) {
        Ticket ticket = ticketMapper.selectById(id);
        if (ticket == null) {
            throw new BizException("工单不存在");
        }
        return ticket;
    }

    /** 供 AI 查询历史相似工单 */
    public List<Ticket> similar(String category, String keyword, int limit) {
        return ticketMapper.selectList(Wrappers.<Ticket>lambdaQuery()
                .eq(StringUtils.hasText(category), Ticket::getCategory, category)
                .and(StringUtils.hasText(keyword), w -> w.like(Ticket::getTitle, keyword)
                        .or().like(Ticket::getDescription, keyword))
                .in(Ticket::getStatus, List.of(TicketStatus.RESOLVED.name(), TicketStatus.CLOSED.name()))
                .orderByDesc(Ticket::getFinishTime)
                .last("limit " + limit));
    }

    public List<Ticket> recentByReporter(Long reporterId, int limit) {
        return ticketMapper.selectList(Wrappers.<Ticket>lambdaQuery()
                .eq(Ticket::getReporterId, reporterId)
                .orderByDesc(Ticket::getCreateTime)
                .last("limit " + limit));
    }

    public Ticket findByNo(String ticketNo) {
        return ticketMapper.selectOne(Wrappers.<Ticket>lambdaQuery().eq(Ticket::getTicketNo, ticketNo));
    }

    private void checkReadable(Ticket ticket, SysUser user) {
        RoleEnum role = RoleEnum.of(user.getRole());
        if (role == RoleEnum.ADMIN) {
            return;
        }
        if (role == RoleEnum.USER && !user.getId().equals(ticket.getReporterId())) {
            throw new BizException(403, "无权查看该工单");
        }
    }

    private void addRecord(Ticket ticket, String action, String from, String to, String content, SysUser operator) {
        TicketRecord record = new TicketRecord();
        record.setTicketId(ticket.getId());
        record.setAction(action);
        record.setFromStatus(from);
        record.setToStatus(to);
        record.setContent(content);
        if (operator != null) {
            record.setOperatorId(operator.getId());
            record.setOperatorName(operator.getRealName());
        } else {
            record.setOperatorName("AI 助手");
        }
        record.setCreateTime(LocalDateTime.now());
        ticketRecordMapper.insert(record);
    }

    /** 工单号：TK + yyyyMMdd + 4 位序号 */
    private synchronized String nextTicketNo() {
        String prefix = "TK" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        Long count = ticketMapper.selectCount(Wrappers.<Ticket>lambdaQuery()
                .likeRight(Ticket::getTicketNo, prefix));
        long seq = (count == null ? 0 : count) + 1;
        String no = prefix + String.format("%04d", seq);
        while (ticketMapper.selectCount(Wrappers.<Ticket>lambdaQuery().eq(Ticket::getTicketNo, no)) > 0) {
            seq++;
            no = prefix + String.format("%04d", seq);
        }
        return no;
    }
}
