package com.controller.DevicelDashboard;

import com.controller.DevicelDashboard.config.LoginLimiter;
import com.controller.DevicelDashboard.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
		"spring.datasource.url=jdbc:h2:mem:login;MODE=MySQL;NON_KEYWORDS=VALUE",
		"spring.datasource.driver-class-name=org.h2.Driver",
		"mqtt.broker-url=tcp://127.0.0.1:1",
		"mqtt.client-id=test_login"
})
class LoginTest {

	@Autowired
	private WebApplicationContext context;
	@Autowired
	private UserRepository users;
	@Autowired
	private LoginLimiter limiter;
	private MockMvc mvc;

	@BeforeEach
	void setUp() {
		mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
		users.deleteAll();
		limiter.succeeded("127.0.0.1");
	}

	private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
		return request.with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body);
	}

	private int send(MockHttpServletRequestBuilder request) throws Exception {
		return mvc.perform(request).andReturn().getResponse().getStatus();
	}

	private static MockHttpServletRequestBuilder login(String name, String password) {
		return post("/api/login").with(csrf()).param("username", name).param("password", password);
	}

	private MockHttpSession session(String name, String password) throws Exception {
		return (MockHttpSession) mvc.perform(login(name, password)).andExpect(status().isNoContent())
				.andReturn().getRequest().getSession();
	}

	private MockHttpSession admin() throws Exception {
		assertEquals(204, send(json(post("/api/setup"), "{\"username\":\"Boss\",\"password\":\"test-pass-1\"}")));
		return session("boss", "test-pass-1");
	}

	@Test
	void requiresLoginForEveryApi() throws Exception {
		for (String url : new String[]{"/api/pcs", "/api/logs", "/api/health", "/api/users"}) {
			assertEquals(401, send(get(url)), url);
		}
		assertEquals(401, send(json(post("/api/pcs/1/1/cmd"), "{\"cmd\":\"ON\"}")));
		assertEquals(401, send(json(post("/api/pcs/cmd"), "{\"ids\":[1],\"cmd\":\"ON\"}")));
		assertEquals(401, send(json(patch("/api/channels/1"), "{\"enabled\":false}")));
		assertEquals(401, send(delete("/api/pcs/power-on-queue").with(csrf())));
		assertEquals(401, send(json(post("/api/me/password"), "{}")));
	}

	@Test
	void firstAccountOnlyOnceAndOnlyFromServerPc() throws Exception {
		String body = "{\"username\":\"boss\",\"password\":\"test-pass-1\"}";
		mvc.perform(get("/api/me")).andExpect(jsonPath("$.setupRequired").value(true));
		assertEquals(403, send(json(post("/api/setup"), body).with(r -> {
			r.setRemoteAddr("192.168.0.20");
			return r;
		})));
		assertEquals(400, send(json(post("/api/setup"), "{\"username\":\"boss\",\"password\":\"short\"}")));
		assertEquals(204, send(json(post("/api/setup"), body)));
		assertEquals(409, send(json(post("/api/setup"), body)));
		assertFalse(users.findByUsername("boss").orElseThrow().getPasswordHash().contains("test-pass-1"));
	}

	@Test
	void viewerCanOnlyRead() throws Exception {
		MockHttpSession admin = admin();
		assertEquals(204, send(json(post("/api/users"), "{\"username\":\"guest\",\"password\":\"test-pass-2\",\"role\":\"VIEWER\"}").session(admin)));
		MockHttpSession viewer = session("guest", "test-pass-2");
		assertEquals(200, send(get("/api/pcs").session(viewer)));
		assertEquals(403, send(json(post("/api/pcs/1/1/cmd"), "{\"cmd\":\"ON\"}").session(viewer)));
		assertEquals(403, send(json(post("/api/pcs/cmd"), "{\"ids\":[1],\"cmd\":\"ON\"}").session(viewer)));
		assertEquals(403, send(json(patch("/api/channels/1"), "{\"enabled\":false}").session(viewer)));
		assertEquals(403, send(delete("/api/pcs/power-on-queue").with(csrf()).session(viewer)));
		assertEquals(403, send(get("/api/users").session(viewer)));

		// 계정을 지우면 이미 로그인한 화면도 끊긴다.
		long id = users.findByUsername("guest").orElseThrow().getId();
		assertEquals(204, send(delete("/api/users/" + id).with(csrf()).session(admin)));
		assertEquals(401, send(get("/api/pcs").session(viewer)));
		long self = users.findByUsername("boss").orElseThrow().getId();
		assertEquals(400, send(delete("/api/users/" + self).with(csrf()).session(admin)));
	}

	@Test
	void passwordChangeEndsOtherSessionsOnly() throws Exception {
		MockHttpSession here = admin();
		MockHttpSession other = session("boss", "test-pass-1");
		assertEquals(400, send(json(post("/api/me/password"), "{\"currentPassword\":\"wrong\",\"newPassword\":\"test-pass-3\"}").session(here)));
		assertEquals(204, send(json(post("/api/me/password"), "{\"currentPassword\":\"test-pass-1\",\"newPassword\":\"test-pass-3\"}").session(here)));
		assertEquals(200, send(get("/api/pcs").session(here)));
		assertEquals(401, send(get("/api/pcs").session(other)));
		assertEquals(401, send(login("boss", "test-pass-1")));
		session("boss", "test-pass-3");
	}

	@Test
	void blocksAfterRepeatedFailuresAndRejectsMissingCsrfToken() throws Exception {
		MockHttpSession admin = admin();
		assertEquals(403, send(patch("/api/channels/1").session(admin).contentType(MediaType.APPLICATION_JSON).content("{}")));
		for (int i = 0; i < 5; i++) {
			assertEquals(401, send(login("boss", "wrong-pass")));
		}
		assertEquals(429, send(login("boss", "test-pass-1")));
	}

	@Test
	void changesRoleAndRecordsAccountChanges() throws Exception {
		MockHttpSession admin = admin();
		assertEquals(204, send(json(post("/api/users"), "{\"username\":\"guest\",\"password\":\"test-pass-2\",\"role\":\"VIEWER\"}").session(admin)));
		MockHttpSession guest = session("guest", "test-pass-2");
		long id = users.findByUsername("guest").orElseThrow().getId();
		long self = users.findByUsername("boss").orElseThrow().getId();
		String toAdmin = "{\"role\":\"ADMIN\"}";

		// 조회용 계정은 자기 권한을 올리거나 기록을 볼 수 없다.
		assertEquals(403, send(json(put("/api/users/" + id + "/role"), toAdmin).session(guest)));
		assertEquals(403, send(get("/api/users/logs").session(guest)));
		assertEquals(400, send(json(put("/api/users/" + self + "/role"), "{\"role\":\"VIEWER\"}").session(admin)));
		assertEquals(400, send(json(put("/api/users/" + id + "/role"), "{}").session(admin)));

		assertEquals(204, send(json(put("/api/users/" + id + "/role"), toAdmin).session(admin)));
		assertEquals(401, send(get("/api/pcs").session(guest)));
		guest = session("guest", "test-pass-2");
		assertEquals(200, send(get("/api/users").session(guest)));

		assertEquals(204, send(json(put("/api/users/" + id + "/password"), "{\"password\":\"test-pass-4\"}").session(admin)));
		assertEquals(204, send(delete("/api/users/" + id).with(csrf()).session(admin)));
		String body = mvc.perform(get("/api/users/logs").session(admin))
				.andExpect(jsonPath("$[0].action").value("DELETE"))
				.andExpect(jsonPath("$[0].actor").value("boss"))
				.andExpect(jsonPath("$[0].target").value("guest"))
				.andExpect(jsonPath("$[1].action").value("PASSWORD"))
				.andExpect(jsonPath("$[2].action").value("ROLE"))
				.andExpect(jsonPath("$[2].role").value("ADMIN"))
				.andExpect(jsonPath("$[3].action").value("CREATE"))
				.andReturn().getResponse().getContentAsString();
		assertFalse(body.contains("test-pass"));
	}

	@Test
	void neverReturnsPasswordOrHash() throws Exception {
		MockHttpSession admin = admin();
		for (String url : new String[]{"/api/me", "/api/users", "/api/users/logs", "/api/logs"}) {
			String body = mvc.perform(get(url).session(admin)).andExpect(status().isOk())
					.andReturn().getResponse().getContentAsString().toLowerCase();
			assertFalse(body.contains("bcrypt") || body.contains("hash") || body.contains("test-pass"), url);
		}
	}
}
