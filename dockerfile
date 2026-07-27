# JDK를 사용하여, 애플리케이션을 빌드한다.
# FROM --platform=linux/amd64 gradle:8.7.0-jdk17-alpine AS build
FROM --platform=linux/amd64 gradle:8.7-jdk17 AS build
WORKDIR /app
COPY . .

# Gradle 및 JVM 메모리 설정
ENV GRADLE_OPTS="-Dorg.gradle.daemon=false -Dorg.gradle.parallel=true -Dorg.gradle.workers.max=4 -Dorg.gradle.jvmargs=-Xmx4g -XX:MaxMetaspaceSize=512m"
ENV JAVA_TOOL_OPTIONS="-Xmx4g -Xms1g -XX:MaxMetaspaceSize=1g"
RUN gradle clean 
RUN gradle build -x test --no-daemon --max-workers 2 -Dorg.gradle.jvmargs="-Xmx4g -XX:MaxMetaspaceSize=512m" --info


# JRE를 사용하여, 애플리케이션을 실행한다.
FROM --platform=linux/amd64 eclipse-temurin:17-jre-jammy
WORKDIR /app

# 런타임 JVM 기본값 (FSIF-1415 포스트모템 조치) — 스레드 상향 시 동시 이미지 버퍼 증가로 인한
# 힙 부족·GC freeze 를 막고, OOM 시 힙 덤프를 자동 수집한다. docker-compose env 로 override 가능.
ENV JAVA_TOOL_OPTIONS="-Xmx4g -Xms2g -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=/var/log/gc"
RUN mkdir -p /var/log/gc

COPY --from=build /app/build/libs/*.jar app.jar
COPY --from=build /app/src/main/resources/firebase/firebase-service-account.json /app/src/main/resources/firebase/firebase-service-account.json
COPY --from=build /app/src/main/resources/email/email-template.html /app/src/main/resources/email/email-template.html
COPY --from=build /app/src/main/resources/email/weekly-report-template.html /app/src/main/resources/email/weekly-report-template.html
COPY --from=build /app/src/main/resources/image/fire-event.png /app/src/main/resources/image/fire-event.png
EXPOSE 8080
ENTRYPOINT [ "java", "-jar", "app.jar" ]
