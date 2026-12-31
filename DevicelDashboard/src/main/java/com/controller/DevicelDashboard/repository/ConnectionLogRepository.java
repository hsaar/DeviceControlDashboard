package com.controller.DevicelDashboard.repository;

import com.controller.DevicelDashboard.entity.ConnectionLogEntity;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ConnectionLogRepository extends JpaRepository<ConnectionLogEntity, Long> {

    interface Drops {
        int getGroupNo();
        long getCount();
    }

    Optional<ConnectionLogEntity> findFirstByGroupNoOrderByIdDesc(int groupNo);

    /** 대상마다 마지막 이력 하나 */
    @Query("select l from ConnectionLogEntity l where l.id in (select max(m.id) from ConnectionLogEntity m group by m.groupNo)")
    List<ConnectionLogEntity> findLatest();

    /** 연결되어 있다가 끊긴 횟수. 처음 확인할 때부터 끊겨 있던 것은 언제 끊겼는지 모르므로 세지 않는다. */
    @Query("""
            select l.groupNo as groupNo, count(l) as count from ConnectionLogEntity l
            where l.online = false and l.createdAt >= :from
              and exists (select 1 from ConnectionLogEntity m where m.groupNo = l.groupNo and m.id < l.id)
            group by l.groupNo
            """)
    List<Drops> countDrops(@Param("from") LocalDateTime from);

    /** 최신순. null인 조건은 무시하고, before보다 오래된 이력만 준다. */
    @Query("""
            select l from ConnectionLogEntity l
            where (:groupNo is null or l.groupNo = :groupNo) and (:before is null or l.id < :before)
            order by l.id desc
            """)
    List<ConnectionLogEntity> search(@Param("groupNo") Integer groupNo, @Param("before") Long before, Limit limit);

    @Transactional
    @Modifying
    @Query("delete from ConnectionLogEntity l where l.createdAt < :time and l.id not in :keep")
    int deleteBefore(@Param("time") LocalDateTime time, @Param("keep") List<Long> keep);
}
