package com.controller.DevicelDashboard.dto;

import com.controller.DevicelDashboard.entity.UserEntity.Role;
import jakarta.validation.constraints.NotNull;

// 로그인과 계정 API의 요청과 응답. 비밀번호는 응답에 넣지 않는다.
public final class AccountDtos {

    // username이 null이면 로그인하지 않은 상태. setupRequired: 계정이 하나도 없음
    public record Me(String username, Role role, boolean setupRequired, boolean setupAllowed) {
    }

    public record User(Long id, String username, Role role) {
    }

    public record Setup(@NotNull(message = "아이디를 입력하세요.") String username,
                        @NotNull(message = "비밀번호를 입력하세요.") String password) {
    }

    public record NewUser(@NotNull(message = "아이디를 입력하세요.") String username,
                          @NotNull(message = "비밀번호를 입력하세요.") String password,
                          @NotNull(message = "권한을 선택하세요.") Role role) {
    }

    public record ChangeRole(@NotNull(message = "권한을 선택하세요.") Role role) {
    }

    public record ResetPassword(@NotNull(message = "비밀번호를 입력하세요.") String password) {
    }

    public record ChangePassword(@NotNull(message = "현재 비밀번호를 입력하세요.") String currentPassword,
                                 @NotNull(message = "새 비밀번호를 입력하세요.") String newPassword) {
    }

    private AccountDtos() {
    }
}
