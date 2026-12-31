package com.controller.DevicelDashboard;

import com.controller.DevicelDashboard.dto.PcStatusDto;
import com.controller.DevicelDashboard.entity.PcEntity;
import com.controller.DevicelDashboard.repository.PcRepository;
import com.controller.DevicelDashboard.service.PcService;
import com.controller.DevicelDashboard.service.SettingsService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
		"spring.datasource.url=jdbc:h2:mem:settings;MODE=MySQL;NON_KEYWORDS=VALUE",
		"spring.datasource.driver-class-name=org.h2.Driver",
		"mqtt.broker-url=tcp://127.0.0.1:1",
		"mqtt.client-id=test_settings"
})
class SettingsTest {

	@Autowired
	private SettingsService settings;
	@Autowired
	private PcService service;
	@Autowired
	private PcRepository pcs;

	private PcEntity pc(int groupNo, int pcNo) {
		return pcs.findByGroupNoAndPcNo(groupNo, pcNo).orElseThrow();
	}

	private PcStatusDto shown(int groupNo, int pcNo) {
		return service.getAllPcs().stream()
				.filter(p -> p.groupNo() == groupNo && p.pcNo() == pcNo).findFirst().orElseThrow();
	}

	@Test
	void changesOnlyGivenPcValues() {
		long id = pc(1, 1).getId();
		settings.updatePc(id, " 회의실 PC ", null, null, null);
		assertEquals("회의실 PC", shown(1, 1).name());
		assertTrue(shown(1, 1).enabled());
		settings.updatePc(id, null, false, null, null);
		service.updateStatusFromEsp32(1, 1, "ON");
		assertEquals("회의실 PC", shown(1, 1).name());
		assertFalse(shown(1, 1).enabled());
		assertThrows(ResponseStatusException.class, () -> settings.updatePc(id, " ", null, null, null));
		assertThrows(ResponseStatusException.class, () -> settings.updatePc(9999, "x", null, null, null));
	}

	@Test
	void refusesCommandToHiddenPc() {
		settings.updatePc(pc(1, 2).getId(), null, false, null, null);
		ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> service.sendCommand(1, 2, "ON", "tester"));
		assertEquals(409, e.getStatusCode().value());
	}

	@Test
	void namesAndClearsChannel() {
		assertEquals("채널 2", shown(2, 1).channelName());
		settings.updateChannel(2, "2층", null);
		settings.updateChannel(2, "3층", null);
		assertEquals("3층", shown(2, 1).channelName());
		assertEquals("채널 1", shown(1, 1).channelName());
		settings.updateChannel(2, "", null);
		settings.updateChannel(2, "", null);
		assertEquals("채널 2", shown(2, 1).channelName());
		assertThrows(ResponseStatusException.class, () -> settings.updateChannel(99, "x", null));
	}

	@Test
	void hidesAndShowsWholeChannel() {
		settings.updateChannel(3, "3층", null);
		settings.updateChannel(3, null, false);
		for (int pcNo = 1; pcNo <= 4; pcNo++) {
			assertFalse(shown(3, pcNo).enabled());
		}
		assertEquals("3층", shown(3, 1).channelName());
		assertTrue(shown(4, 1).enabled());
		settings.updateChannel(3, null, true);
		assertTrue(shown(3, 4).enabled());
	}

	@Test
	void savesProtection() {
		assertFalse(shown(5, 1).protectedPc());
		settings.updatePc(pc(5, 1).getId(), null, null, true, null);
		assertTrue(shown(5, 1).protectedPc());
		assertTrue(shown(5, 1).enabled());
	}
}
