package com.controller.DevicelDashboard.service;

import com.controller.DevicelDashboard.dto.BulkCmdResultDto;
import com.controller.DevicelDashboard.dto.BulkCmdResultDto.Skipped;
import com.controller.DevicelDashboard.dto.ScheduleDto;
import com.controller.DevicelDashboard.entity.PcEntity;
import com.controller.DevicelDashboard.entity.ScheduleEntity;
import com.controller.DevicelDashboard.repository.PcRepository;
import com.controller.DevicelDashboard.repository.ScheduleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:schedules;MODE=MySQL;NON_KEYWORDS=VALUE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "mqtt.broker-url=tcp://127.0.0.1:1",
        "mqtt.client-id=test_schedules"
})
class ScheduleTest {

    private static final LocalDateTime MONDAY_9 = LocalDateTime.of(2030, 1, 7, 9, 0, 3);

    @Autowired
    private ScheduleService service;
    @Autowired
    private ScheduleRepository schedules;
    @Autowired
    private SettingsService settings;
    @Autowired
    private PcRepository pcs;

    private final PcService sender = mock(PcService.class);
    private ScheduleRunner runner;

    @BeforeEach
    void setUp() {
        schedules.deleteAll();
        for (PcEntity pc : pcs.findAll()) {
            settings.updatePc(pc.getId(), null, true, null, false);
        }
        runner = new ScheduleRunner(schedules, pcs, sender);
        when(sender.sendBulkCommand(any(), any(), any())).thenAnswer(call -> new BulkCmdResultDto(
                call.getArgument(0), List.of(new Skipped(1L, "PC", "이미 켜져 있습니다."))));
    }

    private long auto(int groupNo, int pcNo) {
        long id = pcs.findByGroupNoAndPcNo(groupNo, pcNo).orElseThrow().getId();
        settings.updatePc(id, null, null, null, true);
        return id;
    }

    private static ScheduleDto dto(Integer groupNo, String days, String time, String cmd, boolean enabled) {
        return new ScheduleDto(groupNo, days, time, cmd, enabled);
    }

    @Test
    void sendsOnceToAutoPcsOfTheChannel() {
        long first = auto(1, 1);
        long hidden = auto(1, 2);
        settings.updatePc(hidden, null, false, null, null);
        long other = auto(2, 1);
        service.create(dto(1, "51", "09:00", "ON", true));
        service.create(dto(null, "1", "18:30", "OFF", true));

        runner.run(MONDAY_9);
        runner.run(MONDAY_9.plusSeconds(30));
        verify(sender, times(1)).sendBulkCommand(List.of(first), "ON", "자동 예약");
        ScheduleEntity done = service.getAll().get(0);
        assertEquals("15", done.getDays());
        assertEquals("명령 1대, 이미 켜져 있습니다 1대", done.getLastResult());
        assertEquals(MONDAY_9, done.getLastRunAt());

        runner.run(MONDAY_9.withHour(18).withMinute(30));
        verify(sender).sendBulkCommand(List.of(first, other), "OFF", "자동 예약");
        verifyNoMoreInteractions(sender);
    }

    @Test
    void skipsOtherDaysDisabledAndMissedSchedules() {
        auto(1, 1);
        service.create(dto(1, "2", "09:00", "ON", true));
        service.create(dto(1, "1", "09:00", "OFF", false));
        service.create(dto(1, "1", "08:59", "OFF", true));
        runner.run(MONDAY_9.minusMinutes(5));
        runner.run(MONDAY_9); // 8시 59분을 건너뛰었다.
        verifyNoInteractions(sender);
    }

    @Test
    void recordsWhenNoPcUsesAutoMode() {
        service.create(dto(null, "1", "09:00", "OFF", true));
        runner.run(MONDAY_9);
        verifyNoInteractions(sender);
        assertEquals("AUTO MODE를 켠 PC 없음", service.getAll().get(0).getLastResult());
    }

    @Test
    void retriesWithinTheMinuteAfterDatabaseError() {
        ScheduleRepository broken = mock(ScheduleRepository.class);
        when(broken.findByTime("09:00")).thenThrow(new IllegalStateException("DB down")).thenReturn(List.of());
        ScheduleRunner retry = new ScheduleRunner(broken, pcs, sender);
        assertThrows(IllegalStateException.class, () -> retry.run(MONDAY_9));
        retry.run(MONDAY_9.plusSeconds(1));
        retry.run(MONDAY_9.plusSeconds(2));
        verify(broken, times(2)).findByTime("09:00");
    }

    @Test
    void refusesOverlapAndUnknownTargets() {
        service.create(dto(1, "12345", "09:00", "ON", true));
        assertStatus(409, () -> service.create(dto(null, "5", "09:00", "OFF", true)));
        assertStatus(409, () -> service.create(dto(1, "1", "09:00", "OFF", false)));
        assertStatus(404, () -> service.create(dto(99, "1", "10:00", "ON", true)));
        service.create(dto(2, "1", "09:00", "OFF", true));
        service.create(dto(1, "67", "09:00", "OFF", true));

        ScheduleEntity first = service.getAll().get(0);
        service.update(first.getId(), dto(1, "12345", "09:00", "ON", false));
        assertFalse(service.getAll().get(0).isEnabled());
        service.delete(first.getId());
        assertEquals(2, service.getAll().size());
        assertStatus(404, () -> service.update(first.getId(), dto(1, "1", "11:00", "ON", true)));
    }

    private static void assertStatus(int status, Runnable action) {
        assertEquals(status, assertThrows(ResponseStatusException.class, action::run).getStatusCode().value());
    }
}
