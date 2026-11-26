#!/usr/bin/env bash
# 실행 중인 서버에 실제 HTTP로 핵심 흐름을 확인한다.
# 사용: scripts/smoke.sh [base-url] [username] [password]
# 기본값은 로컬 개발 서버(vite 프록시 경유)와 dev/dev.
set -u
BASE=${1:-http://localhost:5173}
USER_NAME=${2:-dev}
PASS=${3:-dev}
JAR=$(mktemp)
trap 'rm -f "$JAR"' EXIT
fail=0

check() { # 이름, 기대 코드, 실제 코드
  if [ "$2" = "$3" ]; then echo "ok   $1"; else echo "FAIL $1 (expected $2, got $3)"; fail=1; fi
}
xsrf() { awk '$6=="XSRF-TOKEN"{print $7}' "$JAR" | tail -1; }
call() { # method path [json] -> 상태 코드, 본문은 /tmp 파일
  local method=$1 path=$2 body=${3:-}
  [ -z "$(xsrf)" ] && curl -s -o /dev/null -b "$JAR" -c "$JAR" "$BASE/api/auth/me"
  curl -s -o "$JAR.body" -w '%{http_code}' -b "$JAR" -c "$JAR" -X "$method" \
    -H "X-XSRF-TOKEN: $(xsrf)" -H 'Content-Type: application/json' ${body:+-d "$body"} "$BASE$path"
}

check "미인증 401" 401 "$(curl -s -o /dev/null -w '%{http_code}' -b "$JAR" -c "$JAR" "$BASE/api/auth/me")"
check "CSRF 쿠키 발급" 1 "$([ -n "$(xsrf)" ] && echo 1 || echo 0)"
check "로그인" 204 "$(curl -s -o /dev/null -w '%{http_code}' -b "$JAR" -c "$JAR" -H "X-XSRF-TOKEN: $(xsrf)" \
  --data-urlencode "username=$USER_NAME" --data-urlencode "password=$PASS" -d 'remember-me=on' "$BASE/api/auth/login")"
check "remember-me 쿠키" 1 "$(grep -c 'remember-me' "$JAR" | awk '{print ($1>0)}')"
check "오늘 화면" 200 "$(call GET /api/today)"
TODAY=$(sed -E 's/.*"logicalToday":"([0-9-]+)".*/\1/' "$JAR.body")
WEEK=$(sed -E 's/.*"weekStart":"([0-9-]+)".*/\1/' "$JAR.body")
CID=$(cat /proc/sys/kernel/random/uuid 2>/dev/null || powershell -NoProfile -Command '[guid]::NewGuid().ToString()' | tr -d '\r')
check "한 줄 기록" 201 "$(call POST /api/logs "{\"clientId\":\"$CID\",\"date\":\"$TODAY\",\"text\":\"smoke\"}")"
LOG_ID=$(sed -E 's/.*"id":([0-9]+).*/\1/' "$JAR.body")
check "재전송은 중복 없음" 200 "$(call POST /api/logs "{\"clientId\":\"$CID\",\"date\":\"$TODAY\",\"text\":\"smoke\"}")"
check "기록 삭제" 204 "$(call DELETE "/api/logs/$LOG_ID")"
check "이번 주" 200 "$(call GET "/api/weeks/$WEEK")"
check "SPA 새로고침(/week)" 200 "$(curl -s -o /dev/null -w '%{http_code}' "$BASE/week")"
exit $fail
