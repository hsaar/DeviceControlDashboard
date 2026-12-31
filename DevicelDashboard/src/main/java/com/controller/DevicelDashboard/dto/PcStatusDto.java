package com.controller.DevicelDashboard.dto;

import com.controller.DevicelDashboard.entity.PcEntity;

import java.time.LocalDateTime;

// status: ON, OFF, UNKNOWN(확인 안 됨), OFFLINE(ESP32 보드 연결 끊김)
// channelName: 이름을 정하지 않은 채널이면 null. enabled: false면 화면에서 숨김
// protectedPc: true면 여러 대를 한 번에 끄는 명령에서 제외
// autoMode: true면 예약에 따라 켜고 끔
// queued: true면 전체 켜기의 순서를 기다리는 중
public record PcStatusDto(Long id, Integer groupNo, Integer pcNo, String name, String status, LocalDateTime updatedAt,
                          String channelName, boolean enabled, boolean protectedPc, boolean autoMode, boolean queued) {

    public static PcStatusDto of(PcEntity pc, String status, String channelName, boolean queued) {
        return new PcStatusDto(pc.getId(), pc.getGroupNo(), pc.getPcNo(), pc.getName(), status, pc.getUpdatedAt(),
                channelName, pc.isEnabled(), pc.isProtectedPc(), pc.isAutoMode(), queued);
    }
}
