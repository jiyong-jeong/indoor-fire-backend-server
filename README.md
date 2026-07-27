# Indoor Fire Backend Server

실내 화재 감지 시스템을 위한 Spring Boot 기반 백엔드 서버입니다.

## 프로젝트 개요

- **프로젝트 명**: indoor-fire-backend-server
- **버전**: 0.12.0
- **Java 버전**: 17
- **Spring Boot 버전**: 3.2.12
- **주요 기능**: 실내 화재 감지, 카메라 관리, 이벤트 처리, 알림 시스템

## 주요 기능

### 핵심 기능
- **카메라 관리**: RTSP 스트리밍을 통한 카메라 등록/관리
- **이벤트 처리**: 화재 감지 이벤트 수집 및 처리
- **검출 영역 필터링**: 작은 검출 영역 자동 필터링 (전체 이미지 대비 1% 미만)
- **사용자 관리**: 클라이언트/사용자 인증 및 권한 관리
- **알림 시스템**: Firebase Push 알림, 이메일 알림
- **관리자 기능**: 대량 카메라 등록, 사용자 관리

### API 기능
- **External API**: 클라이언트용 공개 API
- **Internal API**: 관리자용 내부 API
- **CSV 대량 업로드**: 카메라 정보 CSV 파일을 통한 대량 등록

## 기술 스택

### Backend Framework
- **Spring Boot** 3.2.12
- **Spring Security** (JWT 기반 인증)
- **Spring Data JPA** (Hibernate)
- **Spring WebFlux** (비동기 처리)

### Database
- **PostgreSQL** (메인 데이터베이스)
- **Flyway** (DB 마이그레이션)
- **Hibernate Vector** (벡터 데이터 지원)

### 외부 서비스
- **Firebase Admin SDK** (Push 알림)
- **AWS S3** (파일 저장)
- **Slack Webhook** (알림 연동)

### 기타 라이브러리
- **Thumbnailator** (이미지 처리)
- **JJWT** (JWT 토큰 처리)
- **Springdoc OpenAPI** (API 문서화)
- **Lombok** (코드 간소화)

## 프로젝트 구조

```
src/main/java/com/alchera/indoor_fire/
├── config/                 # 설정 클래스
├── controller/             # API 컨트롤러
│   ├── external/          # 외부 API
│   └── internal/          # 내부 관리 API
├── database/              # 데이터베이스 관련
│   ├── entity/           # JPA 엔티티
│   ├── repository/       # 리포지토리
│   └── types/           # 열거형 타입
├── dto/                   # 데이터 전송 객체
│   ├── request/          # 요청 DTO
│   └── response/         # 응답 DTO
├── service/               # 비즈니스 로직
└── util/                  # 유틸리티 클래스
```

## 환경 설정

### 필수 설정
- PostgreSQL 데이터베이스
- Firebase 서비스 계정 키
- AWS S3 자격 증명 (선택사항)
- SMTP 서버 설정 (이메일 알림용)

### 설정 파일
- `application.properties`: 기본 설정
- `application-private.properties`: 민감한 정보 (별도 관리)

## 문서

상세 문서는 `docs/` 디렉토리에 있습니다.

- [docs/architecture.md](docs/architecture.md) — 아키텍처 개요(시스템 구성·도메인 모델·처리 흐름·설정·배포)
- [docs/api-reference.md](docs/api-reference.md) — 전체 API 레퍼런스(엔드포인트별 인증/요청/응답)
- [docs/e2e-testing.md](docs/e2e-testing.md) — 통합(E2E) 테스트 가이드
- [docs/inference-resttemplate-timeout-pool.md](docs/inference-resttemplate-timeout-pool.md) — 추론 서버 호출 RestTemplate 타임아웃·커넥션 풀 (FSIF-1451)

## API 문서

Swagger UI를 통해 실시간 API 스키마를 확인할 수 있습니다:
- URL: `http://localhost:8080/api/doc`

## 빌드 및 실행

### 개발 환경 실행
```bash
./gradlew bootRun
```

### 빌드
```bash
./gradlew build
```

### 테스트
```bash
# 전체 테스트 실행 + JaCoCo 커버리지 리포트 생성 (한 줄)
./gradlew test
```
- DB가 필요한 테스트는 Testcontainers 가 PostgreSQL 컨테이너를 자동 기동한다 (Docker 데몬 필요).
- 커버리지 리포트: `build/reports/jacoco/test/html/index.html`
- 상세 가이드는 [`TESTING.md`](./TESTING.md) 참고.

