package com.controller.DevicelDashboard.controller;

import com.controller.DevicelDashboard.dto.HealthDto;
import com.controller.DevicelDashboard.mqtt.BoardRegistry;
import com.controller.DevicelDashboard.service.DatabaseBackup;
import com.controller.DevicelDashboard.service.DatabaseHealth;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class HealthController {

    private final DatabaseHealth database;
    private final DatabaseBackup backup;
    private final BoardRegistry boards;

    // MySQL, MQTT 브로커, 보드의 연결 상태: GET http://localhost:8080/api/health
    @GetMapping("/api/health")
    public HealthDto health() {
        return new HealthDto(database.isUp(), boards.isBrokerConnected(), backup.isFailed(), boards.getAll());
    }
}
