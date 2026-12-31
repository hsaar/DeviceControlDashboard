package com.controller.DevicelDashboard.controller;

import com.controller.DevicelDashboard.dto.SystemStatusDto;
import com.controller.DevicelDashboard.entity.ConnectionLogEntity;
import com.controller.DevicelDashboard.mqtt.BoardRegistry;
import com.controller.DevicelDashboard.mqtt.BoardRegistry.State;
import com.controller.DevicelDashboard.repository.ConnectionLogRepository;
import com.controller.DevicelDashboard.repository.ConnectionLogRepository.Drops;
import com.controller.DevicelDashboard.service.ConnectionHistory;
import com.controller.DevicelDashboard.service.DatabaseBackup;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.lang.management.ManagementFactory;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequiredArgsConstructor
public class StatusController {

    private static final int DROP_DAYS = 7;
    private static final int LOG_COUNT = 30;

    private static final LocalDateTime STARTED_AT = LocalDateTime.ofInstant(
            Instant.ofEpochMilli(ManagementFactory.getRuntimeMXBean().getStartTime()), ZoneId.systemDefault());

    private final BoardRegistry boards;
    private final DatabaseBackup backup;
    private final ConnectionLogRepository logs;

    // 연결이 시작된 시각과 최근 끊김 횟수: GET http://localhost:8080/api/status
    @GetMapping("/api/status")
    public SystemStatusDto status() {
        LocalDateTime now = LocalDateTime.now();
        Map<Integer, ConnectionLogEntity> latest = logs.findLatest().stream()
                .collect(Collectors.toMap(ConnectionLogEntity::getGroupNo, l -> l));
        Map<Integer, Long> drops = logs.countDrops(now.minusDays(DROP_DAYS)).stream()
                .collect(Collectors.toMap(Drops::getGroupNo, Drops::getCount));

        Set<Integer> ids = new TreeSet<>(latest.keySet());
        ids.addAll(boards.getAll().keySet());
        ids.add(ConnectionHistory.BROKER);
        List<SystemStatusDto.Target> targets = ids.stream().map(id -> {
            State state = id != ConnectionHistory.BROKER ? boards.get(id)
                    : boards.isBrokerConnected() ? State.ONLINE : State.OFFLINE;
            ConnectionLogEntity log = latest.get(id);
            // 지금 상태와 다른 이력이면 아직 저장되지 않은 것이므로 시각을 알 수 없다.
            boolean known = log != null && state == (log.isOnline() ? State.ONLINE : State.OFFLINE);
            return new SystemStatusDto.Target(id, state, known ? log.getCreatedAt() : null,
                    known && log.isCheckedLater(), boards.getLastMessageAt(id), boards.getRssi(id), drops.getOrDefault(id, 0L));
        }).toList();
        return new SystemStatusDto(now, STARTED_AT, backup.lastBackupAt(), targets);
    }

    // 연결 이력(최신순 30개): GET http://localhost:8080/api/connection-logs?groupNo=1&before=100
    // 더 오래된 이력은 마지막으로 받은 id를 before로 보낸다.
    @GetMapping("/api/connection-logs")
    public List<ConnectionLogEntity> connectionLogs(@RequestParam(required = false) Integer groupNo,
                                                    @RequestParam(required = false) Long before) {
        return logs.search(groupNo, before, Limit.of(LOG_COUNT));
    }
}
