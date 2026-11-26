#!/usr/bin/env bash
# 백엔드 테스트를 돌리고 요약만 보여준다.
cd "$(dirname "$0")/../backend" || exit 1
./gradlew test --console=plain -q > build-test.log 2>&1
rc=$?
grep -E "error:|warning: \[|FAILED|BUILD" build-test.log | head -40
grep -h -o 'testsuite name="[^"]*" tests="[0-9]*" skipped="[0-9]*" failures="[0-9]*" errors="[0-9]*"' build/test-results/test/*.xml 2>/dev/null
exit $rc
