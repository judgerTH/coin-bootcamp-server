package com.coinbootcamp.be.controller;

import com.coinbootcamp.be.auth.AuthenticatedUser;
import com.coinbootcamp.be.auth.CurrentUser;
import com.coinbootcamp.be.domain.User;
import com.coinbootcamp.be.dto.NicknameUpdateRequest;
import com.coinbootcamp.be.dto.UserProfileDto;
import com.coinbootcamp.be.repository.UserRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 내 프로필 조회/수정 (2026-08-26 추가). users.id(DB 기본키)는 화면에 그대로 노출하지 않고,
 * 대신 계정 생성 시 NicknameGenerator가 지어준 무작위 닉네임을 마이페이지/랭킹에 보여주며,
 * 여기서 사용자가 원하는 닉네임으로 바꿀 수 있게 한다.
 */
@RestController
@RequestMapping("/api/users/me")
@RequiredArgsConstructor
public class UserController {

    private final UserRepository userRepository;

    @GetMapping
    public ResponseEntity<UserProfileDto> me(@CurrentUser AuthenticatedUser currentUser) {
        User user = userRepository.findById(currentUser.id())
                .orElseThrow(() -> new IllegalStateException("유저를 찾을 수 없어요"));
        return ResponseEntity.ok(new UserProfileDto(user.getNickname()));
    }

    @PatchMapping("/nickname")
    @Transactional
    public ResponseEntity<UserProfileDto> updateNickname(@CurrentUser AuthenticatedUser currentUser,
                                                           @Valid @RequestBody NicknameUpdateRequest req) {
        User user = userRepository.findById(currentUser.id())
                .orElseThrow(() -> new IllegalStateException("유저를 찾을 수 없어요"));
        user.changeNickname(req.nickname().trim());
        return ResponseEntity.ok(new UserProfileDto(user.getNickname()));
    }
}
