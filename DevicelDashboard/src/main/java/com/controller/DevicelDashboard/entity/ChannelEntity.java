package com.controller.DevicelDashboard.entity;

import jakarta.persistence.*;
import lombok.*;

// 이름을 정한 채널(ESP32 보드 하나가 맡는 PC 묶음)
@Entity
@Table(name = "channels")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
public class ChannelEntity {

    @Id
    @Column(name = "group_no")
    private Integer groupNo;

    @Column(nullable = false)
    private String name;
}
