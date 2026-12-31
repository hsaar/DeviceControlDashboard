package com.controller.DevicelDashboard.config;

import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

// 클라이언트만 만든다. 연결과 재연결은 MqttConnector가 맡는다.
@Configuration
@EnableScheduling
public class MqttConfig {

    @Bean(destroyMethod = "") // 종료는 MqttConnector가 처리
    public MqttClient mqttClient(@Value("${mqtt.broker-url}") String brokerUrl,
                                 @Value("${mqtt.client-id}") String clientId) throws MqttException {
        MqttClient client = new MqttClient(brokerUrl, clientId);
        client.setTimeToWait(3000); // 브로커가 응답하지 않아도 요청이 끝없이 멈추지 않게 함
        return client;
    }

    // 비밀번호가 비어 있으면 계정 없이 접속한다.
    @Bean
    public MqttConnectOptions mqttConnectOptions(@Value("${mqtt.username}") String username,
                                                 @Value("${mqtt.password:}") String password) {
        MqttConnectOptions options = new MqttConnectOptions();
        options.setCleanSession(true);
        options.setConnectionTimeout(5);
        if (!password.isBlank()) {
            options.setUserName(username);
            options.setPassword(password.toCharArray());
        }
        return options;
    }
}
