package com.controller.DevicelDashboard.service;

import com.controller.DevicelDashboard.entity.ConnectionLogEntity;
import com.controller.DevicelDashboard.repository.ConnectionLogRepository;
import com.controller.DevicelDashboard.repository.PcLogRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

// 보관 기간이 지난 PC 기록과 연결 이력을 지운다. 계정 변경 기록(account_logs)은 지우지 않는다.
@Component
public class LogCleaner {

    private final PcLogRepository logs;
    private final ConnectionLogRepository connections;
    private final int retentionDays;

    public LogCleaner(PcLogRepository logs, ConnectionLogRepository connections,
                      @Value("${log.retention-days}") int retentionDays) {
        if (retentionDays < 1) {
            throw new IllegalArgumentException("log.retention-days는 1 이상이어야 합니다."); // 모든 기록이 지워지는 것을 막는다.
        }
        this.logs = logs;
        this.connections = connections;
        this.retentionDays = retentionDays;
    }

    // 서버를 켜고 1분 뒤, 그다음부터 하루에 한 번. 정한 시각에 서버가 꺼져 있어도 빠지지 않는다.
    @Scheduled(initialDelay = 1, fixedDelay = 24 * 60, timeUnit = TimeUnit.MINUTES)
    public void deleteOldLogs() {
        try {
            LocalDateTime time = LocalDateTime.now().minusDays(retentionDays);
            int count = logs.deleteBefore(time);
            // 마지막 이력은 지금 상태가 시작된 시각이므로 오래되어도 남긴다.
            List<Long> latest = connections.findLatest().stream().map(ConnectionLogEntity::getId).toList();
            if (!latest.isEmpty()) {
                count += connections.deleteBefore(time, latest);
            }
            System.out.println("[기록] " + retentionDays + "일이 지난 기록 " + count + "개 삭제");
        } catch (Exception e) {
            System.out.println("[기록] 오래된 기록 삭제 실패: " + e.getMessage());
        }
    }
}
