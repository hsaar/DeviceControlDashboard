package com.controller.DevicelDashboard.mqtt;

import lombok.RequiredArgsConstructor;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.springframework.stereotype.Component;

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

    public boolean isBrokerConnected() {
        return client.isConnected();
    }

    public State get(int groupNo) {
        return isBrokerConnected() ? boards.getOrDefault(groupNo, State.UNKNOWN) : State.UNKNOWN;
    }

    public Map<Integer, State> getAll() {
        return isBrokerConnected() ? Map.copyOf(boards) : Map.of();
    }

    void set(int groupNo, State state) {
        boards.put(groupNo, state);
    }

    void clear() {
        boards.clear();
    }
}
