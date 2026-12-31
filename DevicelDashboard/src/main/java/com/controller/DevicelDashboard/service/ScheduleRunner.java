package com.controller.DevicelDashboard.service;

import com.controller.DevicelDashboard.dto.BulkCmdResultDto;
import com.controller.DevicelDashboard.dto.BulkCmdResultDto.Skipped;
import com.controller.DevicelDashboard.entity.PcEntity;
import com.controller.DevicelDashboard.entity.ScheduleEntity;
import com.controller.DevicelDashboard.repository.PcRepository;
import com.controller.DevicelDashboard.repository.ScheduleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.TreeMap;
import java.util.stream.Collectors;

// 예약 시각이 되면 AUTO MODE를 켠 PC에 명령을 보낸다. 시각은 서버 PC의 시계를 따른다.
// 서버가 꺼져 있던 동안의 예약은 나중에 실행하지 않는다. PC가 엉뚱한 시각에 켜지거나 꺼지지 않게 한다.
@Component
@RequiredArgsConstructor
public class ScheduleRunner {

    static final String USERNAME = "자동 예약"; // 기록에 명령한 사람으로 남는다.

    private final ScheduleRepository schedules;
    private final PcRepository pcs;
    private final PcService pcService;

    // 마지막으로 처리한 분. 서버를 켠 분은 처리한 것으로 보아, 다시 시작해도 같은 예약을 두 번 실행하지 않는다.
    private LocalDateTime handled = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES);

    @Scheduled(fixedDelay = 1000)
    public void run() {
        try {
            run(LocalDateTime.now());
        } catch (Exception e) {
            System.out.println("[예약] 조회 실패: " + e.getMessage()); // 같은 분 안에서 다시 시도한다.
        }
    }

    void run(LocalDateTime now) {
        LocalDateTime minute = now.truncatedTo(ChronoUnit.MINUTES);
        if (minute.equals(handled)) {
            return;
        }
        String today = String.valueOf(minute.getDayOfWeek().getValue());
        List<ScheduleEntity> due = schedules.findByTime(LocalTime.from(minute).toString()).stream()
                .filter(s -> s.isEnabled() && s.getDays().contains(today))
                .toList();
        List<PcEntity> targets = due.isEmpty() ? List.of() : pcs.findAll().stream()
                .filter(pc -> pc.isEnabled() && pc.isAutoMode())
                .toList();
        handled = minute;

        for (ScheduleEntity schedule : due) {
            try {
                List<Long> ids = targets.stream()
                        .filter(pc -> schedule.getGroupNo() == null || schedule.getGroupNo().equals(pc.getGroupNo()))
                        .map(PcEntity::getId).toList();
                String result = ids.isEmpty() ? "AUTO MODE를 켠 PC 없음"
                        : describe(pcService.sendBulkCommand(ids, schedule.getCmd(), USERNAME));
                System.out.println("[예약] " + schedule.getTime() + " " + schedule.getCmd() + ": " + result);
                schedules.saveResult(schedule.getId(), now, result);
            } catch (Exception e) {
                System.out.println("[예약] " + schedule.getId() + "번 실행 실패: " + e);
            }
        }
    }

    // 예: 명령 2대, 이미 켜져 있습니다 1대
    private static String describe(BulkCmdResultDto result) {
        String skipped = result.skipped().stream()
                .collect(Collectors.groupingBy(Skipped::reason, TreeMap::new, Collectors.counting()))
                .entrySet().stream()
                .map(e -> ", " + e.getKey().replaceAll("\\.$", "") + " " + e.getValue() + "대")
                .collect(Collectors.joining());
        String text = "명령 " + result.sent().size() + "대" + skipped;
        return text.substring(0, Math.min(text.length(), 255));
    }
}
