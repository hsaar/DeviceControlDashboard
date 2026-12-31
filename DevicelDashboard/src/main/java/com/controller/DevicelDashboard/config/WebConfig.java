package com.controller.DevicelDashboard.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

// React 화면 주소로 직접 접속하거나 새로고침해도 index.html을 돌려준다.
// frontend/src/app/App.tsx의 Route와 맞춰야 한다.
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addViewController("/login").setViewName("forward:/index.html");
        registry.addViewController("/account").setViewName("forward:/index.html");
        registry.addViewController("/matrix").setViewName("forward:/index.html");
        registry.addViewController("/schedules").setViewName("forward:/index.html");
        registry.addViewController("/status").setViewName("forward:/index.html");
        registry.addViewController("/settings").setViewName("forward:/index.html");
        registry.addViewController("/logs").setViewName("forward:/index.html");
        registry.addViewController("/channel/{id}").setViewName("forward:/index.html");
    }
}
