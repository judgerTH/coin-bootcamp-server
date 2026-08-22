package com.coinbootcamp.be.exception;

/** 인증/인가 실패 시 던진다 (예: 관리자 시크릿 불일치). */
public class ForbiddenException extends RuntimeException {
    public ForbiddenException(String message) {
        super(message);
    }
}
