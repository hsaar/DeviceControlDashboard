package com.controller.DevicelDashboard.controller;

import com.controller.DevicelDashboard.dto.BulkCmdRequestDto;
import com.controller.DevicelDashboard.dto.BulkCmdResultDto;
import com.controller.DevicelDashboard.dto.PcCmdRequestDto;
import com.controller.DevicelDashboard.dto.PcStatusDto;
import com.controller.DevicelDashboard.service.PcService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/pcs")
@RequiredArgsConstructor
public class PcController {

    private final PcService pcService;

    // 전체 PC 상태 조회: GET http://localhost:8080/api/pcs
    @GetMapping
    public List<PcStatusDto> getAllPcs() {
        return pcService.getAllPcs();
    }

    // 여러 PC에 한 번에 전송: POST http://localhost:8080/api/pcs/cmd  {"ids": [1, 2], "cmd": "OFF"}
    @PostMapping("/cmd")
    public BulkCmdResultDto sendBulkCommand(@Valid @RequestBody BulkCmdRequestDto request, Principal user) {
        return pcService.sendBulkCommand(request.ids(), request.cmd(), user.getName());
    }

    // 순서를 기다리는 PC의 켜기를 취소하고 그 id를 돌려준다: DELETE http://localhost:8080/api/pcs/power-on-queue
    @DeleteMapping("/power-on-queue")
    public List<Long> cancelPowerOn() {
        return pcService.cancelPowerOn();
    }

    // 전원 제어 명령 전송: POST http://localhost:8080/api/pcs/1/1/cmd
    @PostMapping("/{groupNo}/{pcNo}/cmd")
    public ResponseEntity<String> sendCommand(
            @PathVariable int groupNo,
            @PathVariable int pcNo,
            @Valid @RequestBody PcCmdRequestDto request,
            Principal user
    ) throws MqttException {
        pcService.sendCommand(groupNo, pcNo, request.getCmd(), user.getName());
        return ResponseEntity.ok("명령 전송 완료: " + request.getCmd());
    }
}
