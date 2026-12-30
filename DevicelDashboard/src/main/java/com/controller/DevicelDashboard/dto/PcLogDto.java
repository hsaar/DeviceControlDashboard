package com.controller.DevicelDashboard.dto;

import java.time.LocalDateTime;

// 기록 한 줄. 삭제된 PC의 기록이면 groupNo, pcNo, name이 null이다. username은 명령한 사람
public record PcLogDto(Long id, Integer groupNo, Integer pcNo, String name,
                       String eventType, String value, LocalDateTime createdAt, String username) {
}
