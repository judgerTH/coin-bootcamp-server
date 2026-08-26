package com.coinbootcamp.be.service;

import java.security.SecureRandom;

/**
 * 신규 유저에게 자동으로 붙여주는 임시 닉네임 생성기 (2026-08-26 추가).
 *
 * 이전엔 nickname이 없으면 랭킹 화면에서 "테스터#{id}"처럼 DB 기본키(users.id)를 그대로 노출했고,
 * 토스 로그인 사용자는 사용자정보 API에서 받은 실명(AES로 복호화한 진짜 이름)이 그대로 닉네임으로
 * 저장돼서 공개 랭킹에 실명이 노출될 뻔했다 - 둘 다 문제라서, 계정 생성 시점에 여기서 무작위
 * 한글 닉네임을 지어주는 걸로 바꿨다. 사용자는 마이페이지에서 언제든 원하는 닉네임으로 바꿀 수
 * 있다 (UserController 참고).
 */
public final class NicknameGenerator {

    private static final SecureRandom RANDOM = new SecureRandom();

    private static final String[] ADJECTIVES = {
            "용감한", "즐거운", "행복한", "느긋한", "빠른", "든든한", "화끈한", "차분한",
            "엉뚱한", "신중한", "대담한", "귀여운", "영리한", "날쌘", "포근한", "씩씩한",
            "여유로운", "당당한", "부지런한", "은은한",
    };

    private static final String[] NOUNS = {
            "사자", "고래", "호랑이", "독수리", "여우", "다람쥐", "펭귄", "코끼리",
            "부엉이", "너구리", "수달", "판다", "물개", "치타", "늑대", "고슴도치",
            "황소", "매", "라마", "두더지",
    };

    private NicknameGenerator() {
    }

    /** 예: "용감한사자482" - 형용사 + 동물 + 3자리 숫자(000~999). users.nickname(50자)에 여유 있음. */
    public static String generate() {
        String adjective = ADJECTIVES[RANDOM.nextInt(ADJECTIVES.length)];
        String noun = NOUNS[RANDOM.nextInt(NOUNS.length)];
        int number = RANDOM.nextInt(1000);
        return adjective + noun + String.format("%03d", number);
    }
}
