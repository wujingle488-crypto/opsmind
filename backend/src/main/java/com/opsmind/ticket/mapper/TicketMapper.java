package com.opsmind.ticket.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.opsmind.ticket.entity.Ticket;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

@Mapper
public interface TicketMapper extends BaseMapper<Ticket> {

    @Select("SELECT category AS label, COUNT(*) AS cnt FROM ticket WHERE deleted = 0 GROUP BY category")
    List<Map<String, Object>> countByCategory();

    @Select("SELECT status AS label, COUNT(*) AS cnt FROM ticket WHERE deleted = 0 GROUP BY status")
    List<Map<String, Object>> countByStatus();

    @Select("SELECT priority AS label, COUNT(*) AS cnt FROM ticket WHERE deleted = 0 GROUP BY priority")
    List<Map<String, Object>> countByPriority();

    @Select("SELECT source AS label, COUNT(*) AS cnt FROM ticket WHERE deleted = 0 GROUP BY source")
    List<Map<String, Object>> countBySource();

    @Select("SELECT COUNT(*) FROM ticket WHERE deleted = 0")
    long countAll();

    @Select("SELECT COUNT(*) FROM ticket WHERE deleted = 0 AND ai_resolved = 1")
    long countAiResolved();

    @Select("SELECT COUNT(*) FROM ticket WHERE deleted = 0 AND status IN ('PENDING','ASSIGNED')")
    long countUnfinished();

    @Select("SELECT ROUND(AVG(score), 1) FROM ticket WHERE deleted = 0 AND score IS NOT NULL")
    Double avgScore();

    @Select("SELECT COUNT(*) FROM ticket WHERE deleted = 0 AND engineer_id = #{engineerId} "
            + "AND status IN ('PENDING','ASSIGNED')")
    long countOpenByEngineer(@Param("engineerId") Long engineerId);
}
