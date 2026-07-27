# indoor-fire-backend-server

## 개요

실내 화재 감지 시스템의 백엔드 서버로, 현장에 설치된 디바이스가 RTSP 카메라 영상을 분석해 화재/연기를 탐지하면 이를 수집·검증·기록하고 사용자에게 알림을 전달하는 역할을 담당한다. Java 17, Spring Boot 3.2 기반이며 외부(클라이언트)용 API와 내부(관리자)용 API가 분리되어 있다.

## 기술 스택

- **Backend**: Spring Boot, Spring Security(JWT), Spring Data JPA(Hibernate), Spring WebFlux
- **Database**: PostgreSQL, Flyway(마이그레이션), Hibernate Vector(벡터 데이터)
- **외부 연동**: Firebase Admin SDK(Push 알림), AWS S3(파일 저장), Slack Webhook(운영 알림)
- **관측성**: Spring Boot Actuator + Micrometer Prometheus 레지스트리
- **기타**: Thumbnailator(이미지 처리), JJWT, Springdoc OpenAPI, Lombok
- **테스트**: JUnit5, Testcontainers(PostgreSQL), JaCoCo 커버리지 리포트

## 프로젝트 구조

```
src/main/java/.../
├── config/       # 설정 클래스(보안, JPA, S3, SMTP 등)
├── controller/   # external(공개 API) / internal(관리자 API)
├── database/     # 엔티티·리포지토리·열거형 타입
├── dto/          # 요청/응답 데이터 전송 객체
├── service/      # 카메라·이벤트·알림·리포트 등 도메인 로직
└── util/         # 암호화·JWT·로깅 등 유틸리티
```

## 주요 기능

- 카메라 등록/관리(RTSP 스트리밍, CSV 대량 업로드)
- 화재/연기 이벤트 수집·처리 및 검출 영역 비율 기반 오탐 필터링(전체 이미지 대비 1% 미만 시 추론 생략)
- 클라이언트/사용자 인증 및 권한 관리, 디바이스 heartbeat 동기화
- Firebase Push·이메일 알림, Slack을 통한 운영 모니터링 연동
- JVM/Tomcat 메트릭을 Prometheus 포맷으로 노출하는 관측성 엔드포인트

## 문서 구성

`docs/` 디렉터리에 아키텍처 개요, API 레퍼런스, E2E 테스트 가이드, 관측성, 장애 대응(포스트모템) 등 운영 문서가 정리되어 있다. `TESTING.md`에는 Testcontainers 기반 테스트 실행 방법이 별도로 설명되어 있다.
