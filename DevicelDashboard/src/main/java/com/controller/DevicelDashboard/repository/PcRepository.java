package com.controller.DevicelDashboard.repository;

import com.controller.DevicelDashboard.entity.PcEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface PcRepository extends JpaRepository<PcEntity, Long> {
    Optional<PcEntity> findByGroupNoAndPcNo(Integer groupNo, Integer pcNo);

    List<PcEntity> findByGroupNo(Integer groupNo);
}
