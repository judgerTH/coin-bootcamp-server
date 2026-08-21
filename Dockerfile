# ===== 빌드 스테이지 =====
# gradlew(wrapper)를 그대로 사용해서 빌드 - Gradle 9.5.1 / JDK 21 (build.gradle의 toolchain과 일치).
FROM eclipse-temurin:21-jdk AS builder
WORKDIR /app
COPY . .
RUN chmod +x gradlew && ./gradlew clean bootJar -x test --no-daemon

# ===== 실행 스테이지 =====
# 빌드 도구 없이 JRE만 있는 가벼운 이미지로 최종 실행.
FROM eclipse-temurin:21-jre-alpine AS runner
WORKDIR /app
COPY --from=builder /app/build/libs/*.jar app.jar

# API 서버라 이 포트가 실제로 쓰인다 (docker-compose.yml에서 호스트로 매핑함).
EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]
