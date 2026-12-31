package com.controller.DevicelDashboard.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.DynamicUpdate;

import java.time.LocalDateTime;

@Entity
@Table(name = "pcs")
@DynamicUpdate // 바뀐 컬럼만 저장: 상태 수신과 이름 수정이 겹쳐도 서로 덮어쓰지 않는다.
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
public class PcEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "group_no", nullable = false)
    private Integer groupNo;

    @Column(name = "pc_no", nullable = false)
    private Integer pcNo;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String status; // ON, OFF, UNKNOWN

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(nullable = false)
    private boolean enabled = true; // false면 화면에서 숨기고 명령을 막는다.

    @Column(name = "is_protected", nullable = false)
    private boolean protectedPc; // true면 여러 대를 한 번에 끄는 명령에서 제외한다.

    @Column(name = "auto_mode", nullable = false)
    private boolean autoMode; // true면 예약에 따라 켜고 끈다.
}
