#!/usr/bin/env bash
# 운영용 .env를 만든다. 비밀번호는 bcrypt 해시로, DB 비밀번호와 remember-me 키는 임의로 만든다.
# 사용: scripts/init-env.sh <아이디> <비밀번호> [도메인]
#   도메인을 비우면 집 PC 모드(localhost)로 만든다.
set -euo pipefail
cd "$(dirname "$0")/.."

if [ $# -lt 2 ]; then
	echo "사용: scripts/init-env.sh <아이디> <비밀번호> [도메인]" >&2
	exit 1
fi
if [ -f .env ] && [ "${FORCE:-}" != "1" ]; then
	echo ".env가 이미 있어요. 덮어쓰려면 FORCE=1을 붙여 다시 실행하세요." >&2
	exit 1
fi

username=$1
password=$2
domain=${3:-localhost}
if [ ${#password} -lt 8 ]; then
	echo "비밀번호는 8자 이상으로 해 주세요." >&2
	exit 1
fi

random_hex() { docker run --rm postgres:16 sh -c "head -c $1 /dev/urandom | od -An -tx1 | tr -d ' \n'"; }
hash=$(docker run --rm httpd:2 htpasswd -nbBC 10 "" "$password" | tr -d ':\n')

umask 077
cat > .env <<EOF
DOMAIN=$domain
DB_USER=godlog
DB_PASSWORD=$(random_hex 16)
APP_USERNAME=$username
APP_PASSWORD='{bcrypt}$hash'
REMEMBER_ME_KEY=$(random_hex 32)
EOF
echo ".env를 만들었어요(도메인: $domain). 이 파일은 git에 올라가지 않아요."
