package com.controller.DevicelDashboard.repository;

import com.controller.DevicelDashboard.entity.AccountLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AccountLogRepository extends JpaRepository<AccountLogEntity, Long> {

    List<AccountLogEntity> findTop20ByIdLessThanOrderByIdDesc(long beforeId);
}
