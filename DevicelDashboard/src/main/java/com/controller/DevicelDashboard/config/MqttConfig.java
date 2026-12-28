package com.controller.DevicelDashboard.config;

import com.controller.DevicelDashboard.service.PcService;
import org.eclipse.paho.client.mqttv3.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Configuration
public class MqttConfig {

    @Value("${mqtt.broker-url}")
    private String brokerUrl;

    @Value("${mqtt.client-id}")
    private String clientId;

    // 예: pc/group1/pc1/status
    private static final Pattern STATUS_PATTERN = Pattern.compile("^pc/group(\\d+)/pc(\\d+)/status$");

    @Bean
    public MqttClient mqttClient(PcService pcService) throws MqttException {
        MqttClient client = new MqttClient(brokerUrl, clientId);
        MqttConnectOptions options = new MqttConnectOptions();
        options.setAutomaticReconnect(true);
        options.setCleanSession(true);

        client.setCallback(new MqttCallbackExtended() {
            // 재연결되면 구독이 사라지므로 연결될 때마다 다시 구독한다.
            @Override
            public void connectComplete(boolean reconnect, String serverURI) {
                try {
                    client.subscribe("pc/+/+/status", 1);
                    System.out.println("[MQTT] 브로커 " + (reconnect ? "재연결" : "연결") + " 및 구독 완료: " + serverURI);
                } catch (MqttException e) {
                    System.out.println("[MQTT] 구독 실패: " + e);
                }
            }

            @Override
            public void connectionLost(Throwable cause) {
                System.out.println("[MQTT] 연결 끊김: " + cause.getMessage());
            }

            @Override
            public void messageArrived(String topic, MqttMessage message) {
                String payload = new String(message.getPayload());
                System.out.println("[MQTT 수신] " + topic + " -> " + payload);

                Matcher matcher = STATUS_PATTERN.matcher(topic);
                if (matcher.matches()) {
                    int groupNo = Integer.parseInt(matcher.group(1));
                    int pcNo = Integer.parseInt(matcher.group(2));
                    pcService.updateStatusFromEsp32(groupNo, pcNo, payload);
                }
            }

            @Override
            public void deliveryComplete(IMqttDeliveryToken token) {}
        });

        client.connect(options);

        return client;
    }
}
