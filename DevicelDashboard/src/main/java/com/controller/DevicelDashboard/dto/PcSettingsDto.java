package com.controller.DevicelDashboard.dto;

import jakarta.validation.constraints.Size;

// 보낸 값만 바꾼다. null이면 그대로 둔다.
public record PcSettingsDto(@Size(max = 30, message = "이름은 30자까지 쓸 수 있습니다.") String name,
                            Boolean enabled, Boolean protectedPc, Boolean autoMode) {
}
