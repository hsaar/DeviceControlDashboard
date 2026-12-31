package com.controller.DevicelDashboard.controller;

import com.controller.DevicelDashboard.dto.AccountDtos.*;
import com.controller.DevicelDashboard.entity.AccountLogEntity;
import com.controller.DevicelDashboard.entity.UserEntity.Role;
import com.controller.DevicelDashboard.service.AccountService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.List;

// 로그인(POST /api/login)과 로그아웃(POST /api/logout)은 SecurityConfig가 처리한다.
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class AccountController {

    private final AccountService accounts;

    // 로그인 상태: GET http://localhost:8080/api/me
    @GetMapping("/me")
    public Me me(Authentication auth, HttpServletRequest request) {
        if (auth == null) {
            return new Me(null, null, accounts.isSetupRequired(), isServerPc(request));
        }
        boolean admin = auth.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        return new Me(auth.getName(), admin ? Role.ADMIN : Role.VIEWER, false, false);
    }

    // 첫 관리자 계정 만들기. 다른 사람이 먼저 만들지 못하게 서버 PC에서만 허용한다.
    @PostMapping("/setup")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setup(@Valid @RequestBody Setup body, HttpServletRequest request) {
        if (!isServerPc(request)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "서버 PC에서 localhost로 접속해 만드세요.");
        }
        accounts.setup(body.username(), body.password());
    }

    @PostMapping("/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@Valid @RequestBody ChangePassword body, Authentication auth, HttpServletRequest request) {
        accounts.changeOwnPassword(auth.getName(), body.currentPassword(), body.newPassword(), sessionId(request));
    }

    @GetMapping("/users")
    public List<User> users() {
        return accounts.list();
    }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void createUser(@Valid @RequestBody NewUser body, Authentication auth) {
        accounts.create(body.username(), body.password(), body.role(), auth.getName());
    }

    // 계정 변경 기록 20개(최신순). beforeId를 주면 그보다 이전 기록을 준다.
    @GetMapping("/users/logs")
    public List<AccountLogEntity> logs(@RequestParam(defaultValue = "" + Long.MAX_VALUE) long beforeId) {
        return accounts.logs(beforeId);
    }

    @PutMapping("/users/{id}/role")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changeRole(@PathVariable long id, @Valid @RequestBody ChangeRole body, Authentication auth) {
        accounts.changeRole(id, body.role(), auth.getName());
    }

    @PutMapping("/users/{id}/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@PathVariable long id, @Valid @RequestBody ResetPassword body, Authentication auth,
                              HttpServletRequest request) {
        accounts.resetPassword(id, body.password(), auth.getName(), sessionId(request));
    }

    @DeleteMapping("/users/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteUser(@PathVariable long id, Authentication auth) {
        accounts.delete(id, auth.getName());
    }

    private static String sessionId(HttpServletRequest request) {
        return request.getSession().getId();
    }

    private static boolean isServerPc(HttpServletRequest request) {
        try {
            return InetAddress.getByName(request.getRemoteAddr()).isLoopbackAddress();
        } catch (UnknownHostException e) {
            return false;
        }
    }
}
