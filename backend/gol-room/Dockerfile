FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

# 소스보다 먼저 복사해 의존성 계층을 캐시한다, src 만 바뀌면 이 계층은 재사용된다
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
RUN ./gradlew --no-daemon dependencies > /dev/null 2>&1 || true

COPY src src
RUN ./gradlew --no-daemon bootJar

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /workspace/build/libs/*.jar app.jar

ENTRYPOINT ["java", "-jar", "app.jar"]
