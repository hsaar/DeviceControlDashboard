package com.controller.DevicelDashboard.config;

import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

// 비밀번호를 계속 맞혀 보지 못하게, 같은 주소에서 5번 틀리면 1분 동안 로그인을 막는다.
@Component
public class LoginLimiter {

    private static final int MAX_FAILURES = 5;
    private static final long BLOCK_MS = 60_000;

    private record Failures(int count, long lastAt) {
    }

    private final Map<String, Failures> byAddress = new HashMap<>();

    public synchronized boolean isBlocked(String address) {
        removeOld();
        Failures f = byAddress.get(address);
        return f != null && f.count() >= MAX_FAILURES;
    }

    public synchronized void failed(String address) {
        removeOld();
        Failures f = byAddress.get(address);
        byAddress.put(address, new Failures(f == null ? 1 : f.count() + 1, System.currentTimeMillis()));
    }

    public synchronized void succeeded(String address) {
        byAddress.remove(address);
    }

    private void removeOld() {
        long now = System.currentTimeMillis();
        byAddress.values().removeIf(f -> now - f.lastAt() > BLOCK_MS);
    }
}
