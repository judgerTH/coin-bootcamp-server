package com.coinbootcamp.be.dto;

import com.coinbootcamp.be.auth.toss.TossLoginReferrer;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** 프론트가 appLogin()으로 받은 authorizationCode/referrer를 그대로 실어 보내는 요청. */
public record TossCallbackRequest(
        @NotBlank String authorizationCode,
        @NotNull TossLoginReferrer referrer
) {
}
