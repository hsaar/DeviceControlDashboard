package com.controller.DevicelDashboard.repository;

import com.controller.DevicelDashboard.entity.PcLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PcLogRepository extends JpaRepository<PcLogEntity, Long> {
}
