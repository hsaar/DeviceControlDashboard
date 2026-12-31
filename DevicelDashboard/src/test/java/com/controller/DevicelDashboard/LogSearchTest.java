package com.controller.DevicelDashboard;

import com.controller.DevicelDashboard.controller.LogController;
import com.controller.DevicelDashboard.controller.LogController.LogType;
import com.controller.DevicelDashboard.dto.PcLogDto;
import com.controller.DevicelDashboard.dto.PcLogPageDto;
import com.controller.DevicelDashboard.entity.PcLogEntity;
import com.controller.DevicelDashboard.repository.PcLogRepository;
import com.controller.DevicelDashboard.repository.PcRepository;
import com.controller.DevicelDashboard.service.LogCleaner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
		"spring.datasource.url=jdbc:h2:mem:logs;MODE=MySQL;NON_KEYWORDS=VALUE",
		"spring.datasource.driver-class-name=org.h2.Driver",
		"mqtt.broker-url=tcp://127.0.0.1:1",
		"mqtt.client-id=test_logs"
})
class LogSearchTest {

	private static final LocalDate DAY = LocalDate.of(2026, 12, 10);

	@Autowired
	private LogController controller;
	@Autowired
	private PcLogRepository logs;
	@Autowired
	private PcRepository pcs;
	@Autowired
	private LogCleaner cleaner;

	private void save(Long pcId, String type, String value, LocalDateTime at) {
		logs.save(new PcLogEntity(null, pcId, type, value, at, null));
	}

	private static List<String> values(PcLogPageDto page) {
		return page.items().stream().map(PcLogDto::value).toList();
	}

	@BeforeEach
	void setUp() {
		logs.deleteAll();
		Long pc11 = pcs.findByGroupNoAndPcNo(1, 1).orElseThrow().getId();
		Long pc22 = pcs.findByGroupNoAndPcNo(2, 2).orElseThrow().getId();
		save(pc11, "CMD", "ON", DAY.atStartOfDay());
		save(pc11, "STATUS", "ON", DAY.atTime(23, 59, 59));
		save(pc22, "CMD", "FORCE_OFF", DAY.plusDays(1).atStartOfDay());
		save(9999L, "STATUS", "OFF", DAY.plusDays(2).atStartOfDay()); // 삭제된 PC
	}

	@Test
	void returnsNewestFirstIncludingDeletedPcs() {
		PcLogPageDto all = controller.search(null, null, null, null, null, 0);
		assertEquals(List.of("OFF", "FORCE_OFF", "ON", "ON"), values(all));
		assertNull(all.items().get(0).name());
		assertEquals(2, all.items().get(1).groupNo());
	}

	@Test
	void filtersByPcTypeAndWholeDays() {
		assertEquals(2, controller.search(1, null, null, null, null, 0).totalCount());
		assertEquals(List.of("FORCE_OFF"), values(controller.search(2, 2, null, null, null, 0)));
		assertEquals(List.of("FORCE_OFF", "ON"), values(controller.search(null, null, LogType.CMD, null, null, 0)));
		assertEquals(2, controller.search(null, null, null, DAY, DAY, 0).totalCount());
		assertEquals(2, controller.search(null, null, null, DAY.plusDays(1), null, 0).totalCount());
	}

	@Test
	void deletesOnlyLogsOlderThanAYear() {
		logs.deleteAll();
		LocalDateTime now = LocalDateTime.now();
		save(1L, "STATUS", "ON", now.minusDays(366));
		save(1L, "STATUS", "OFF", now.minusDays(364));
		save(1L, "CMD", "ON", now);
		cleaner.deleteOldLogs();
		assertEquals(List.of("ON", "OFF"), logs.findAll().stream()
				.sorted((a, b) -> b.getId().compareTo(a.getId())).map(PcLogEntity::getValue).toList());
		assertThrows(IllegalArgumentException.class, () -> new LogCleaner(logs, null, 0));
	}

	@Test
	void splitsPagesAndRejectsBadRequests() {
		for (int i = 0; i < 50; i++) {
			save(1L, "STATUS", "ON", DAY.atStartOfDay());
		}
		PcLogPageDto second = controller.search(null, null, null, null, null, 1);
		assertEquals(4, second.items().size());
		assertEquals(2, second.totalPages());
		assertThrows(ResponseStatusException.class, () -> controller.search(null, null, null, null, null, -1));
		assertThrows(ResponseStatusException.class, () -> controller.search(null, null, null, DAY, DAY.minusDays(1), 0));
	}
}
