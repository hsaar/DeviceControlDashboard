package com.controller.DevicelDashboard.config;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.webmvc.autoconfigure.error.ErrorViewResolver;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.ModelAndView;

import java.util.Map;

// 없는 주소를 브라우저로 열면 영어 오류 페이지 대신 React의 안내 화면을 보여 준다. 응답 코드는 404 그대로다.
// API와 파일(.js 등)은 화면이 아니므로 제외한다.
@Component
public class UnknownPageResolver implements ErrorViewResolver {

    @Override
    public ModelAndView resolveErrorView(HttpServletRequest request, HttpStatus status, Map<String, Object> model) {
        String path = String.valueOf(request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI));
        if (status != HttpStatus.NOT_FOUND || path.startsWith("/api/") || path.contains(".")) {
            return null;
        }
        return new ModelAndView("forward:/index.html", HttpStatus.NOT_FOUND);
    }
}
