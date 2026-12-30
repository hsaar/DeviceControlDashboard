package com.controller.DevicelDashboard.dto;

import java.util.List;

// sent: 명령을 보낸 PC의 id, skipped: 보내지 않은 PC와 이유
public record BulkCmdResultDto(List<Long> sent, List<Skipped> skipped) {

    public record Skipped(Long id, String name, String reason) {
    }
}
