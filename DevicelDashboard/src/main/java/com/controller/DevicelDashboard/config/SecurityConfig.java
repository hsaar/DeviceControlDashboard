package com.controller.DevicelDashboard.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.session.HttpSessionEventPublisher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

// 화면 파일은 누구나 받을 수 있지만, 데이터와 명령(/api)은 로그인해야 쓸 수 있다.
@Configuration
@RequiredArgsConstructor
public class SecurityConfig {

    private final LoginLimiter limiter;

    @Bean
    SecurityFilterChain security(HttpSecurity http, SessionRegistry sessions) throws Exception {
        return http
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/api/me", "/api/setup").permitAll()
                        .requestMatchers("/api/me/password").authenticated()
                        .requestMatchers("/api/users/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/**").authenticated()
                        .requestMatchers("/api/**").hasRole("ADMIN") // 명령과 설정 변경
                        .anyRequest().permitAll())
                .csrf(c -> c.spa()) // 화면은 XSRF-TOKEN 쿠키를 X-XSRF-TOKEN 헤더로 보낸다 (api.ts)
                .formLogin(f -> f
                        .loginPage("/login")
                        .loginProcessingUrl("/api/login")
                        .successHandler((request, response, auth) -> {
                            limiter.succeeded(request.getRemoteAddr());
                            response.setStatus(204);
                        })
                        .failureHandler((request, response, e) -> {
                            if (e instanceof InternalAuthenticationServiceException) {
                                write(response, 503, "DB에 연결할 수 없습니다.");
                                return;
                            }
                            limiter.failed(request.getRemoteAddr());
                            write(response, 401, "아이디 또는 비밀번호가 올바르지 않습니다.");
                        }))
                .logout(l -> l
                        .logoutUrl("/api/logout")
                        .logoutSuccessHandler((request, response, auth) -> response.setStatus(204)))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((request, response, ex) -> write(response, 401, "로그인이 필요합니다."))
                        .accessDeniedHandler((request, response, ex) -> write(response, 403, "이 작업을 할 권한이 없습니다.")))
                .requestCache(c -> c.disable())
                .sessionManagement(s -> s
                        .maximumSessions(-1) // 개수는 제한하지 않고, 계정을 지웠을 때 끊기 위해 추적만 한다.
                        .sessionRegistry(sessions)
                        .expiredSessionStrategy(event -> write(event.getResponse(), 401, "다시 로그인하세요.")))
                .addFilterBefore(new LimitFilter(limiter), UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    @Bean
    static SessionRegistry sessionRegistry() {
        return new SessionRegistryImpl();
    }

    @Bean
    static HttpSessionEventPublisher sessionEvents() {
        return new HttpSessionEventPublisher();
    }

    @Bean
    static PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    private static void write(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("text/plain;charset=UTF-8");
        response.getWriter().write(message);
    }

    private static class LimitFilter extends OncePerRequestFilter {

        // 로그인 처리와 같은 방식으로 주소를 비교한다. 다르게 적은 주소로 제한을 피할 수 없다.
        private static final RequestMatcher LOGIN =
                PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/login");

        private final LoginLimiter limiter;

        LimitFilter(LoginLimiter limiter) {
            this.limiter = limiter;
        }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
            if (LOGIN.matches(request) && limiter.isBlocked(request.getRemoteAddr())) {
                write(response, 429, "여러 번 틀려서 로그인을 잠시 막았습니다. 1분 뒤에 다시 시도하세요.");
                return;
            }
            chain.doFilter(request, response);
        }
    }
}
