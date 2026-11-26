#!/usr/bin/env bash
# 최신 백업을 빈 Postgres에 복원하고, 운영 DB와 테이블별 행 수가 같은지 확인한다.
# 저장소 루트에서 실행: infra/backup/restore-rehearsal.sh
set -euo pipefail
export MSYS_NO_PATHCONV=1 # Windows Git Bash에서 /backups 경로가 바뀌지 않게
cd "$(dirname "$0")/../.."
set -a; . ./.env; set +a
latest=$(ls -t backups/godlog-*.dump | head -1)
echo "복원할 백업: $latest"

docker rm -f godlog-restore >/dev/null 2>&1 || true
docker run -d --name godlog-restore -e POSTGRES_PASSWORD=rehearsal -e POSTGRES_DB=godlog \
	-v "$(pwd)/backups:/backups:ro" postgres:16 >/dev/null
trap 'docker rm -f godlog-restore >/dev/null' EXIT
# postgres 이미지는 초기화 후 한 번 재시작한다. "ready" 로그가 두 번 나온 뒤에 복원한다.
until [ "$(docker logs godlog-restore 2>&1 | grep -c 'ready to accept connections')" -ge 2 ]; do sleep 1; done
docker exec godlog-restore pg_restore -U postgres -d godlog --no-owner "/backups/$(basename "$latest")"

query="SELECT string_agg(t || '=' || n, ' ' ORDER BY t) FROM (
  SELECT 'goal' t, count(*) n FROM goal UNION ALL SELECT 'task', count(*) FROM task
  UNION ALL SELECT 'log', count(*) FROM log UNION ALL SELECT 'check_in', count(*) FROM check_in
  UNION ALL SELECT 'problem', count(*) FROM problem UNION ALL SELECT 'attempt', count(*) FROM attempt
  UNION ALL SELECT 'cs_question', count(*) FROM cs_question UNION ALL SELECT 'cs_review', count(*) FROM cs_review) x"
restored=$(docker exec godlog-restore psql -U postgres -d godlog -tAc "$query")
live=$(docker compose -f infra/docker-compose.yml --env-file .env exec -T db psql -U "$DB_USER" -d godlog -tAc "$query")
echo "운영: $live"
echo "복원: $restored"
if [ "$restored" = "$live" ]; then echo "복구 리허설 성공"; else echo "복구 리허설 실패: 행 수가 다름"; exit 1; fi
