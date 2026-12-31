package com.controller.DevicelDashboard.mqtt;

import lombok.RequiredArgsConstructor;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// ESP32 보드(group_no)별 연결 상태. 브로커에 남아 있는 값으로 복구되므로 DB에 저장하지 않는다.
@Component
@RequiredArgsConstructor
public class BoardRegistry {

    public enum State {
        ONLINE,
        OFFLINE,
        UNKNOWN // 브로커와 끊겼거나, 보드가 한 번도 접속하지 않음
    }

    private final MqttClient client;
    private final Map<Integer, State> boards = new ConcurrentHashMap<>();
    private final Map<Integer, Integer> signals = new ConcurrentHashMap<>();
    private final Map<Integer, LocalDateTime> lastMessages = new ConcurrentHashMap<>();

    public boolean isBrokerConnected() {
        return client.isConnected();
    }

    public State get(int groupNo) {
        return isBrokerConnected() ? boards.getOrDefault(groupNo, State.UNKNOWN) : State.UNKNOWN;
    }

    public Map<Integer, State> getAll() {
        return isBrokerConnected() ? Map.copyOf(boards) : Map.of();
    }

    /** 서버를 켠 뒤 보드에서 받은 메시지가 없으면 null */
    public LocalDateTime getLastMessageAt(int groupNo) {
        return lastMessages.get(groupNo);
    }

    /** Wi-Fi 신호 세기(dBm). 연결된 보드가 보낸 값이 없으면 null */
    public Integer getRssi(int groupNo) {
        return get(groupNo) == State.ONLINE ? signals.get(groupNo) : null;
    }

    void setRssi(int groupNo, int rssi) {
        signals.put(groupNo, rssi);
    }

    void messageReceived(int groupNo) {
        lastMessages.put(groupNo, LocalDateTime.now());
    }

    void set(int groupNo, State state) {
        boards.put(groupNo, state);
        if (state != State.ONLINE) {
            signals.remove(groupNo);
        }
    }

    void clear() {
        boards.clear();
        signals.clear();
    }
}
