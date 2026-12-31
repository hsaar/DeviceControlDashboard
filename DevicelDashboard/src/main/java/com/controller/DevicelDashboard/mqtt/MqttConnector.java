package com.controller.DevicelDashboard.mqtt;

import com.controller.DevicelDashboard.service.ConnectionHistory;
import com.controller.DevicelDashboard.service.DatabaseHealth;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

// 브로커 연결을 유지한다. 브로커가 꺼져 있어도 서버는 시작되고, 5초마다 다시 연결을 시도한다.
@Component
@RequiredArgsConstructor
public class MqttConnector {

    private static final String[] TOPICS = {"pc/+/bridge/status", "pc/+/bridge/rssi", "pc/+/+/status"};

    private final MqttClient client;
    private final MqttConnectOptions options;
    private final MqttMessageHandler handler;
    private final BoardRegistry boards;
    private final DatabaseHealth database;
    private final ConnectionHistory history;

    private boolean firstTry = true; // 서버를 켜기 전에 바뀐 상태일 수 있어 정확한 시각을 모른다.
    private boolean wasConnected;
    private boolean failureLogged;

    @Scheduled(fixedDelay = 5000)
    public void connectIfNeeded() {
        try {
            if (client.isConnected()) {
                history.recordBroker(true, false); // 연결할 때 저장하지 못했으면 다시 저장한다.
                if (handler.isStatusMissed() && database.isUp()) {
                    handler.resetStatusMissed();
                    subscribe(); // 다시 구독하면 브로커가 마지막 상태를 다시 보내 준다.
                }
                return;
            }
            if (wasConnected) { // 곧바로 다시 연결되어도 끊겼던 것을 남긴다.
                wasConnected = false;
                history.recordBroker(false, false);
            }
            client.setCallback(handler);
            boards.clear(); // 끊긴 동안의 보드 상태는 알 수 없다. 구독하면 브로커가 마지막 값을 다시 보내 준다.
            handler.resetStatusMissed();
            client.connect(options);
            subscribe();
            failureLogged = false;
            wasConnected = true;
            history.recordBroker(true, firstTry);
            firstTry = false;
            System.out.println("[MQTT] 브로커 연결 및 구독 완료: " + client.getServerURI());
        } catch (MqttException e) {
            if (!failureLogged) { // 꺼져 있는 동안 같은 로그가 쌓이지 않게 한 번만 남김
                System.out.println("[MQTT] 브로커 연결 실패. 5초마다 다시 시도합니다: " + e);
                failureLogged = true;
            }
            history.recordBroker(false, firstTry);
            firstTry = false;
        }
    }

    private void subscribe() throws MqttException {
        try {
            client.subscribe(TOPICS, new int[]{1, 0, 1});
        } catch (MqttException e) {
            // 구독 없이 연결만 남으면 상태를 받지 못하므로 끊고 다시 시도한다.
            client.disconnectForcibly(0, 1000);
            throw e;
        }
    }

    @PreDestroy
    void close() {
        try {
            if (client.isConnected()) {
                client.disconnect(1000);
            }
            client.close();
        } catch (MqttException e) {
            System.out.println("[MQTT] 종료 중 오류: " + e);
        }
    }
}
