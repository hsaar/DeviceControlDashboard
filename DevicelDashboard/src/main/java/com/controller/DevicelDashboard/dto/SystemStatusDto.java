package com.controller.DevicelDashboard.dto;

import com.controller.DevicelDashboard.mqtt.BoardRegistry;

import java.time.LocalDateTime;
import java.util.List;

// now: 서버의 현재 시각. 화면에서 지난 시간을 계산할 때 쓴다.
// lastBackupAt: 백업 파일이 없으면 null
public record SystemStatusDto(LocalDateTime now, LocalDateTime startedAt, LocalDateTime lastBackupAt,
                              List<Target> targets) {

    // groupNo: 보드 번호. 0이면 Mosquitto
    // since: 지금 상태가 시작된 시각. 알 수 없으면 null. checkedLater가 true면 그 전부터일 수 있다.
    // lastMessageAt: 서버를 켠 뒤 보드에서 마지막으로 메시지를 받은 시각
    // rssi: 보드의 Wi-Fi 신호 세기(dBm). 모르면 null
    public record Target(int groupNo, BoardRegistry.State state, LocalDateTime since, boolean checkedLater,
                         LocalDateTime lastMessageAt, Integer rssi, long recentDrops) {
    }
}
