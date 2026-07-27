#!/usr/bin/env bash
# =============================================================================
# FSIF-1483 inference_log 락 경합 모니터
# -----------------------------------------------------------------------------
# 목적: 운영에서 webhook 유실을 유발하는 "inference_log UPDATE 스톨"의 실제
#       락 주체(blocker)를 포착한다. 순수 SELECT(pg_stat_activity/pg_locks) 만
#       사용하며 어떤 데이터도 변경하지 않는다. (PROD 안전)
#
# 실행: backend 호스트(예: prod 노드 1대)에서
#         bash scripts/lock-monitor.sh            # 포그라운드
#         nohup bash scripts/lock-monitor.sh &    # 데모 기간 백그라운드
#       접속정보는 indoor-fire-backend 컨테이너의 SPRING_DATASOURCE_* 에서 읽는다.
#       (락은 공유 RDS 에 걸리므로 prod 1대에서만 돌려도 DB 전역을 감시한다.)
#
# 보안(FSIF-1483 리뷰 반영):
#   - DB 비밀번호를 `-e PGPASSWORD` 로 넘기지 않는다(ps/`docker inspect` 평문 노출 방지).
#     mode 600 .pgpass 임시파일을 만들어 컨테이너에 read-only 마운트하고 PGPASSFILE 로 참조한다.
#   - 컨테이너명은 매 실행 랜덤화(동시 실행/잔여 컨테이너 충돌 방지).
#   - 접속정보가 비면 즉시 종료(무한 폴링 방지).
#
# 환경변수(선택): CONTAINER(기본 indoor-fire-backend) / INTERVAL(기본 2s) /
#   OUT(기본 ~/fsif1483-lock-monitor.log) / PGIMG(기본 postgres:16-alpine) /
#   SUSPECT_EVERY(기본 15 → 약 30s)
#
# 종료: Ctrl-C (트랩이 컨테이너·임시파일 정리)
# =============================================================================
set -uo pipefail

CN="${CONTAINER:-indoor-fire-backend}"
INTERVAL="${INTERVAL:-2}"
OUT="${OUT:-$HOME/fsif1483-lock-monitor.log}"
PGIMG="${PGIMG:-postgres:16-alpine}"
SUSPECT_EVERY="${SUSPECT_EVERY:-15}"
MON_NAME="fsif1483-mon-$$-${RANDOM}"
PGPASS_TMP="$(mktemp "${TMPDIR:-/tmp}/fsif1483-pgpass.XXXXXX")"

die() { echo "[fsif1483-mon][ERROR] $*" >&2; exit 1; }
cleanup() { sudo docker rm -f "$MON_NAME" >/dev/null 2>&1 || true; rm -f "$PGPASS_TMP" 2>/dev/null || true; }
trap cleanup EXIT INT TERM

command -v sudo >/dev/null 2>&1 || die "sudo 필요"
sudo docker inspect "$CN" >/dev/null 2>&1 || die "컨테이너 '$CN' 없음 (CONTAINER 로 지정)"

# --- 접속정보 도출 (컨테이너 env) + 검증 -----------------------------------
url=$(sudo docker exec "$CN" printenv SPRING_DATASOURCE_URL 2>/dev/null || true)
HOST=$(printf '%s' "$url" | sed -nE 's#jdbc:postgresql://([^/:]+).*#\1#p')
PORT=$(printf '%s' "$url" | sed -nE 's#.*://[^/:]+:([0-9]+)/.*#\1#p'); PORT="${PORT:-5432}"
DB=$(printf   '%s' "$url" | sed -nE 's#.*/([^/?]+)(\?.*)?$#\1#p')
DBUSER=$(sudo docker exec "$CN" printenv SPRING_DATASOURCE_USERNAME 2>/dev/null || true)
DBPW=$(sudo docker exec "$CN" printenv SPRING_DATASOURCE_PASSWORD 2>/dev/null || true)
[ -n "$HOST" ] && [ -n "$DB" ] && [ -n "$DBUSER" ] && [ -n "$DBPW" ] \
  || die "접속정보 도출 실패 (host=$HOST db=$DB user=$DBUSER pw=$([ -n "$DBPW" ] && echo set || echo empty))"

