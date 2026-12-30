package com.controller.DevicelDashboard;

import com.controller.DevicelDashboard.repository.PcRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertEquals;

// 빈 DB, 브로커 없음: 서버가 시작되고 PC 20대가 등록되는지 확인. MySQL 대신 메모리 DB를 쓴다.
@SpringBootTest(properties = {
		"spring.datasource.url=jdbc:h2:mem:empty;MODE=MySQL;NON_KEYWORDS=VALUE",
		"spring.datasource.driver-class-name=org.h2.Driver",
		"mqtt.broker-url=tcp://127.0.0.1:1",
		"mqtt.client-id=test_empty"
})
class DevicelDashboardApplicationTests {

	@Autowired
	private PcRepository pcs;

	@Test
	void startsWithoutBrokerAndSeedsPcs() {
		assertEquals(20, pcs.count());
	}

}
