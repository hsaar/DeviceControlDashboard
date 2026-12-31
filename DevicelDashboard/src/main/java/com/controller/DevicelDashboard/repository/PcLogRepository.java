package com.controller.DevicelDashboard.repository;

import com.controller.DevicelDashboard.dto.PcLogDto;
import com.controller.DevicelDashboard.entity.PcLogEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

public interface PcLogRepository extends JpaRepository<PcLogEntity, Long> {

    // null인 조건은 무시한다. from 이상, until 미만. id 순서가 저장된 순서이므로 최신순 정렬에 쓴다.
    @Query("""
            select new com.controller.DevicelDashboard.dto.PcLogDto(
                l.id, p.groupNo, p.pcNo, p.name, l.eventType, l.value, l.createdAt, l.username)
            from PcLogEntity l left join PcEntity p on p.id = l.pcId
            where (:groupNo is null or p.groupNo = :groupNo)
              and (:pcNo is null or p.pcNo = :pcNo)
              and (:type is null or l.eventType = :type)
              and (:from is null or l.createdAt >= :from)
              and (:until is null or l.createdAt < :until)
            order by l.id desc
            """)
    Page<PcLogDto> search(@Param("groupNo") Integer groupNo, @Param("pcNo") Integer pcNo,
                          @Param("type") String type, @Param("from") LocalDateTime from,
                          @Param("until") LocalDateTime until, Pageable pageable);

    @Transactional
    @Modifying
    @Query("delete from PcLogEntity l where l.createdAt < :time")
    int deleteBefore(@Param("time") LocalDateTime time);
}
