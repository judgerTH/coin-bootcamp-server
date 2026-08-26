package com.coinbootcamp.be.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** PATCH /api/users/me/nickname 요청 바디. */
public record NicknameUpdateRequest(
        @NotBlank(message = "닉네임을 입력해주세요")
        @Size(min = 2, max = 12, message = "닉네임은 2~12자로 입력해주세요")
        @Pattern(regexp = "^[가-힣a-zA-Z0-9]+$", message = "닉네임은 한글/영문/숫자만 사용할 수 있어요 (공백·특수문자 불가)")
        String nickname
) {
}
