package com.controller.DevicelDashboard.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.DynamicUpdate;

import java.time.LocalDateTime;

// 요일과 시각에 맞춰 PC를 켜거나 끄는 예약
@Entity
@Table(name = "schedules")
@DynamicUpdate // 예약을 고치는 동안 실행 결과가 저장되어도 덮어쓰지 않는다.
@Getter @Setter
@NoArgsConstructor
public class ScheduleEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "group_no")
    private Integer groupNo; // null이면 모든 채널

    @Column(nullable = false)
    private String days; // 1(월)~7(일). 평일이면 12345

    @Column(name = "run_time", nullable = false)
    private String time; // 09:00

    @Column(nullable = false)
    private String cmd; // ON, OFF

    @Column(nullable = false)
    private boolean enabled;

    @Column(name = "last_run_at")
    private LocalDateTime lastRunAt;

    @Column(name = "last_result")
    private String lastResult;
}
