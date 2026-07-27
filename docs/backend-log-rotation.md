# backend 컨테이너 로그 로테이션 (json-file)

> FSIF-1455 — 2026-06-23 wedge 장애 포스트모템 잔여 권고 ⑥(FSIF-1409 권고 5)의 이행.
> 장애 시 로그 폭주로 인한 디스크 고갈 2차 사고를 방지한다.

## 배경 (왜)

6/23 완전정지 구간에서 backend 컨테이너 로그가 **초당 약 425줄**, **26시간에 600MB+** 로 누적됐다.
Docker 기본 `json-file` 드라이버는 로테이션이 없어 로그가 무한정 쌓이므로, 장애가 길어지면
컨테이너 로그만으로 호스트 디스크가 고갈돼 **장애 위에 디스크 고갈이라는 2차 사고**가 겹칠 수 있다.
로그 로테이션은 이 2차 사고를 원천 차단한다.

## 적용 방침

- **반영 위치:** 실제 반영은 각 서버의 프로덕션 compose 에서 직접 수행한다.
  프로덕션 compose 는 각 노드의 `/home/ec2-user/work/indoor-fire/` 에 위치하며 이 repo 에는 포함되지 않는다.
  따라서 이 저장소에는 **권장값과 절차만 문서로 기록**한다(코드/로컬 compose 변경 없음).
- **대상 노드:** 프로덕션 **3노드** 전부(deploy-prod.yaml 의 `PROD_SERVER_HOST_1/2/3`).
- **대상 컨테이너:** backend(`springapp`, `indoor-fire-backend`) **한정**.
  frontend(`firescout-3.0-frontend`) 로그 로테이션은 이 카드 범위에서 **보류**한다.

## 권장값

| 항목 | 값 | 근거 |
|------|-----|------|
| `driver` | `json-file` | 현행 기본 드라이버 유지(수집 파이프라인 변경 없음) |
| `max-size` | `100m` | 파일 1개당 100MB 에서 회전 |
| `max-file` | `10` | 최대 10개 보관 → **컨테이너당 로그 상한 약 1GB** |

6/23 관측(26시간 600MB+)을 기준으로, 100MB × 10 = 약 1GB 면 정상 운영 로그는 넉넉히 보존하면서
장애 시 폭주해도 디스크 점유를 컨테이너당 1GB 로 상한한다. 상한 초과분은 가장 오래된 파일부터 자동 삭제된다.

## 적용 방법 (프로덕션 compose)

각 노드의 프로덕션 compose 에서 `springapp` 서비스에 `logging` 블록을 추가한다.

```yaml
services:
  springapp:
    image: indoor-fire-backend:latest
    container_name: indoor-fire-backend
    # ... 기존 설정 유지 ...
    logging:
      driver: json-file
      options:
        max-size: "100m"
        max-file: "10"
```

> `frontapp` 등 다른 서비스에는 이번 범위에서 추가하지 않는다.

## 적용 절차

로그 옵션 변경은 컨테이너 재생성이 필요하므로(실행 중 컨테이너에 소급 적용되지 않음),
**야간/점검 시간대**에 노드별로 순차 적용한다.

```bash
cd /home/ec2-user/work/indoor-fire
# 1) compose 파일에 위 logging 블록 반영 후
docker compose up -d springapp   # springapp 재생성(로그 옵션 반영)
```

## 동작 확인 (완료 기준)

1. 재생성된 컨테이너에 로그 옵션이 실제로 반영됐는지 확인:

   ```bash
   docker inspect -f '{{.HostConfig.LogConfig}}' indoor-fire-backend
   # 기대 출력: {json-file map[max-file:10 max-size:100m]}
   ```

2. 로그 파일이 상한(100MB)에서 회전하고 최대 10개까지만 유지되는지 확인:

   ```bash
   sudo ls -lh /var/lib/docker/containers/$(docker inspect -f '{{.Id}}' indoor-fire-backend)/*.log*
   # 회전 파일: <id>-json.log, <id>-json.log.1 ... 최대 .9 까지
   ```

3. 3노드 모두에서 위 1·2 를 확인하면 완료.

## 범위 밖 (후속)

- frontend(`firescout-3.0-frontend`) 컨테이너 로그 로테이션 — 별도 판단/카드로 분리(보류).
- 애플리케이션 레벨 로그 볼륨(access log·GC log 등)은 별도 로테이션 정책으로 관리(본 문서 범위 아님).
