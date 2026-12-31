package com.controller.DevicelDashboard.dto;

import com.controller.DevicelDashboard.mqtt.BoardRegistry;

import java.util.Map;

// backupFailed: 마지막 DB 백업이 실패했는지.
// boards: 보드 번호(group_no)별 상태. 접속한 적 없는 보드는 들어 있지 않다.
public record HealthDto(boolean dbConnected, boolean mqttConnected, boolean backupFailed,
                        Map<Integer, BoardRegistry.State> boards) {
}
