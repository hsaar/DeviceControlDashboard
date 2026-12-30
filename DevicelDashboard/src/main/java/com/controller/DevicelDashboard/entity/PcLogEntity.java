package com.controller.DevicelDashboard.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "pc_logs")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
public class PcLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "pc_id", nullable = false)
    private Long pcId;

    @Column(name = "event_type", nullable = false)
    private String eventType; // STATUS, CMD

    @Column(nullable = false)
    private String value;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    private String username; // 명령한 사람. STATUS 기록이면 null
}
