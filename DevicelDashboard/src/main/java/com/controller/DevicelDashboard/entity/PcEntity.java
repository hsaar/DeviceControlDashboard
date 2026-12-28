package com.controller.DevicelDashboard.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "pcs")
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
}
