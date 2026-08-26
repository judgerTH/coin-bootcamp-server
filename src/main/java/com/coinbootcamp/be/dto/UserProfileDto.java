package com.coinbootcamp.be.dto;

/** GET/PATCH /api/users/me 응답. userId(DB 기본키)는 화면에 노출하지 않고 nickname만 돌려준다. */
public record UserProfileDto(String nickname) {
}
