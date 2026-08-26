package com.coinbootcamp.be.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "users")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "toss_user_key", nullable = false, unique = true, length = 100)
    private String tossUserKey;

    @Column(name = "nickname", length = 50)
    private String nickname;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public User(String tossUserKey, String nickname) {
        this.tossUserKey = tossUserKey;
        this.nickname = nickname;
    }

    /** 마이페이지에서 사용자가 직접 닉네임을 바꿀 때 씀 (UserController 참고). */
    public void changeNickname(String nickname) {
        this.nickname = nickname;
    }
}
