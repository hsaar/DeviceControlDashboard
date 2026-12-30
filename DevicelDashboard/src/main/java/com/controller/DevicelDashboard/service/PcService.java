package com.controller.DevicelDashboard.service;

import com.controller.DevicelDashboard.dto.BulkCmdResultDto;
import com.controller.DevicelDashboard.dto.BulkCmdResultDto.Skipped;
import com.controller.DevicelDashboard.dto.PcStatusDto;
import com.controller.DevicelDashboard.entity.ChannelEntity;
import com.controller.DevicelDashboard.entity.PcEntity;
import com.controller.DevicelDashboard.entity.PcLogEntity;
import com.controller.DevicelDashboard.mqtt.BoardRegistry;
import com.controller.DevicelDashboard.repository.ChannelRepository;
import com.controller.DevicelDashboard.repository.PcLogRepository;
import com.controller.DevicelDashboard.repository.PcRepository;
import lombok.RequiredArgsConstructor;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PcService {

    private static final String SEND_FAILED = "MQTT 브로커로 명령을 보내지 못했습니다.";

    private final PcRepository pcRepository;
    private final PcLogRepository pcLogRepository;
    private final ChannelRepository channelRepository;
    private final MqttClient mqttClient;
    private final BoardRegistry boards;
    private final PowerOnQueue powerOnQueue;

    public List<PcStatusDto> getAllPcs() {
        Map<Integer, String> channelNames = channelRepository.findAll().stream()
                .collect(Collectors.toMap(ChannelEntity::getGroupNo, ChannelEntity::getName));
        Set<Long> queued = powerOnQueue.ids();
        return pcRepository.findAll().stream()
                .map(pc -> PcStatusDto.of(pc, visibleStatus(pc),
                        channelNames.getOrDefault(pc.getGroupNo(), "채널 " + pc.getGroupNo()),
                        queued.contains(pc.getId())))
                .toList();
    }

    // DB의 ON/OFF는 마지막으로 받은 값이다. 보드가 연결되어 있을 때만 현재 상태로 보여 준다.
    private String visibleStatus(PcEntity pc) {
        return switch (boards.get(pc.getGroupNo())) {
            case ONLINE -> pc.getStatus();
            case OFFLINE -> "OFFLINE";
            case UNKNOWN -> "UNKNOWN";
        };
    }

    @Transactional
    public void updateStatusFromEsp32(int groupNo, int pcNo, String status) {
        pcRepository.findByGroupNoAndPcNo(groupNo, pcNo).ifPresent(pc -> {
            boolean changed = !status.equals(pc.getStatus());
            pc.setStatus(status);
            pc.setUpdatedAt(LocalDateTime.now());
            pcRepository.save(pc);

            // 다시 연결될 때마다 같은 상태가 또 오므로 실제로 바뀐 경우만 기록한다.
            if (changed) {
                saveLog(pc, "STATUS", status, null);
            }
        });
    }

    public void sendCommand(int groupNo, int pcNo, String cmd, String username) throws MqttException {
        PcEntity pc = pcRepository.findByGroupNoAndPcNo(groupNo, pcNo)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "존재하지 않는 PC입니다."));
        powerOnQueue.remove(pc.getId()); // 직접 보낸 명령이 우선한다.
        checkSendable(pc);
        publish(pc, cmd, username);
    }

    // 화면이 고른 PC라도 상태와 보호 여부를 다시 확인하고, 보낼 수 있는 PC에만 보낸다.
    // ON은 바로 보내지 않고 순서를 기다리게 한다. 끄는 명령은 기다리던 켜기를 취소한다.
    public BulkCmdResultDto sendBulkCommand(List<Long> ids, String cmd, String username) {
        List<Long> sent = new ArrayList<>();
        List<Skipped> skipped = new ArrayList<>();
        boolean sendFailed = false;
        for (PcEntity pc : pcRepository.findAllById(ids)) {
            if (!cmd.equals("ON") && !pc.isProtectedPc() && powerOnQueue.remove(pc.getId())
                    && !visibleStatus(pc).equals("ON")) {
                sent.add(pc.getId());
                continue;
            }
            String reason = sendFailed ? SEND_FAILED : bulkSkipReason(pc, cmd);
            if (reason == null) {
                try {
                    checkSendable(pc);
                    if (cmd.equals("ON")) {
                        powerOnQueue.add(pc.getId(), username);
                    } else {
                        publish(pc, cmd, username);
                    }
                    sent.add(pc.getId());
                    continue;
                } catch (ResponseStatusException e) {
                    reason = e.getReason();
                } catch (MqttException e) {
                    System.out.println("[MQTT] 발행 실패: " + e);
                    sendFailed = true; // 나머지도 실패할 것이므로 PC마다 기다리지 않는다.
                    reason = SEND_FAILED;
                }
            }
            skipped.add(new Skipped(pc.getId(), pc.getName(), reason));
        }
        return new BulkCmdResultDto(sent, skipped);
    }

    public List<Long> cancelPowerOn() {
        return powerOnQueue.clear();
    }

    // 순차 부팅: 간격이 지났으면 다음 PC 한 대를 켠다. 기다리는 동안 바뀐 상태를 다시 확인한다.
    @Scheduled(fixedDelay = 200)
    public void sendNextPowerOn() {
        PowerOnQueue.Item item = powerOnQueue.next();
        if (item == null) {
            return;
        }
        try {
            PcEntity pc = pcRepository.findById(item.pcId()).orElse(null);
            if (pc == null || bulkSkipReason(pc, "ON") != null) {
                return;
            }
            checkSendable(pc);
            publish(pc, "ON", item.username());
            powerOnQueue.sent();
        } catch (ResponseStatusException e) {
            System.out.println("[순차 부팅] PC " + item.pcId() + " 건너뜀: " + e.getReason());
        } catch (Exception e) {
            System.out.println("[순차 부팅] PC " + item.pcId() + " 전송 실패: " + e);
        }
    }

    private String bulkSkipReason(PcEntity pc, String cmd) {
        boolean turnOn = cmd.equals("ON");
        if (!turnOn && pc.isProtectedPc()) {
            return "보호 PC입니다.";
        }
        String status = visibleStatus(pc);
        if (status.equals(turnOn ? "ON" : "OFF")) {
            return turnOn ? "이미 켜져 있습니다." : "이미 꺼져 있습니다.";
        }
        return status.equals("UNKNOWN") && boards.get(pc.getGroupNo()) == BoardRegistry.State.ONLINE
                ? "전원 상태를 알 수 없습니다." : null;
    }

    private void checkSendable(PcEntity pc) {
        if (!pc.isEnabled()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "설정에서 숨긴 PC입니다.");
        }
        if (!boards.isBrokerConnected()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "MQTT 브로커에 연결되어 있지 않습니다.");
        }
        if (boards.get(pc.getGroupNo()) != BoardRegistry.State.ONLINE) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "ESP32 보드가 연결되어 있지 않습니다.");
        }
    }

    private void publish(PcEntity pc, String cmd, String username) throws MqttException {
        // Mosquitto로 명령 발행 -> ESP32가 수신
        String topic = String.format("pc/group%d/pc%d/cmd", pc.getGroupNo(), pc.getPcNo());
        mqttClient.publish(topic, cmd.getBytes(StandardCharsets.UTF_8), 1, false);
        System.out.println("[MQTT 발행] " + topic + " -> " + cmd);

        saveLog(pc, "CMD", cmd, username); // 전송에 성공한 명령만 기록
    }

    private void saveLog(PcEntity pc, String eventType, String value, String username) {
        pcLogRepository.save(PcLogEntity.builder()
                .pcId(pc.getId())
                .eventType(eventType)
                .value(value)
                .username(username)
                .createdAt(LocalDateTime.now())
                .build());
    }
}
