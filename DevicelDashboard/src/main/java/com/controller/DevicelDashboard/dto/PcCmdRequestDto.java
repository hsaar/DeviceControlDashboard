package com.controller.DevicelDashboard.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter
public class PcCmdRequestDto {

    // ESP32 펌웨어가 받는 명령
    @NotNull(message = "cmd 값이 필요합니다.")
    @Pattern(regexp = "ON|OFF|FORCE_OFF", message = "지원하지 않는 명령입니다.")
    private String cmd;
}
