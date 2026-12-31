package com.controller.DevicelDashboard.mqtt;

import com.controller.DevicelDashboard.service.ConnectionHistory;
import com.controller.DevicelDashboard.service.PcService;
import lombok.RequiredArgsConstructor;
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken;
import org.eclipse.paho.client.mqttv3.MqttCallback;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// ESP32가 보낸 메시지를 해석한다.
@Component
@RequiredArgsConstructor
public class MqttMessageHandler implements MqttCallback {

    // 예: pc/group1/pc1/status -> ON, OFF
    private static final Pattern PC_STATUS = Pattern.compile("^pc/group(\\d{1,6})/pc(\\d{1,6})/status$");
    // 예: pc/group1/bridge/status -> ONLINE, OFFLINE
    private static final Pattern BOARD_STATUS = Pattern.compile("^pc/group(\\d{1,6})/bridge/status$");

    // 예: pc/group1/bridge/rssi -> -60
    private static final Pattern BOARD_RSSI = Pattern.compile("^pc/group(\\d{1,6})/bridge/rssi$");

    private final PcService pcService;
    private final BoardRegistry boards;
    private final ConnectionHistory history;

    // DB 오류로 저장하지 못한 상태가 있음. DB가 돌아오면 MqttConnector가 마지막 상태를 다시 받는다.
    private volatile boolean statusMissed;

    boolean isStatusMissed() {
        return statusMissed;
    }

    void resetStatusMissed() {
        statusMissed = false;
    }

    @Override
    public void messageArrived(String topic, MqttMessage message) {
        String payload = new String(message.getPayload(), StandardCharsets.UTF_8);
        System.out.println("[MQTT 수신] " + topic + " -> " + payload);

        Matcher board = BOARD_STATUS.matcher(topic);
        Matcher rssi = BOARD_RSSI.matcher(topic);
        Matcher pc = PC_STATUS.matcher(topic);
        if (board.matches() && (payload.equals("ONLINE") || payload.equals("OFFLINE"))) {
            int groupNo = Integer.parseInt(board.group(1));
            boolean online = payload.equals("ONLINE");
            boards.set(groupNo, BoardRegistry.State.valueOf(payload));
            if (online && !message.isRetained()) { // OFFLINE은 보드 대신 브로커가 보낸다.
                boards.messageReceived(groupNo);
            }
            // 브로커에 남아 있던 값이면 언제 바뀌었는지 알 수 없다.
            save(() -> history.recordBoard(groupNo, online, message.isRetained()));
        } else if (rssi.matches() && payload.matches("-\\d{1,3}")) {
            int groupNo = Integer.parseInt(rssi.group(1));
            boards.setRssi(groupNo, Integer.parseInt(payload));
            boards.messageReceived(groupNo);
        } else if (pc.matches() && (payload.equals("ON") || payload.equals("OFF"))) {
            int groupNo = Integer.parseInt(pc.group(1));
            int pcNo = Integer.parseInt(pc.group(2));
            if (!message.isRetained()) {
                boards.messageReceived(groupNo);
            }
            save(() -> pcService.updateStatusFromEsp32(groupNo, pcNo, payload));
        } else {
            System.out.println("[MQTT] 알 수 없는 메시지라 무시합니다: " + topic);
        }
    }

    private void save(Runnable task) {
        if (statusMissed) {
            return; // 어차피 전부 다시 받으므로 DB 연결 시간 초과를 메시지마다 기다리지 않는다.
        }
        try {
            task.run();
        } catch (RuntimeException e) {
            statusMissed = true;
            System.out.println("[DB] 상태 저장 실패. DB가 연결되면 다시 받습니다: " + e.getMessage());
        }
    }

    @Override
    public void connectionLost(Throwable cause) {
        System.out.println("[MQTT] 연결 끊김: " + cause);
    }

    @Override
    public void deliveryComplete(IMqttDeliveryToken token) {
    }
}
