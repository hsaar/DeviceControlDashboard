package com.controller.DevicelDashboard.controller;

import com.controller.DevicelDashboard.dto.PcCmdRequestDto;
import com.controller.DevicelDashboard.entity.PcEntity;
import com.controller.DevicelDashboard.service.PcService;
import lombok.RequiredArgsConstructor;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/pcs")
@RequiredArgsConstructor
public class PcController {

    // ESP32 펌웨어가 받는 명령
    private static final Set<String> COMMANDS = Set.of("ON", "OFF", "FORCE_OFF");

    private final PcService pcService;

    // 전체 20대 상태 조회: GET http://localhost:8080/api/pcs
    @GetMapping
    public List<PcEntity> getAllPcs() {
        return pcService.getAllPcs();
    }

    // 전원 제어 명령 전송: POST http://localhost:8080/api/pcs/1/1/cmd
    @PostMapping("/{groupNo}/{pcNo}/cmd")
    public ResponseEntity<String> sendCommand(
            @PathVariable int groupNo,
            @PathVariable int pcNo,
            @RequestBody PcCmdRequestDto request
    ) throws Exception {
        if (request.getCmd() == null || !COMMANDS.contains(request.getCmd())) {
            return ResponseEntity.badRequest().body("지원하지 않는 명령입니다.");
        }
        pcService.sendCommand(groupNo, pcNo, request.getCmd());
        return ResponseEntity.ok("명령 전송 완료: " + request.getCmd());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<String> handleNotFound(IllegalArgumentException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
    }

    @ExceptionHandler(MqttException.class)
    public ResponseEntity<String> handleMqttError(MqttException e) {
        System.out.println("[MQTT] 발행 실패: " + e);
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body("MQTT 브로커에 연결되어 있지 않습니다.");
    }
}
