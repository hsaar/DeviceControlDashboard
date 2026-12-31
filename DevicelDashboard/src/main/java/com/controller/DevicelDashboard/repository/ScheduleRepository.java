package com.controller.DevicelDashboard.repository;

import com.controller.DevicelDashboard.entity.ScheduleEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

public interface ScheduleRepository extends JpaRepository<ScheduleEntity, Long> {

    List<ScheduleEntity> findByTime(String time);

    List<ScheduleEntity> findAllByOrderByTimeAscIdAsc();

    // 결과만 저장한다. 그 사이에 고치거나 지운 예약을 되돌리지 않는다.
    @Transactional
    @Modifying
    @Query("update ScheduleEntity s set s.lastRunAt = :at, s.lastResult = :result where s.id = :id")
    void saveResult(long id, LocalDateTime at, String result);
}
