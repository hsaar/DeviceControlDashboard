package com.controller.DevicelDashboard.service;

import com.controller.DevicelDashboard.entity.ConnectionLogEntity;
import com.controller.DevicelDashboard.repository.ConnectionLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

// Mosquitto와 보드의 연결이 바뀔 때마다 한 줄씩 저장한다. 같은 상태가 다시 오면 저장하지 않는다.
@Service
@RequiredArgsConstructor
public class ConnectionHistory {

    public static final int BROKER = 0; // 보드 번호는 1부터

    private final ConnectionLogRepository logs;
    private final Map<Integer, Boolean> saved = new HashMap<>(); // DB에 저장된 마지막 상태

    /** checkedLater: 서버가 꺼져 있던 동안 바뀌었을 수 있어 정확한 시각을 모름. DB 오류면 예외가 난다. */
    public synchronized void recordBoard(int groupNo, boolean online, boolean checkedLater) {
        if (groupNo > BROKER) {
            record(groupNo, online, checkedLater);
        }
    }

    /** 5초마다 불리므로 DB 오류로 저장하지 못하면 다음에 다시 저장한다. */
    public synchronized void recordBroker(boolean online, boolean checkedLater) {
        try {
            record(BROKER, online, checkedLater);
        } catch (RuntimeException e) {
            System.out.println("[DB] Mosquitto 연결 이력 저장 실패: " + e.getMessage());
        }
    }

    private void record(int groupNo, boolean online, boolean checkedLater) {
        if (!saved.containsKey(groupNo)) {
            logs.findFirstByGroupNoOrderByIdDesc(groupNo).ifPresent(l -> saved.put(groupNo, l.isOnline()));
        }
        if (!Boolean.valueOf(online).equals(saved.get(groupNo))) {
            logs.save(new ConnectionLogEntity(null, groupNo, online, checkedLater, LocalDateTime.now()));
            saved.put(groupNo, online);
        }
    }
}
