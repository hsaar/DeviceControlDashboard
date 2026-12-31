package com.controller.DevicelDashboard.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

// groupNo: null이면 모든 채널. days: 1(월)~7(일)을 이어 쓴 값, 평일이면 "12345"
public record ScheduleDto(
        Integer groupNo,
        @NotNull(message = "요일을 선택하세요.")
        @Pattern(regexp = "[1-7]{1,7}", message = "요일을 선택하세요.") String days,
        @NotNull(message = "시각을 입력하세요.")
        @Pattern(regexp = "([01][0-9]|2[0-3]):[0-5][0-9]", message = "시각은 09:00처럼 입력하세요.") String time,
        @NotNull(message = "cmd 값이 필요합니다.")
        @Pattern(regexp = "ON|OFF", message = "예약은 켜기와 끄기만 할 수 있습니다.") String cmd,
        boolean enabled) {
}
