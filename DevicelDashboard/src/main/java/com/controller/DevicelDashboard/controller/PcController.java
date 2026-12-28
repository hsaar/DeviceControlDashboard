package com.controller.DevicelDashboard.controller;

import com.controller.DevicelDashboard.dto.PcCmdRequestDto;
import com.controller.DevicelDashboard.entity.PcEntity;
import com.controller.DevicelDashboard.service.PcService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/pcs")
@RequiredArgsConstructor
public class PcController {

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
        pcService.sendCommand(groupNo, pcNo, request.getCmd());
        return ResponseEntity.ok("명령 전송 완료: " + request.getCmd());
    }
}
