package com.controller.DevicelDashboard.service;

import com.controller.DevicelDashboard.dto.AccountDtos.User;
import com.controller.DevicelDashboard.entity.UserEntity;
import com.controller.DevicelDashboard.entity.UserEntity.Role;
import com.controller.DevicelDashboard.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AccountService implements UserDetailsService {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final SessionRegistry sessions;

    @Override
    public UserDetails loadUserByUsername(String username) {
        UserEntity user = users.findByUsername(normalize(username))
                .orElseThrow(() -> new UsernameNotFoundException("없는 계정"));
        return org.springframework.security.core.userdetails.User.withUsername(user.getUsername())
                .password(user.getPasswordHash()).roles(user.getRole().name()).build();
    }

    public boolean isSetupRequired() {
        return users.count() == 0;
    }

    // 첫 관리자 계정. 동시에 두 번 요청해도 하나만 만들어진다.
    public synchronized void setup(String username, String password) {
        if (!isSetupRequired()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 계정이 있습니다. 로그인하세요.");
        }
        create(username, password, Role.ADMIN);
    }

    public List<User> list() {
        return users.findAll().stream().map(u -> new User(u.getId(), u.getUsername(), u.getRole())).toList();
    }

    public synchronized void create(String username, String password, Role role) {
        String name = normalize(username);
        if (!name.matches("[\\p{L}\\p{N}_.-]{2,30}")) {
            throw badRequest("아이디는 2~30자의 글자, 숫자, _ . - 만 쓸 수 있습니다.");
        }
        checkPassword(password);
        if (users.existsByUsername(name)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 있는 아이디입니다.");
        }
        users.save(new UserEntity(null, name, encoder.encode(password), role, LocalDateTime.now()));
    }

    // 자기 계정은 지울 수 없으므로 관리자가 항상 한 명 이상 남는다.
    public void delete(long id, String currentUsername) {
        UserEntity user = find(id);
        if (user.getUsername().equals(currentUsername)) {
            throw badRequest("로그인한 계정은 지울 수 없습니다.");
        }
        users.delete(user);
        expireSessions(user.getUsername(), null);
    }

    public void resetPassword(long id, String password, String currentSessionId) {
        savePassword(find(id), password, currentSessionId);
    }

    public void changeOwnPassword(String username, String current, String next, String currentSessionId) {
        UserEntity user = users.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "없는 계정입니다."));
        if (!encoder.matches(current, user.getPasswordHash())) {
            throw badRequest("현재 비밀번호가 올바르지 않습니다.");
        }
        savePassword(user, next, currentSessionId);
    }

    private void savePassword(UserEntity user, String password, String currentSessionId) {
        checkPassword(password);
        user.setPasswordHash(encoder.encode(password));
        users.save(user);
        expireSessions(user.getUsername(), currentSessionId);
    }

    // 지운 계정이나 비밀번호를 바꾼 계정으로 다른 곳에서 로그인한 상태를 끊는다.
    private void expireSessions(String username, String exceptSessionId) {
        for (Object principal : sessions.getAllPrincipals()) {
            if (principal instanceof UserDetails user && user.getUsername().equals(username)) {
                sessions.getAllSessions(principal, false).stream()
                        .filter(s -> !s.getSessionId().equals(exceptSessionId))
                        .forEach(s -> s.expireNow());
            }
        }
    }

    private UserEntity find(long id) {
        return users.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "없는 계정입니다."));
    }

    private static void checkPassword(String password) {
        if (password.length() < 8) {
            throw badRequest("비밀번호는 8자 이상이어야 합니다.");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) { // bcrypt가 처리하는 최대 길이
            throw badRequest("비밀번호가 너무 깁니다. 영문 72자, 한글 24자까지 쓸 수 있습니다.");
        }
    }

    private static String normalize(String username) {
        return username.strip().toLowerCase(Locale.ROOT);
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