## 주요 API 엔드포인트

> 전역 context-path/prefix가 없습니다. 아래 경로가 곧 실제 호출 경로입니다. 전체 목록은 [docs/api-reference.md](docs/api-reference.md) 참고.

### 외부 API (External)
- `POST /login` - 사용자 로그인
- `GET /cameras` - 카메라 조회
- `POST /events`, `GET /events` - 이벤트 생성/조회
- `POST /devices/config` - 디바이스 설정 동기화(heartbeat)
- `POST /notification/push` 외 - 알림 관리

### 내부 API (Internal/Admin)
- `/admin/cameras` - 카메라 관리
- `/admin/cameras/file/csv` - CSV 대량 업로드
- `/admin/users` - 사용자 관리
- `/admin/clients` - 클라이언트 관리
- `/admin/report/weekly/...` - 주간 리포트
- `/admin/versions` - 디바이스 버전 관리

## CSV 대량 업로드 형식

카메라 정보를 CSV 파일로 대량 등록할 수 있습니다.

### CSV 형식
```csv
clientId,name,streamingUrl,deviceId,description
d5bd4fda-507c-4473-91ce-784beae5d397,104/옥상1,rtsp://admin:CHANGE_ME@192.0.2.83/profile2/media.smp,f1b63d0c-7ef4-48e7-8bfe-957c40709186,104/옥상1/감시/카메라
```

### 필드 설명
- `clientId`: 클라이언트 UUID (필수)
- `name`: 카메라 이름 (필수)
- `streamingUrl`: RTSP 스트리밍 URL (필수)
- `deviceId`: 디바이스 UUID (선택, 없으면 기본 디바이스 사용)
- `description`: 카메라 설명 (선택)

## 개발 참고사항

### 로깅
- 기본 로그 레벨: WARN
- SQL 로깅: ERROR (성능을 위해 비활성화)
- 애플리케이션 로그: WARN

### 보안
- JWT 기반 인증
- 관리자 권한 검증
- CORS 설정 적용

### 성능 최적화
- Connection Pool 설정 (최대 100개, 최소 10개)
- 파일 업로드 최대 크기: 10GB
- 비동기 요청 타임아웃: 10분
- 검출 영역 사전 필터링으로 불필요한 추론 API 호출 방지

## 트러블슈팅

### CSV 업로드 오류
CSV 파일 업로드 시 "invalid data" 오류가 발생하는 경우:
- 파일이 쉼표(`,`)로 구분되어 있는지 확인
- 공백으로 구분된 데이터는 쉼표 구분으로 변경 필요
- 최소 3개 필드(clientId, name, streamingUrl) 필수

### 데이터베이스 연결 오류
- PostgreSQL 서버 실행 상태 확인
- 연결 정보 및 자격 증명 확인
- 포트 5432 접근 가능 여부 확인

## 화재 검출 영역 필터링

### 개요
시스템은 검출된 화재/연기 영역의 크기를 자동으로 검증하여 노이즈나 매우 작은 불꽃 등의 오탐을 방지합니다.

### 동작 방식
1. **영역 크기 계산**: 모든 화재/연기 검출 영역의 면적을 합산
2. **비율 계산**: 합산된 면적을 전체 이미지 면적으로 나누어 비율 계산
3. **임계값 비교**: 계산된 비율이 1% 미만인 경우 처리
   - 추론 API 호출 생략 (리소스 절약)
   - 이벤트 생성 중단
   - 추론 로그는 기록 (분석용)
   - 클라이언트에게 카메라 정보만 포함된 응답 반환

### 예시
- 이미지 크기: 1920×1080 (2,073,600 픽셀)
- 검출 영역 1: 50×40 = 2,000 픽셀
- 검출 영역 2: 60×30 = 1,800 픽셀  
- 검출 영역 3: 70×50 = 3,500 픽셀
- **합계**: 7,300 픽셀 (0.35%)
- **결과**: 1% 미만이므로 추론 건너뜀

### 이점
- 불필요한 추론 API 호출 감소
- 시스템 리소스 절약
- 오탐 감소로 정확도 향상
- 응답 시간 단축

## 모니터링

### Slack 연동
- 시스템 알림을 Slack 채널로 전송
- Webhook URL 설정을 통한 실시간 모니터링

### Health Check
- Spring Boot Actuator를 통한 헬스 체크 (설정 시)

---

**개발팀**: Alchera  
**최종 업데이트**: 2026-06-23