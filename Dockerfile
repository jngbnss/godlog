# 1) 프론트엔드 빌드
FROM node:22 AS web
WORKDIR /web
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

# 2) 백엔드 빌드 (프론트 결과물을 static으로 포함)
FROM eclipse-temurin:21-jdk AS api
WORKDIR /src
COPY backend/ ./
COPY --from=web /web/dist/ src/main/resources/static/
RUN chmod +x gradlew && ./gradlew bootJar -x test --no-daemon -q

# 3) 실행
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 10001 godlog
COPY --from=api /src/build/libs/*.jar app.jar
USER godlog
ENV SPRING_PROFILES_ACTIVE=prod TZ=UTC
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
