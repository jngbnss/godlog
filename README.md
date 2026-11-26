# godlog

갓생 기록 앱. 매일 30초 안에 컨디션, 할 일, 한 줄 기록을 남기고 한 주 진행 상황을 본다.
운동, 알고리즘(백준), CS 면접 질문 복습을 한곳에서 관리하는 1인용 웹앱.

- **오늘**: 컨디션, 할 일 체크, 한 줄 기록(목표별 분/개), 지난 날짜 소급 입력, 복습 예정
- **이번 주**: 목표별 진행률(기록 기준, 기록 없음 구분), 주간 할 일, 잡무 D-day, 밀린 할 일 이월/정리, 목표 관리
- **기록실**: 백준 시도 기록과 태그별 결과, CS 질문 트리와 복습(간격 자동 계산)

스택: Spring Boot 4 (Java 21) · PostgreSQL 16 · React 19 + Vite + Tailwind · Docker Compose + Caddy

## 로컬 실행

```bash
docker compose -f infra/docker-compose.dev.yml up -d   # Postgres (localhost:5433)
cd backend && ./gradlew bootRun                        # API :8080 (로그인 dev / dev)
cd frontend && npm i && npm run dev                    # 화면 http://localhost:5173
```

## 테스트

```bash
scripts/test-backend.sh            # 백엔드 53개 (Testcontainers, Docker 필요)
cd frontend && npm test            # 프론트 7개
scripts/smoke.sh                   # 실행 중인 서버에 실제 HTTP로 핵심 흐름 10개
```

## 매일 쓰기 (집 PC에 띄우기)

```bash
scripts/init-env.sh <아이디> '<비밀번호>'
docker compose -f infra/docker-compose.yml --env-file .env up -d --build   # http://localhost:8080
```
폰에서 쓰기(Tailscale), 클라우드 서버, 백업 복사, 다른 서버로 옮기기는 [배포 가이드](docs/deploy.md)를 본다.

## 문서
- [배포 가이드](docs/deploy.md)
- [설계와 엔지니어링 리뷰](docs/design.md)
- [구현 명세: ERD, API, 화면](docs/spec.md)
- [착수 가이드](docs/kickoff.md)
- [v2 후보](TODOS.md)
