package com.controller.DevicelDashboard.controller;

import com.controller.DevicelDashboard.dto.ChannelSettingsDto;
import com.controller.DevicelDashboard.dto.PcSettingsDto;
import com.controller.DevicelDashboard.service.SettingsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class SettingsController {

    private final SettingsService settings;

    // PC 이름, 사용 여부, 보호 여부, 자동 예약: PATCH http://localhost:8080/api/pcs/1  {"name": "회의실 PC", "enabled": true}
    @PatchMapping("/pcs/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updatePc(@PathVariable long id, @Valid @RequestBody PcSettingsDto request) {
        settings.updatePc(id, request.name(), request.enabled(), request.protectedPc(), request.autoMode());
    }

    // 채널 이름, 모든 PC의 사용 여부: PATCH http://localhost:8080/api/channels/1  {"name": "2층 사무실"}
    @PatchMapping("/channels/{groupNo}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateChannel(@PathVariable int groupNo, @Valid @RequestBody ChannelSettingsDto request) {
        settings.updateChannel(groupNo, request.name(), request.enabled());
    }
}
