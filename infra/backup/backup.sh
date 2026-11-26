#!/bin/sh
# 매일 03:30(KST)에 pg_dump를 만들고 7일치만 남긴다. 성공하면 last_backup.txt에 시각을 쓴다.
# 사용: backup.sh        (상주하며 매일 실행)
#       backup.sh once   (지금 한 번)
set -eu

run() {
	ts=$(date -u +%Y%m%dT%H%M%SZ)
	file="/backups/godlog-$ts.dump"
	pg_dump -Fc -f "$file.tmp"
	mv "$file.tmp" "$file"
	date -u +%Y-%m-%dT%H:%M:%SZ > /backups/last_backup.txt
	find /backups -name 'godlog-*.dump' -mtime +7 -delete
	echo "backup ok: $file"
}

if [ "${1:-}" = "once" ]; then
	run
	exit 0
fi

while :; do
	now=$(date +%s)
	target=$(TZ=Asia/Seoul date -d 'today 03:30' +%s)
	[ "$target" -le "$now" ] && target=$(TZ=Asia/Seoul date -d 'tomorrow 03:30' +%s)
	sleep $((target - now))
	run || echo "backup FAILED at $(date -u)" >&2
done
