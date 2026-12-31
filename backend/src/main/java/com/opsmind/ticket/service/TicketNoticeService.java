package com.opsmind.ticket.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.opsmind.auth.entity.SysUser;
import com.opsmind.common.enums.RoleEnum;
import com.opsmind.common.exception.BizException;
import com.opsmind.ticket.entity.Ticket;
import com.opsmind.ticket.entity.TicketNotice;
import com.opsmind.ticket.mapper.TicketNoticeMapper;
import com.opsmind.ticket.mq.TicketAssignMessage;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class TicketNoticeService {

    @Resource
    private TicketNoticeMapper ticketNoticeMapper;

    public void createFromAssign(Ticket ticket) {
        TicketAssignMessage message = new TicketAssignMessage();
        message.setTicketId(ticket.getId());
        message.setTicketNo(ticket.getTicketNo());
        message.setTitle(ticket.getTitle());
        message.setPriority(ticket.getPriority());
        message.setEngineerId(ticket.getEngineerId());
        message.setEngineerName(ticket.getEngineerName());
        createFromMessage(message);
    }

    public void createFromMessage(TicketAssignMessage message) {
        if (message.getEngineerId() == null || message.getTicketId() == null) {
            return;
        }
        Long exists = ticketNoticeMapper.selectCount(Wrappers.<TicketNotice>lambdaQuery()
                .eq(TicketNotice::getTicketId, message.getTicketId())
                .eq(TicketNotice::getEngineerId, message.getEngineerId())
                .eq(TicketNotice::getReadFlag, 0));
        if (exists != null && exists > 0) {
            return;
        }
        TicketNotice notice = new TicketNotice();
        notice.setTicketId(message.getTicketId());
        notice.setTicketNo(message.getTicketNo());
        notice.setTitle(message.getTitle());
        notice.setPriority(message.getPriority());
        notice.setEngineerId(message.getEngineerId());
        notice.setReadFlag(0);
        notice.setCreateTime(LocalDateTime.now());
        ticketNoticeMapper.insert(notice);
    }

    public List<TicketNotice> unread(SysUser user) {
        requireEngineer(user);
        return ticketNoticeMapper.selectList(Wrappers.<TicketNotice>lambdaQuery()
                .eq(TicketNotice::getEngineerId, user.getId())
                .eq(TicketNotice::getReadFlag, 0)
                .orderByDesc(TicketNotice::getCreateTime));
    }

    public void markRead(SysUser user) {
        requireEngineer(user);
        TicketNotice patch = new TicketNotice();
        patch.setReadFlag(1);
        ticketNoticeMapper.update(patch, Wrappers.<TicketNotice>lambdaQuery()
                .eq(TicketNotice::getEngineerId, user.getId())
                .eq(TicketNotice::getReadFlag, 0));
    }

    private void requireEngineer(SysUser user) {
        if (!RoleEnum.ENGINEER.name().equals(user.getRole())) {
            throw new BizException("仅运维人员可查看派单通知");
        }
    }
}
