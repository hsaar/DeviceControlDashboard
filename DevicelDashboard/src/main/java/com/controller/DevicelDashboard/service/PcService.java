package com.controller.DevicelDashboard.service;

import com.controller.DevicelDashboard.entity.PcEntity;
import com.controller.DevicelDashboard.entity.PcLogEntity;
import com.controller.DevicelDashboard.repository.PcLogRepository;
import com.controller.DevicelDashboard.repository.PcRepository;
import lombok.RequiredArgsConstructor;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class PcService {

    private final PcRepository pcRepository;
    private final PcLogRepository pcLogRepository;
    private final MqttClient mqttClient;

    // @RequiredArgsConstructor 대신 직접 생성자를 만들고 @Lazy를 여기에 붙입니다.
    public PcService(PcRepository pcRepository,
                     PcLogRepository pcLogRepository,
                     @Lazy MqttClient mqttClient) {
        this.pcRepository = pcRepository;
        this.pcLogRepository = pcLogRepository;
        this.mqttClient = mqttClient;
    }

    public List<PcEntity> getAllPcs() {
        return pcRepository.findAll();
    }

    @Transactional
    public void updateStatusFromEsp32(int groupNo, int pcNo, String status) {
        pcRepository.findByGroupNoAndPcNo(groupNo, pcNo).ifPresent(pc -> {
            pc.setStatus(status);
            pc.setUpdatedAt(LocalDateTime.now());
            pcRepository.save(pc);

            pcLogRepository.save(PcLogEntity.builder()
                    .pcId(pc.getId())
                    .eventType("STATUS")
                    .value(status)
                    .createdAt(LocalDateTime.now())
                    .build());
        });
    }

    @Transactional
    public void sendCommand(int groupNo, int pcNo, String cmd) throws Exception {
        PcEntity pc = pcRepository.findByGroupNoAndPcNo(groupNo, pcNo)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 PC입니다."));

        // 1. DB에 제어 명령 이력 저장
        pcLogRepository.save(PcLogEntity.builder()
                .pcId(pc.getId())
                .eventType("CMD")
                .value(cmd)
                .createdAt(LocalDateTime.now())
                .build());

        // 2. Mosquitto로 명령 발행 -> ESP32가 수신
        String topic = String.format("pc/group%d/pc%d/cmd", groupNo, pcNo);
        MqttMessage message = new MqttMessage(cmd.getBytes());
        message.setQos(1);
        mqttClient.publish(topic, message);
        System.out.println("[MQTT 발행] " + topic + " -> " + cmd);
    }
}
