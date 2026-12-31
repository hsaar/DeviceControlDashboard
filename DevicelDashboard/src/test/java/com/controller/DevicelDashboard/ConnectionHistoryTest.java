package com.controller.DevicelDashboard;

import com.controller.DevicelDashboard.controller.StatusController;
import com.controller.DevicelDashboard.dto.SystemStatusDto;
import com.controller.DevicelDashboard.entity.ConnectionLogEntity;
import com.controller.DevicelDashboard.repository.ConnectionLogRepository;
import com.controller.DevicelDashboard.service.ConnectionHistory;
import com.controller.DevicelDashboard.service.LogCleaner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
		"spring.datasource.url=jdbc:h2:mem:connections;MODE=MySQL;NON_KEYWORDS=VALUE",
		"spring.datasource.driver-class-name=org.h2.Driver",
		"mqtt.broker-url=tcp://127.0.0.1:1",
		"mqtt.client-id=test_connections"
})
class ConnectionHistoryTest {

	@Autowired
	private ConnectionLogRepository logs;
	@Autowired
	private StatusController controller;
	@Autowired
	private LogCleaner cleaner;

	// 5초마다 도는 Mosquitto 연결 시도가 0번 이력을 남기므로 보드 번호로만 확인한다.
	@BeforeEach
	void setUp() {
		logs.deleteAll();
	}

	private List<Boolean> states(int groupNo) {
		return controller.connectionLogs(groupNo, null).stream().map(ConnectionLogEntity::isOnline).toList();
	}

	@Test
	void savesOnlyChangesEvenAfterRestart() {
		ConnectionHistory history = new ConnectionHistory(logs);
		history.recordBoard(7, true, true);
		history.recordBoard(7, true, false);
		history.recordBoard(7, false, false);
		new ConnectionHistory(logs).recordBoard(7, false, true); // 서버를 다시 켠 경우
		assertEquals(List.of(false, true), states(7));

		new ConnectionHistory(logs).recordBoard(7, true, true);
		assertEquals(List.of(true, false, true), states(7));
		assertEquals(1, drops(7));

		history.recordBoard(8, false, true); // 처음부터 끊겨 있던 보드
		assertEquals(0, drops(8));
	}

	private long drops(int groupNo) {
		return controller.status().targets().stream().filter(t -> t.groupNo() == groupNo)
				.map(SystemStatusDto.Target::recentDrops).findFirst().orElseThrow();
	}

	@Test
	void olderLogsAreReadByLastId() {
		LocalDateTime now = LocalDateTime.now();
		for (int i = 0; i < 40; i++) {
			logs.save(new ConnectionLogEntity(null, 7, i % 2 == 0, false, now));
		}
		List<ConnectionLogEntity> first = controller.connectionLogs(7, null);
		assertEquals(30, first.size());
		assertEquals(10, controller.connectionLogs(7, first.get(29).getId()).size());
	}

	@Test
	void cleanerKeepsLatestLogOfEachBoard() {
		LocalDateTime old = LocalDateTime.now().minusDays(400);
		logs.save(new ConnectionLogEntity(null, 7, false, false, old));
		logs.save(new ConnectionLogEntity(null, 7, true, false, old));
		cleaner.deleteOldLogs();
		assertEquals(List.of(true), states(7));
	}

	@Test
	void sinceIsUnknownWhenBrokerIsDown() {
		new ConnectionHistory(logs).recordBoard(7, true, false);
		SystemStatusDto.Target board = controller.status().targets().stream()
				.filter(t -> t.groupNo() == 7).findFirst().orElseThrow();
		assertNull(board.since());
	}
}
