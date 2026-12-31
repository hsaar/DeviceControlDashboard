package com.controller.DevicelDashboard.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "connection_logs")
@Getter
@NoArgsConstructor @AllArgsConstructor
public class ConnectionLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "group_no", nullable = false)
    private int groupNo; // 보드 번호. 0이면 Mosquitto

    @Column(nullable = false)
    private boolean online;

    @Column(name = "checked_later", nullable = false)
    private boolean checkedLater; // 실제로 바뀐 때가 아니라 서버가 나중에 확인한 시각

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
