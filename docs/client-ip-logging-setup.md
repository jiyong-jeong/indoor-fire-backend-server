# Client IP 로깅 활성화 가이드 (FSIF-1413)

장애 재발 시 **진원지(client IP)를 즉시 확정**하기 위한 로깅 활성화 가이드다.
2026-06-23 indoor-fire-backend 이중화 노드(prod_1 `192.0.2.19`, prod_2 `192.0.2.200`)
동시 장애 당시 VPC Flow Log·ALB access log 이 모두 비활성이라 진원 규명이 지연된 사고에 대한 재발 대비다.

작업을 **백엔드 처리 범위**와 **인프라 처리 범위**로 나눈다.

> **⚠️ 진원지 확정 기준 (반드시 숙지)**
> 앱 access log 에서 진원지(client IP)는 **`X-Forwarded-For` 컬럼의 최초(left-most) IP** 를 기준으로 판단한다.
> `%a` 필드는 프록시 토폴로지(다중 홉·내부 LB 등)에 따라 **내부 프록시 IP 로 기록될 수 있으므로** 진원지 판단에
> 단독으로 사용하지 않는다. 앱 API 히스토리(`client_ip`)는 `LoggerUtil.resolveClientIp()` 가 이미 XFF 최초 IP 로
> 확정하므로 신뢰 가능하다. (근거: 2026-07-01 rc3 QA 검증 — XFF 컬럼에는 실제 client IP `1.209.169.154` 가
> 정상 기록되었으나 `%a` 에는 내부 프록시 `192.0.2.232` 가 기록됨.)

---

## 1. 백엔드 처리 범위 (이 PR 에 포함, 완료)

이 repo 에는 IaC 가 없고 VPC/ALB 설정은 repo 밖(AWS 콘솔/별도 인프라)이므로, 백엔드에서는
**앱 레벨에서 진원지 확정에 직접 기여하는 부분**을 처리했다.

| 변경 | 파일 | 내용 |
|---|---|---|
| 프록시 헤더 신뢰 | `application.properties` | `server.forward-headers-strategy=native` — Tomcat `RemoteIpValve` 가 `X-Forwarded-For` 를 처리해 `getRemoteAddr()` 가 client IP 를 반영. 단, 다중 프록시 홉 환경에서는 `%a` 가 내부 프록시 IP 로 남을 수 있어 진원지 확정은 XFF 컬럼 기준(위 경고 참조) |
| Tomcat access log | `application.properties` | `server.tomcat.accesslog.*` 활성화 — 요청 단위로 client IP·상태코드(502/504 등)·X-Forwarded-For 기록 |
| API 히스토리 client IP | `LoggerUtil.resolveClientIp()` | 기존 `request.getRemoteHost()`(ALB IP 기록) → `X-Forwarded-For` 최초(left-most) IP 우선, 없으면 remote addr 폴백 |

### access log 패턴

```
%t %a "%r" %s %b %D "%{X-Forwarded-For}i" "%{User-Agent}i"
```

- `%{X-Forwarded-For}i` : 원본 헤더 — **진원지(client IP) 확정의 기준 컬럼**(최초 IP)
- `%a` : `RemoteIpValve` 처리 후의 remote addr — **참고용**. 다중 프록시 홉 환경에서는 내부 프록시 IP 로 기록될 수 있으므로 진원지 판단에 단독 사용하지 않는다
- `%s` : HTTP 상태코드 (502/504 추적)
- `%D` : 처리 시간(ms)

기본 출력 위치는 `logs/access_log.*.log` 다. 컨테이너/EC2 배포 환경에 맞춰 수집 파이프라인
(예: CloudWatch agent, Loki promtail)에서 해당 경로를 tailing 하도록 구성한다.

> 주의: `forward-headers-strategy=native` 는 신뢰된 내부 프록시(사설 IP 대역 10/172.16-31/192.168)에서
> 온 `X-Forwarded-For` 만 신뢰한다. ALB 는 VPC 내부(사설 IP)이므로 기본 `internalProxies` 에 포함된다.
> 외부에서 직접 헤더를 위조해도 ALB 가 재작성하므로 XFF 최초 IP 는 신뢰 가능하다.
>
> **`%a` 가 내부 프록시 IP 로 남는 이유**: ALB 외에 내부 LB/프록시가 한 단계 더 있는 토폴로지에서는
> `RemoteIpValve` 가 XFF 체인을 되짚어도 remote addr 가 내부 프록시(예: `192.0.2.232`)에서 멈출 수 있다.
> 이때도 원본 `%{X-Forwarded-For}i` 컬럼에는 실제 client IP 가 그대로 남으므로 진원지 확정에는 지장이 없다.
> (2026-07-01 rc3 QA 에서 실측 확인.) 운영자는 진원지 판단 시 항상 XFF 컬럼을 기준으로 본다.

