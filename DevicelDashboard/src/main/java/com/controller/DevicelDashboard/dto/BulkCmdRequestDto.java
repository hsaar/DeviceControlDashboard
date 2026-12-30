package com.controller.DevicelDashboard.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record BulkCmdRequestDto(
        @NotEmpty(message = "PC를 선택하세요.")
        @Size(max = 200, message = "한 번에 200대까지 보낼 수 있습니다.") List<@NotNull(message = "PC 번호가 올바르지 않습니다.") Long> ids,
        @NotNull(message = "cmd 값이 필요합니다.")
        @Pattern(regexp = "ON|OFF|FORCE_OFF", message = "지원하지 않는 명령입니다.") String cmd) {
}
