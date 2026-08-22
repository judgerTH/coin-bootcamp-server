package com.coinbootcamp.be.exception;

/** 업비트 등 외부 API 호출이 실패했을 때 던진다. 클라이언트 요청 자체는 잘못이 없으므로 4xx와 구분한다. */
public class UpstreamServiceException extends RuntimeException {
    public UpstreamServiceException(String message, Throwable cause) {
        super(message, cause);
    }
}
