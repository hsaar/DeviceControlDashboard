package com.controller.DevicelDashboard.service;

import com.controller.DevicelDashboard.dto.ScheduleDto;
import com.controller.DevicelDashboard.entity.ScheduleEntity;
import com.controller.DevicelDashboard.repository.PcRepository;
import com.controller.DevicelDashboard.repository.ScheduleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ScheduleService {

    private final ScheduleRepository schedules;
    private final PcRepository pcs;

    public List<ScheduleEntity> getAll() {
        return schedules.findAllByOrderByTimeAscIdAsc();
    }

    @Transactional
    public void create(ScheduleDto request) {
        apply(new ScheduleEntity(), request);
    }

    @Transactional
    public void update(long id, ScheduleDto request) {
        apply(schedules.findById(id).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "이미 삭제된 예약입니다.")), request);
    }

    @Transactional
    public void delete(long id) {
        schedules.deleteById(id);
    }

    private void apply(ScheduleEntity schedule, ScheduleDto request) {
        if (request.groupNo() != null && pcs.findByGroupNo(request.groupNo()).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "존재하지 않는 채널입니다.");
        }
        String days = request.days().chars().distinct().sorted()
                .mapToObj(Character::toString).collect(Collectors.joining());
        for (ScheduleEntity other : schedules.findByTime(request.time())) {
            if (!other.getId().equals(schedule.getId())
                    && days.chars().anyMatch(day -> other.getDays().indexOf(day) >= 0)
                    && (request.groupNo() == null || other.getGroupNo() == null
                        || request.groupNo().equals(other.getGroupNo()))) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "같은 요일과 시각에 겹치는 예약이 있습니다.");
            }
        }
        schedule.setGroupNo(request.groupNo());
        schedule.setDays(days);
        schedule.setTime(request.time());
        schedule.setCmd(request.cmd());
        schedule.setEnabled(request.enabled());
        schedules.save(schedule);
    }
}