# --- 비밀번호는 mode 600 .pgpass 파일로만 전달(env/args 노출 없음) ----------
umask 077
printf '%s:%s:%s:%s:%s\n' "$HOST" "$PORT" "$DB" "$DBUSER" "$DBPW" > "$PGPASS_TMP"
chmod 600 "$PGPASS_TMP"

sudo docker pull -q "$PGIMG" >/dev/null 2>&1 || true

# --- 감시 쿼리 1: 락 대기 트리 (inference_log 관련만) ------------------------
read -r -d '' Q_BLOCK <<'SQL'
SELECT
  to_char(now(),'HH24:MI:SS')
  ||' | BLOCKED pid='||blocked.pid
  ||' waited='||round(extract(epoch from now()-blocked.query_start)::numeric,1)||'s'
  ||' ['||blocked.wait_event_type||'/'||coalesce(blocked.wait_event,'')||']'
  ||' q='||left(regexp_replace(blocked.query,'\s+',' ','g'),90)
  ||E'\n         <<BLOCKER pid='||blocking.pid
  ||' state='||coalesce(blocking.state,'?')
  ||' xact_age='||round(extract(epoch from now()-coalesce(blocking.xact_start,now()))::numeric,1)||'s'
  ||' app='||coalesce(nullif(blocking.application_name,''),'-')
  ||' usr='||coalesce(blocking.usename,'-')
  ||' client='||coalesce(host(blocking.client_addr),'local')
  ||' last_q='||left(regexp_replace(coalesce(blocking.query,'<null>'),'\s+',' ','g'),90)
FROM pg_stat_activity blocked
JOIN LATERAL unnest(pg_blocking_pids(blocked.pid)) AS b(pid) ON true
JOIN pg_stat_activity blocking ON blocking.pid = b.pid
WHERE blocked.wait_event_type = 'Lock'
  AND (blocked.query ILIKE '%inference_log%' OR blocking.query ILIKE '%inference_log%');
SQL

# --- 감시 쿼리 2: 잠재 락 보유자 (idle-in-tx >10s, 롱쿼리 >5s) ---------------
read -r -d '' Q_SUSPECT <<'SQL'
SELECT '   ~suspect pid='||pid
  ||' state='||coalesce(state,'?')
  ||' xact_age='||round(extract(epoch from now()-coalesce(xact_start,now()))::numeric,1)||'s'
  ||' app='||coalesce(nullif(application_name,''),'-')
  ||' client='||coalesce(host(client_addr),'local')
  ||' q='||left(regexp_replace(coalesce(query,''),'\s+',' ','g'),80)
FROM pg_stat_activity
WHERE datname=current_database() AND pid<>pg_backend_pid()
  AND ((state='idle in transaction' AND now()-xact_start > interval '10 seconds')
    OR (state='active' AND now()-query_start > interval '5 seconds'));
SQL

echo "[start $(date -u +%FT%TZ)] host=$HOST:$PORT db=$DB interval=${INTERVAL}s out=$OUT container=$MON_NAME" | tee -a "$OUT"

# --- 폴링 루프: 단일 컨테이너 내부에서 실행. 비밀번호는 PGPASSFILE(600) 로만 전달 ----
sudo docker run --rm --name "$MON_NAME" \
  -v "$PGPASS_TMP":/tmp/.pgpass:ro -e PGPASSFILE=/tmp/.pgpass \
  -e PGHOST="$HOST" -e PGPORT="$PORT" -e PGUSER="$DBUSER" -e PGDATABASE="$DB" \
  -e Q_BLOCK="$Q_BLOCK" -e Q_SUSPECT="$Q_SUSPECT" \
  -e INTERVAL="$INTERVAL" -e SUSPECT_EVERY="$SUSPECT_EVERY" \
  "$PGIMG" sh -c '
    i=0
    while true; do
      i=$((i+1))
      R=$(psql -tAX -c "$Q_BLOCK" 2>&1)
      [ -n "$R" ] && printf "%s\n" "$R"
      if [ $((i % SUSPECT_EVERY)) -eq 0 ]; then
        S=$(psql -tAX -c "$Q_SUSPECT" 2>&1)
        [ -n "$S" ] && printf "%s\n" "$S"
      fi
      sleep "$INTERVAL"
    done
  ' >> "$OUT" 2>&1
