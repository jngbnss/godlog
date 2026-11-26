# Godlog 착수 가이드

> 구현 완료(2026-11-26). 실제 구현과 다른 점: Spring Boot 4.2, 로컬 DB 포트 5433, OpenAPI 타입 생성은 컷 순서 4번에 따라 수동 타입(`frontend/src/api/types.ts`)으로 대체, 스키마는 `backend/src/main/resources/db/migration/`. 실행 방법은 README를 본다.

이 문서대로 진행하면 바로 구현을 시작할 수 있다. 규칙과 API는 `docs/spec.md`, 스키마는 `backend/src/main/resources/db/migration/V1__init.sql`을 본다.

## 0. 준비물
| 도구 | 버전 | 확인 명령 |
|---|---|---|
| JDK | 21 (LTS) | `java -version` |
| Node.js | 22 LTS | `node -v` (현재 PC: v24.18.0도 동작) |
| Docker Desktop | 최신 | `docker compose version` |
| Git | 최신 | `git --version` (현재 PC: 2.54) |

버전은 착수할 때 start.spring.io의 기본 안정 버전을 쓴다(Spring Boot 3.x, Gradle Kotlin DSL).

## 1. 폴더 구조
```
C:\godlife
├─ docs/                     설계 문서 (이 폴더)
├─ backend/                  Spring Boot (Gradle)
│  └─ src/main/java/dev/godlog/
│     ├─ common/   LogicalDate, ReviewSchedule, ApiExceptionHandler, ErrorCode
│     ├─ today/    CheckIn, Log, TodayController, TodayService
│     ├─ week/     Goal, Task, WeekController, TaskController, GoalController, WeekService, CarryService
│     ├─ records/  Problem, ProblemTag, Attempt, CsQuestion, CsReview, controllers/services
│     ├─ auth/     SecurityConfig, AuthController
│     └─ system/   BackupStatusReader
├─ frontend/                 React + TS + Vite
│  └─ src/ api/(생성 타입 + fetch 래퍼), pages/{Today,Week,Records,Login}, components/, lib/draft.ts
├─ infra/
│  ├─ docker-compose.dev.yml   로컬: postgres만
│  ├─ docker-compose.yml       VM: app + postgres + caddy + backup
│  ├─ Caddyfile
│  └─ backup/backup.sh
├─ .env.example
└─ TODOS.md
```
패키지 이름 `dev.godlog`는 예시다. 원하는 이름으로 바꿔도 된다.

## 2. 백엔드 의존성
- Spring Web, Spring Data JPA, Validation, Security, Flyway, PostgreSQL Driver
- springdoc-openapi-starter-webmvc-ui
- 테스트: spring-boot-starter-test, Testcontainers (postgresql, junit-jupiter)

`application.yml` 핵심:
```yaml
spring:
  jpa:
    open-in-view: false
    hibernate.ddl-auto: validate      # 스키마는 Flyway만 바꾼다
  jackson.time-zone: UTC
app:
  zone: Asia/Seoul
  day-cutoff-hour: 4
```
`Clock`은 `@Bean Clock clock() { return Clock.systemUTC(); }`로 등록하고, 테스트에서는 `Clock.fixed`로 바꿔 끼운다.

## 3. 프론트엔드
- `npm create vite@latest frontend -- --template react-ts`
- 라우팅: react-router
- 서버 상태 관리: TanStack Query
- 스타일: Tailwind CSS
- 타입 생성: `npx openapi-typescript http://localhost:8080/v3/api-docs -o src/api/schema.d.ts`
- 개발 프록시: `vite.config.ts`에서 `/api` → `http://localhost:8080`

## 4. 로컬 실행
```bash
# 1) DB
docker compose -f infra/docker-compose.dev.yml up -d      # postgres:16, 5432, db=godlog
# 2) 백엔드
cd backend && ./gradlew bootRun                          # :8080, Flyway V1 자동 적용
# 3) 프론트
cd frontend && npm i && npm run dev                      # :5173
```
로컬에서는 `APP_USERNAME`, `APP_PASSWORD_BCRYPT` 기본값을 `.env`에 둔다. 비밀번호 해시는 `htpasswd -bnBC 10 "" 비번 | tr -d ':\n'` 등으로 만든다.

## 5. 시드 데이터 (V2__seed.sql)
마스터 프롬프트의 최우선/권장 영역을 목표로 넣는다. 수치는 시작값이고, 앱에서 언제든 바꿀 수 있다.

| area | tier | title | metric | weekly_target |
|---|---|---|---|---|
| HEALTH | PRIMARY | 유산소 | MINUTES | 150 |
| HEALTH | PRIMARY | 웨이트 | COUNT | 4 |
| HEALTH | PRIMARY | 식단 기록 | DAYS | 5 |
| PORTFOLIO | PRIMARY | 포트폴리오 작업 | MINUTES | 600 |
| ALGORITHM | PRIMARY | 백준 풀이 | COUNT | 10 |
| CS | PRIMARY | CS 학습 | MINUTES | 300 |
| JOB | PRIMARY | 취업 준비 | MINUTES | 180 |
| ENGLISH | RECOMMENDED | 영어 콘텐츠 | DAYS | 5 |
| ECONOMY | RECOMMENDED | 경제 공부 | COUNT | 2 |
| GROOMING | RECOMMENDED | 피부·그루밍 | DAYS | 5 |
| LIFE | RECOMMENDED | 휴식·취미 | DAYS | 2 |

잡무(CHORE Task) 시드는 일반 예시만 커밋한다(공개 저장소이므로).
- 채용 사이트 프로필 정비
- 이력서용 증명사진 확인
- 공과금 정산 확인

실제 개인 잡무(의료, 주거 등)는 git에 넣지 않는다. 앱에서 직접 입력하거나, `.gitignore`에 포함된 `local/seed-personal.sql`로 로컬에서만 넣는다.

## 6. 단계별 진행 순서
| # | 할 일 | 완료 조건(spec §7) | 예상(human / CC) |
|---|---|---|---|
| 1 | `git init`, backend·frontend 생성, V1·V2 마이그레이션, 제약 테스트 | 제약 테스트 통과 | 1일 / 30분 |
| 2 | VM 생성, compose(app+db+caddy), 도메인 또는 IP+HTTPS, 로그인 | 폰 로그인 유지 | 1일 / 30분 |
| 3 | LogicalDate, ReviewSchedule, 주간 집계 쿼리 + 단위 테스트 | 테스트 통과 | 3시간 / 10분 |
| 4 | 오늘 API + 화면 + draft | 매일 사용 시작 | 2일 / 1시간 |
| 5 | 이번 주 API + 화면 + 이월 + 목표 관리 + 잡무 | 이월 중복 없음 | 2일 / 1시간 |
| 6 | 기록실(알고리즘, CS) | 복습일 갱신 | 2일 / 1시간 |
| 7 | 백업 cron + 외부 복사 + 복구 리허설 | 행 수 일치 | 3시간 / 15분 |

예상 시간은 모두 [estimated]다. 12/10까지 밀리면 `design.md`의 컷 순서를 따른다.

## 7. 첫 커밋 전 체크리스트
- [ ] `.gitignore`에 `.env`, `node_modules`, `build/`, `/backups` 포함
- [ ] `.env.example`에 환경변수 이름만 적기(값 없음)
- [ ] `ddl-auto: validate` 확인(JPA가 스키마를 바꾸지 않게)
- [ ] 첫 테스트: `LogicalDateTest`(03:59 → 전날, 04:00 → 당일, 서버 TZ=UTC)
