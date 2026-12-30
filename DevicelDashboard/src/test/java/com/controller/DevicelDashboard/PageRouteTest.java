package com.controller.DevicelDashboard;

import com.controller.DevicelDashboard.config.WebConfig;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;

// App.tsx에 추가한 화면 주소가 WebConfig에도 있는지 확인. 빠지면 그 화면에서 새로고침할 때 404가 난다.
class PageRouteTest {

	@Test
	void everyReactRouteIsForwarded() throws Exception {
		String app = Files.readString(Path.of("frontend/src/app/App.tsx"));
		String config = Files.readString(Path.of("src/main/java/" + WebConfig.class.getName().replace('.', '/') + ".java"));
		Matcher route = Pattern.compile("path=\"(/[^\"]+)\"").matcher(app);
		int count = 0;
		while (route.find()) {
			count++;
			String path = route.group(1).replaceAll(":(\\w+)", "{$1}");
			assertTrue(config.contains("addViewController(\"" + path + "\")"), "WebConfig에 없는 화면 주소: " + path);
		}
		assertTrue(count >= 3, "App.tsx에서 화면 주소를 찾지 못했습니다.");
	}
}
