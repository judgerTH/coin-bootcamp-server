package com.coinbootcamp.be.auth;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 컨트롤러 메서드 파라미터에 붙이면 {@link CurrentUserArgumentResolver}가 {@link AuthenticatedUser}를 채워준다. */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
public @interface CurrentUser {
}
