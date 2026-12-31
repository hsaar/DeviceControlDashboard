package com.controller.DevicelDashboard;

import com.controller.DevicelDashboard.config.UnknownPageResolver;
import jakarta.servlet.RequestDispatcher;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.servlet.ModelAndView;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class UnknownPageTest {

	private static ModelAndView resolve(String path, HttpStatus status) {
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.setAttribute(RequestDispatcher.ERROR_REQUEST_URI, path);
		return new UnknownPageResolver().resolveErrorView(request, status, Map.of());
	}

	@Test
	void unknownPageShowsReactScreenWith404() {
		ModelAndView view = resolve("/nothing/here", HttpStatus.NOT_FOUND);
		assertEquals("forward:/index.html", view.getViewName());
		assertEquals(HttpStatus.NOT_FOUND, view.getStatus());
	}

	@Test
	void apiFilesAndOtherErrorsAreLeftAlone() {
		assertNull(resolve("/api/nothing", HttpStatus.NOT_FOUND));
		assertNull(resolve("/assets/old.js", HttpStatus.NOT_FOUND));
		assertNull(resolve("/logs", HttpStatus.INTERNAL_SERVER_ERROR));
	}
}
