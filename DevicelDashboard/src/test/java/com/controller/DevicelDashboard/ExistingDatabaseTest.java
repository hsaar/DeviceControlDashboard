package com.controller.DevicelDashboard;

import com.controller.DevicelDashboard.repository.PcRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Flyway를 넣기 전에 만든 DB: 기존 PC를 바꾸거나 추가하지 않는지 확인
@SpringBootTest(properties = {
		"spring.datasource.url=jdbc:h2:mem:existing;MODE=MySQL;NON_KEYWORDS=VALUE;INIT=RUNSCRIPT FROM 'classpath:existing-db.sql'",
		"spring.datasource.driver-class-name=org.h2.Driver",
		"mqtt.broker-url=tcp://127.0.0.1:1",
		"mqtt.client-id=test_existing"
})
class ExistingDatabaseTest {

	@Autowired
	private PcRepository pcs;

	@Test
	void keepsExistingPcs() {
		assertEquals(1, pcs.count());
		assertEquals("내 PC", pcs.findAll().get(0).getName());
		assertTrue(pcs.findAll().get(0).isEnabled());
	}

}
