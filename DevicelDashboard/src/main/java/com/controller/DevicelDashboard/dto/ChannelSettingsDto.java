package com.controller.DevicelDashboard.dto;

import jakarta.validation.constraints.Size;

// 보낸 값만 바꾼다. 빈 이름을 보내면 기본 이름(채널 1)으로 돌아간다. enabled는 채널의 모든 PC에 적용한다.
public record ChannelSettingsDto(
        @Size(max = 30, message = "이름은 30자까지 쓸 수 있습니다.") String name, Boolean enabled) {
}
