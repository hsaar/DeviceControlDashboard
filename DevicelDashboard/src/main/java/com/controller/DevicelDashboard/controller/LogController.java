package com.controller.DevicelDashboard.controller;

import com.controller.DevicelDashboard.dto.PcLogDto;
import com.controller.DevicelDashboard.dto.PcLogPageDto;
import com.controller.DevicelDashboard.repository.PcLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;

@RestController
@RequiredArgsConstructor
public class LogController {

    public enum LogType { STATUS, CMD }

    private static final int PAGE_SIZE = 50;
    private static final int MAX_PAGE = 1_000_000;

    private final PcLogRepository logs;

    // 기록 조회(최신순): GET http://localhost:8080/api/logs?groupNo=1&type=CMD&from=2026-12-01&to=2026-12-31
    // 모든 조건은 생략할 수 있고, to 날짜의 기록도 포함한다.
    @GetMapping("/api/logs")
    public PcLogPageDto search(
            @RequestParam(required = false) Integer groupNo,
            @RequestParam(required = false) Integer pcNo,
            @RequestParam(required = false) LogType type,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page
    ) {
        if (page < 0 || page > MAX_PAGE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "페이지 번호가 올바르지 않습니다.");
        }
        if (from != null && to != null && from.isAfter(to)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "시작일이 종료일보다 늦습니다.");
        }
        Page<PcLogDto> result = logs.search(groupNo, pcNo,
                type == null ? null : type.name(),
                from == null ? null : from.atStartOfDay(),
                to == null ? null : to.plusDays(1).atStartOfDay(),
                PageRequest.of(page, PAGE_SIZE));
        return new PcLogPageDto(result.getContent(), page, result.getTotalPages(), result.getTotalElements());
    }
}
