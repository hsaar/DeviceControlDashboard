package com.controller.DevicelDashboard.controller;

import com.controller.DevicelDashboard.dto.ScheduleDto;
import com.controller.DevicelDashboard.entity.ScheduleEntity;
import com.controller.DevicelDashboard.service.ScheduleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// 자동 예약: http://localhost:8080/api/schedules
@RestController
@RequestMapping("/api/schedules")
@RequiredArgsConstructor
public class ScheduleController {

    private final ScheduleService schedules;

    @GetMapping
    public List<ScheduleEntity> getAll() {
        return schedules.getAll();
    }

    // {"groupNo": 1, "days": "12345", "time": "09:00", "cmd": "ON", "enabled": true}
    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void create(@Valid @RequestBody ScheduleDto request) {
        schedules.create(request);
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(@PathVariable long id, @Valid @RequestBody ScheduleDto request) {
        schedules.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        schedules.delete(id);
    }
}
