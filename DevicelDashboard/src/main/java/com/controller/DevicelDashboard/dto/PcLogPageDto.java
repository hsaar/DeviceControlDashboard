package com.controller.DevicelDashboard.dto;

import java.util.List;

// page는 0부터 시작한다.
public record PcLogPageDto(List<PcLogDto> items, int page, int totalPages, long totalCount) {
}
