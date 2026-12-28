package com.controller.DevicelDashboard.dto;

import lombok.Getter;
import lombok.Setter;

@Getter @Setter
public class PcCmdRequestDto {
    private String cmd; // "ON", "OFF", "FORCE_OFF"
}