---

## 2. 인프라 처리 범위 (콘솔/IaC, 백엔드 범위 밖 — 가이드)

아래는 AWS 콘솔 또는 별도 인프라 repo(IaC)에서 수행해야 한다. 담당자 답변 기준:
**Flow Log 캡처 범위 = All**, 알람 구성은 본 티켓 범위 외, 저장 위치/보존 기간 등 미지정 항목은 아래 권장값을 따른다.

### 2-1. VPC Flow Log 활성화 (캡처 범위: All)

대상: indoor-fire-backend 가 속한 prod VPC (필요 시 QA/dev 동일 적용).

**콘솔**
1. VPC 콘솔 → 대상 VPC 선택 → **Flow logs** 탭 → *Create flow log*
2. Filter: **All** (Accept/Reject 모두 — 진원지 규명 목적)
3. Maximum aggregation interval: **1 minute** (사고 시 해상도 우선)
4. Destination: **Send to an S3 bucket**
5. S3 ARN: `arn:aws:s3:::s3-an2-prd-fs3-logs/vpc-flow-log/` *(신규 로그 전용 버킷/prefix 권장)*
6. Log record format: AWS default (srcaddr/dstaddr/srcport/dstport/action 포함)

**Terraform 예시**
```hcl
resource "aws_flow_log" "prod_vpc" {
  vpc_id               = aws_vpc.prod.id
  traffic_type         = "ALL"
  max_aggregation_interval = 60
  log_destination_type = "s3"
  log_destination      = "${aws_s3_bucket.logs.arn}/vpc-flow-log/"
}
```

### 2-2. ALB access log 활성화

대상: 장애가 발생한 indoor-fire-backend ALB (이름/ARN 은 인프라 담당 확인).

**콘솔**
1. EC2 콘솔 → Load Balancers → 대상 ALB 선택 → **Attributes** → *Edit*
2. **Access logs** 활성화
3. S3 location: `s3-an2-prd-fs3-logs` / prefix `alb-access-log`
4. ALB 가 해당 버킷에 쓸 수 있도록 S3 bucket policy 에 ELB 로그 전송 권한(리전별 ELB account 또는 `logdelivery.elasticloadbalancing.amazonaws.com`) 부여

**Terraform 예시**
```hcl
resource "aws_lb" "indoor_fire" {
  # ...
  access_logs {
    bucket  = aws_s3_bucket.logs.id
    prefix  = "alb-access-log"
    enabled = true
  }
}
```

ALB access log 는 기본 포맷으로 `client:port`·`elb_status_code`·`target_status_code`·`request` 를
포함하므로 502/504 추적과 진원지 IP 확정에 충분하다(추가 필드 불필요).

### 2-3. 로그 저장/보존 정책 (권장값 — 미지정 항목)

- 저장: 신규 전용 버킷 또는 `s3-an2-prd-fs3-logs` (prefix 분리: `vpc-flow-log/`, `alb-access-log/`)
- 보존: S3 라이프사이클 — 30일 후 Glacier(Flexible Retrieval) 이관, 90일 후 만료(재발 대비 + 비용 균형)
- 위 값은 합의 후 조정한다.

---

## 3. 재발 시 진원지 확정 절차

1. **ALB access log** 에서 사고 시각대의 502/504 응답 행 → `client:port` 로 진원지 IP 1차 확정
2. **VPC Flow Log** 에서 동일 시각 해당 IP 의 연결(srcaddr/dstaddr/srcport/dstport, ACCEPT/REJECT) 교차검증
3. **앱 API 히스토리/access log** 로 어떤 엔드포인트가 깔때기를 막았는지 확인 —
   진원지 IP 는 access log 의 **`X-Forwarded-For` 컬럼(최초 IP)** 및 API 히스토리 `client_ip`(둘 다 XFF 최초 IP 기준) 로 판단하고,
   `%a` 는 참고용으로만 본다(내부 프록시 IP 일 수 있음)

---

## 4. 완료 체크 매핑 (티켓 완료 조건)

| 완료 조건 | 처리 |
|---|---|
| VPC Flow Log 활성화·수집 | 인프라 가이드(2-1) 제공 — 콘솔/IaC 적용 필요 |
| ALB access log 활성화·수집 | 인프라 가이드(2-2) 제공 — 콘솔/IaC 적용 필요 |
| 연결/요청별 client IP 조회·확정 | 백엔드(앱 access log·API 히스토리) + 인프라 로그 교차검증(3장) |
| 백엔드 범위 외 활성화 가이드 | 본 문서 2장 |
| 저장 위치·보존 기간 | 권장값(2-3) 제시, 합의 후 확정 |
</content>
</invoke>
