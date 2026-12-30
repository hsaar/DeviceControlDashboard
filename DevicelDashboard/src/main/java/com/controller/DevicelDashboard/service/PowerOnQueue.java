package com.controller.DevicelDashboard.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

// 전체 켜기를 기다리는 PC. 여러 대가 동시에 켜져 순간 전력이 커지지 않게 간격을 둔다.
// 메모리에만 있으므로 서버를 다시 시작하면 비워진다.
@Component
public class PowerOnQueue {

    public record Item(long pcId, String username) {
    }

    private final long intervalNanos;
    private final Map<Long, Item> waiting = new LinkedHashMap<>(); // 넣은 순서 유지
    private Long lastSentAt;

    public PowerOnQueue(@Value("${power-on.interval-ms}") long intervalMs) {
        this.intervalNanos = intervalMs * 1_000_000;
    }

    public synchronized void add(long pcId, String username) {
        waiting.putIfAbsent(pcId, new Item(pcId, username));
    }

    public synchronized boolean remove(long pcId) {
        return waiting.remove(pcId) != null;
    }

    public synchronized List<Long> clear() {
        List<Long> ids = List.copyOf(waiting.keySet());
        waiting.clear();
        return ids;
    }

    public synchronized Set<Long> ids() {
        return Set.copyOf(waiting.keySet());
    }

    // 다음 차례를 꺼낸다. 기다리는 PC가 없거나 아직 간격이 지나지 않았으면 null
    public synchronized Item next() {
        if (waiting.isEmpty() || (lastSentAt != null && System.nanoTime() - lastSentAt < intervalNanos)) {
            return null;
        }
        Item item = waiting.values().iterator().next();
        waiting.remove(item.pcId());
        return item;
    }

    public synchronized void sent() {
        lastSentAt = System.nanoTime();
    }
}
