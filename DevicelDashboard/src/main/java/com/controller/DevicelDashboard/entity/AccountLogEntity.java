package com.controller.DevicelDashboard.entity;

import com.controller.DevicelDashboard.entity.UserEntity.Role;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

// 계정 변경 기록 한 줄. API 응답으로도 그대로 쓴다.
@Entity
@Table(name = "account_logs")
@Getter
@NoArgsConstructor @AllArgsConstructor
public class AccountLogEntity {

    public enum Action { CREATE, DELETE, ROLE, PASSWORD }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String actor; // 변경한 사람

    @Column(nullable = false)
    private String target; // 변경된 계정

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Action action;

    @Enumerated(EnumType.STRING)
    private Role role; // CREATE, ROLE일 때 새 권한

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
