package com.controller.DevicelDashboard.service;

import com.controller.DevicelDashboard.entity.ChannelEntity;
import com.controller.DevicelDashboard.entity.PcEntity;
import com.controller.DevicelDashboard.repository.ChannelRepository;
import com.controller.DevicelDashboard.repository.PcRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SettingsService {

    private final PcRepository pcs;
    private final ChannelRepository channels;

    @Transactional
    public void updatePc(long id, String name, Boolean enabled, Boolean protectedPc, Boolean autoMode) {
        PcEntity pc = pcs.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "존재하지 않는 PC입니다."));
        if (name != null) {
            if (name.isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "PC 이름을 입력하세요.");
            }
            pc.setName(name.strip());
        }
        if (enabled != null) {
            pc.setEnabled(enabled);
        }
        if (protectedPc != null) {
            pc.setProtectedPc(protectedPc);
        }
        if (autoMode != null) {
            pc.setAutoMode(autoMode);
        }
    }

    @Transactional
    public void updateChannel(int groupNo, String name, Boolean enabled) {
        List<PcEntity> members = pcs.findByGroupNo(groupNo);
        if (members.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "존재하지 않는 채널입니다.");
        }
        if (enabled != null) {
            members.forEach(pc -> pc.setEnabled(enabled));
        }
        if (name != null && name.isBlank()) {
            channels.deleteById(groupNo);
        } else if (name != null) {
            channels.save(new ChannelEntity(groupNo, name.strip()));
        }
    }
}
