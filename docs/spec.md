# Godlog 구현 명세 (v1 MVP)

기준 문서: `docs/design.md` (승인 + eng review 반영본)
범위: PC와 폰 브라우저 모두. 개발은 로컬에서 먼저 하고, 2단계에서 VM에 배포한다.

---

## 1. 용어

| 용어 | 뜻 |
|---|---|
| 논리 날짜(logical date) | Asia/Seoul 기준 04:00에 바뀌는 날짜. 새벽 03:59는 전날이다 |
| 주(week) | 월요일 시작. `weekStart`는 항상 월요일 |
| 계획(Task) | 하려고 한 일. 체크해도 달성률에는 반영되지 않는다 |
| 기록(Log) | 실제로 한 일. 달성률은 기록으로만 계산한다 |
| 잡무(CHORE) | 마감일이 있는 일회성 Task. 주간 목표와 무관하다 |

---

## 2. ERD

```mermaid
erDiagram
    GOAL ||--o{ TASK : "goal_id (nullable)"
    GOAL ||--o{ LOG : "goal_id (nullable)"
    TASK ||--o| TASK : "carried_from_id (unique)"
    PROBLEM ||--o{ PROBLEM_TAG : has
    PROBLEM ||--o{ ATTEMPT : has
    CS_QUESTION ||--o{ CS_QUESTION : "parent_id"
    CS_QUESTION ||--o{ CS_REVIEW : has

    GOAL {
        bigint id PK
        varchar area "HEALTH|PORTFOLIO|ALGORITHM|CS|JOB|ENGLISH|ECONOMY|GROOMING|LIFE"
        varchar tier "PRIMARY|RECOMMENDED"
        varchar title
        varchar metric_type "COUNT|MINUTES|DAYS"
        int weekly_target "nullable"
        boolean archived
        int sort_order
        bigint version
    }
    TASK {
        bigint id PK
        bigint goal_id FK "nullable"
        varchar title
        varchar kind "PLAN|CHORE"
        date week_start "PLAN이면 필수, 월요일"
        date date "nullable, 주 안"
        date due_date "CHORE만"
        varchar status "TODO|DONE|DROPPED"
        int sort_order
        bigint carried_from_id FK "unique"
        timestamptz completed_at
        bigint version
    }
    LOG {
        bigint id PK
        uuid client_id UK
        date date
        bigint goal_id FK "nullable"
        varchar text
        int minutes "nullable"
        int count "nullable"
    }
    CHECK_IN {
        date date PK
        varchar condition "GOOD|OK|BAD, nullable"
        numeric sleep_hours
        numeric weight_kg
        varchar memo
    }
    PROBLEM {
        bigint id PK
        int boj_id UK
        varchar title
        varchar level
        int review_interval_days
        date next_review_date
    }
    PROBLEM_TAG {
        bigint problem_id PK
        varchar tag PK
    }
    ATTEMPT {
        bigint id PK
        bigint problem_id FK
        date date
        int minutes
        varchar result "SELF|HINT|EDITORIAL|FAIL"
        varchar memo
    }
    CS_QUESTION {
        bigint id PK
        varchar field "NETWORK|DATABASE|OS|JAVA|SPRING|ETC"
        bigint parent_id FK "생성 후 변경 불가"
        varchar question
        varchar importance "S|A|B"
        smallint understanding "1..3"
        int review_interval_days
        date next_review_date
        text note
    }
    CS_REVIEW {
        bigint id PK
        bigint question_id FK
        date date
        varchar result "GOOD|PARTIAL|FAIL"
        varchar memo
    }
```

DDL은 `docs/V1__init.sql`에 있다. 구현할 때 `backend/src/main/resources/db/migration/`로 그대로 옮긴다.

---

## 3. 도메인 규칙

### 3.1 논리 날짜
- `LogicalDate.of(Instant now) = (now를 Asia/Seoul로 변환 − 4시간).toLocalDate()`
- 서버만 계산한다. 클라이언트는 `GET /api/today`의 `logicalToday`를 쓴다.
- 미래 날짜(> logicalToday)로 쓰려는 요청은 400을 돌려준다. 대상은 Log, CheckIn, Attempt, CSReview다.
- `weekStartOf(date) = date.with(previousOrSame(MONDAY))`

### 3.2 Log 검증 (goal.metricType 기준)
| goal | minutes | count |
|---|---|---|
| MINUTES | 필수(1~1440) | 금지 |
| COUNT | 금지 | 필수(1~1000) |
| DAYS | 금지 | 금지 |
| 없음 | 선택 | 선택 |

- 목표 없이 쓴 Log는 주간 집계에 들어가지 않는다.
- archived된 goal에는 새 Log를 붙일 수 없다(400).
- `clientId`가 이미 있으면 새로 저장하지 않고 기존 Log를 200으로 돌려준다.

### 3.3 주간 진행률
- MINUTES는 minutes 합, COUNT는 count 합, DAYS는 기록이 있는 서로 다른 날짜 수다.
- 해당 주에 그 목표의 Log가 0건이면 `actual = null`(UI에서 "기록 없음"). 0을 넣지 않는다.
- `ratio = actual / weeklyTarget`. 100%를 넘어도 그대로 둔다. weeklyTarget이 null이면 ratio도 null이다.
- 대상은 archived가 아닌 Goal이다. archived여도 그 주에 Log가 있으면 포함한다.

### 3.4 Goal
- 정렬 순서: tier(PRIMARY 먼저) → sortOrder → id.
- Log가 1건 이상 있으면 metricType 변경은 409(`GOAL_METRIC_LOCKED`).
- 삭제 API는 없다. archive만 있다.

### 3.5 Task
- PLAN:
  - weekStart 필수.
  - date가 있으면 weekStart를 서버가 `weekStartOf(date)`로 덮어쓴다.
- CHORE:
  - weekStart는 null이다.
  - dueDate는 선택이다.
- 상태 전이:
  - TODO → DONE: completedAt 기록
  - DONE → TODO: 체크 해제
  - TODO → DROPPED
  - DROPPED에서 다른 상태로는 바꿀 수 없다
- 수정할 때는 `version`을 보낸다. 값이 다르면 409(`VERSION_CONFLICT`).

### 3.6 오늘 화면 Task 목록 (날짜 D)
```
PLAN AND status IN (TODO, DONE) AND (
     date = D
  OR (date IS NULL AND week_start = weekStartOf(D) AND status = TODO)
  OR (date IS NULL AND week_start = weekStartOf(D) AND status = DONE AND completed_at의 논리날짜 = D)
)
ORDER BY goal.tier(null은 마지막), sort_order, id
```
- 컨디션이 BAD이면 첫 번째 TODO 1개만 펼친다(UI 처리).

### 3.7 이월 (carry)
- 대상은 PLAN이면서 TODO이고 `weekStart < 이번 주`인 Task다.
- carry:
  - 원본 → DROPPED
  - 새 Task 생성: 같은 title, goal, `weekStart = 이번 주`, `date = null`, `carriedFromId = 원본 id`
  - 이 둘은 한 트랜잭션에서 처리한다.
  - 같은 원본으로 두 번 요청하면 UNIQUE 위반이 나고, 409(`ALREADY_CARRIED`)를 돌려준다. 클라이언트는 이 409를 성공으로 처리한다.
- drop-bulk: 여러 id를 DROPPED로 바꾼다. 이미 DROPPED인 것은 무시한다.

### 3.8 복습 간격 `ReviewSchedule.next(prevIntervalDays, outcome)`
| outcome | 다음 간격 |
|---|---|
| SUCCESS (Attempt SELF / CSReview GOOD) | max(7, (prev ?? 0) × 2), 최대 120 |
| PARTIAL (HINT / PARTIAL) | 3 |
| FAIL (EDITORIAL / FAIL) | 1 |

- Attempt나 CSReview를 저장하면 같은 트랜잭션에서 두 필드를 갱신한다.
  - `reviewIntervalDays = next`
  - `nextReviewDate = 기록 날짜 + next`
- 소급 기록이 들어와도, 그 문제·질문의 가장 최근 날짜 기록으로만 갱신한다. 지금 저장하는 기록이 최신이 아니면 갱신하지 않는다.
- 오늘 화면에는 `nextReviewDate <= D`인 것을 기한이 오래된 순으로 문제 3개, 질문 3개까지 보여준다.

### 3.9 Problem upsert
- `POST /api/problems`에 같은 bojId가 오면 기존 Problem을 돌려주고 title, level, tags를 병합한다(입력값 우선).
- 태그는 소문자로 바꾸고 앞뒤 공백을 지운다. 최대 30자.

### 3.10 CSQuestion
- parentId는 생성할 때만 지정한다. PATCH로는 바꿀 수 없다. 그래서 순환이 생길 수 없다.
- parent는 같은 field의 질문이어야 한다(400).

---

## 4. API

공통 규칙:
- prefix는 `/api`, 형식은 JSON, 날짜는 `YYYY-MM-DD`, 시각은 ISO-8601 UTC.
- 오류 응답은 `application/problem+json`(Spring ProblemDetail) + `code` 필드다.
- 인증은 세션 쿠키 + remember-me 쿠키, CSRF는 쿠키 방식(`XSRF-TOKEN`)이다. 미인증 요청은 `/api/**`에 401을 돌려준다(리다이렉트하지 않음).

### 4.1 인증
| Method | Path | 설명 |
|---|---|---|
| POST | /api/auth/login | form `username`, `password`, `remember-me=on`. 성공 204, 실패 401 |
| POST | /api/auth/logout | 204 |
| GET | /api/auth/me | 200 `{username}` / 401 |

### 4.2 오늘
| Method | Path | 요청 | 응답 |
|---|---|---|---|
| GET | /api/today?date= | date 생략 시 논리 오늘 | `TodayView` |
| PUT | /api/check-ins/{date} | `{condition?, sleepHours?, weightKg?, memo?}` | 200 CheckIn (upsert) |
| POST | /api/logs | `{clientId, date, goalId?, text, minutes?, count?}` | 201 새로 생성 / 200 이미 있음 |
| PATCH | /api/logs/{id} | `{text?, minutes?, count?, goalId?}` | 200 |
| DELETE | /api/logs/{id} | | 204 |

```ts
TodayView = {
  date: string; logicalToday: string; weekStart: string;
  checkIn: { condition: 'GOOD'|'OK'|'BAD'|null; sleepHours: number|null; weightKg: number|null; memo: string|null } | null;
  tasks: Task[];            // 3.6 규칙
  logs: Log[];              // 그 날짜, 최신순
  dueProblems: { id; bojId; title; nextReviewDate }[];   // 최대 3
  dueQuestions: { id; field; question; nextReviewDate }[]; // 최대 3
  goals: GoalOption[];      // 기록용 목표 선택 목록(archived 제외)
}
```

### 4.3 할 일
| Method | Path | 요청 | 응답 |
|---|---|---|---|
| POST | /api/tasks | `{kind, title, goalId?, weekStart?, date?, dueDate?}` | 201 Task |
| PATCH | /api/tasks/{id} | `{version, title?, goalId?, date?, dueDate?, status?, sortOrder?}` | 200 / 409 |
| POST | /api/tasks/{id}/carry | | 201 새 Task / 409 ALREADY_CARRIED |
| POST | /api/tasks/drop | `{ids: number[]}` | 204 |
| GET | /api/tasks/backlog | | `{weeks: {weekStart, tasks: Task[]}[]}` 지난 주들의 TODO PLAN |
| GET | /api/tasks/chores?status=TODO | | Task[] (dueDate 오름차순, null은 마지막) |

### 4.4 이번 주
| Method | Path | 응답 |
|---|---|---|
| GET | /api/weeks/{weekStart} | `WeekView` (월요일이 아니면 400) |

```ts
WeekView = {
  weekStart: string;
  progress: { goalId; title; area; tier; metricType; weeklyTarget: number|null; actual: number|null; ratio: number|null }[];
  tasks: Task[];                    // 이 주의 PLAN 전체
  backlogCount: number;             // 지난 주들의 처리 안 한 TODO 수
  weight: { latest: number|null; avg7: number|null };
  backup: { lastBackupAt: string|null; daysAgo: number|null };
}
```

### 4.5 목표
| Method | Path | 요청 |
|---|---|---|
| GET | /api/goals?includeArchived=false | |
| POST | /api/goals | `{area, tier, title, metricType, weeklyTarget?}` |
| PATCH | /api/goals/{id} | `{version, title?, tier?, weeklyTarget?, sortOrder?, metricType?}` (metricType 잠금 409) |
| POST | /api/goals/{id}/archive | `{archived: boolean}` |

### 4.6 알고리즘
| Method | Path | 요청/응답 |
|---|---|---|
| GET | /api/problems?tag=&due=true | 목록 + 마지막 결과 |
| POST | /api/problems | `{bojId, title?, level?, tags?: string[]}` upsert, 201/200 |
| GET | /api/problems/{id} | 상세 + attempts |
| PATCH | /api/problems/{id} | `{title?, level?, tags?}` |
| POST | /api/problems/{id}/attempts | `{date, minutes?, result, memo?}` → 201, 복습일 갱신 |
| GET | /api/problems/stats/tags | `{tag, total, self, hint, editorial, fail}[]` |

### 4.7 CS
| Method | Path | 요청/응답 |
|---|---|---|
| GET | /api/cs-questions?field= | 트리(평면 목록 + parentId) |
| POST | /api/cs-questions | `{field, parentId?, question, importance, understanding?}` |
| PATCH | /api/cs-questions/{id} | `{question?, importance?, understanding?, note?}` |
| POST | /api/cs-questions/{id}/reviews | `{date, result, memo?}` → 201, 복습일 갱신 |

### 4.8 오류 코드
| HTTP | code | 상황 |
|---|---|---|
| 400 | VALIDATION | 필드 오류(`errors: [{field, message}]`) |
| 400 | FUTURE_DATE | 논리 오늘 이후 날짜 |
| 400 | NOT_MONDAY | weekStart가 월요일이 아님 |
| 401 | UNAUTHORIZED | 로그인 필요 |
| 404 | NOT_FOUND | |
| 409 | VERSION_CONFLICT | 다른 기기에서 수정됨 |
| 409 | ALREADY_CARRIED | 이미 이월됨(클라이언트는 성공 처리) |
| 409 | GOAL_METRIC_LOCKED | 기록이 있는 목표의 단위를 바꾸려 함 |
| 409 | INVALID_TRANSITION | DROPPED Task 수정 |

---

## 5. 화면 명세

### 공통
- 레이아웃:
  - PC: 좌측 탭 3개
  - 폰(<768px): 하단 탭 3개
- 라이트/다크 모드는 `prefers-color-scheme`를 따른다.
- 409 VERSION_CONFLICT가 오면 토스트 "다른 기기에서 바뀌었어요"를 띄우고 해당 데이터를 다시 불러온다.
- 401이 오면 로그인 화면으로 보내고, 성공하면 원래 화면으로 돌아온다. 입력 중이던 draft는 유지된다.

### 5.1 로그인 `/login`
- 아이디, 비밀번호, "로그인 유지" 체크(기본 on).
- 실패하면 "아이디 또는 비밀번호가 틀렸어요".

### 5.2 오늘 `/` (기본 화면)
| 영역 | 내용 | 동작 |
|---|---|---|
| 헤더 | 날짜(◀ ▶로 이동, 미래 불가), "오늘로" 버튼 | 날짜를 바꾸면 그 날짜 기준으로 전체를 다시 불러옴(소급 입력) |
| 컨디션 | 😀 🙂 😫 버튼 3개, 접힌 "더보기"에 체중·수면·메모 | 누르면 바로 PUT. 다시 누르면 해제(null) |
| 할 일 | 체크박스 목록, 목표 이름 배지, 우측 "+ 할 일" | 체크하면 PATCH status. BAD면 첫 항목만 펼침 |
| 한 줄 기록 | 목표 선택(최근 사용 순) + 숫자 입력(단위는 목표에 따라 분/개, DAYS면 숨김) + 메모 + 저장 | 3.2 검증. Enter로 저장 |
| 오늘 기록 | 그 날짜 Log 목록 | 스와이프 또는 휴지통으로 삭제 |
| 복습 예정 | 문제 3개, 질문 3개 | 누르면 기록실 상세로 이동 |

빈 상태:
- 할 일이 없으면 "이번 주 할 일을 추가해 보세요"와 + 버튼.
- 기록이 없으면 안내 문구만 보여준다.

draft:
- `localStorage['godlog.draft']`에 `{clientId, date, goalId, value, text}`를 저장한다.
- 저장에 성공하면 지우고 새 clientId를 만든다.
- 네트워크 오류가 나면 "저장 안 됨 · 다시 시도"를 보여준다.

### 5.3 이번 주 `/week`
| 영역 | 내용 | 동작 |
|---|---|---|
| 헤더 | 주 범위(11/30~12/6), ◀ ▶ | |
| 밀린 할 일 배너 | backlogCount > 0이면 "지난 주 할 일 N개 정리하기" | 누르면 정리 시트(주별 그룹, 항목마다 이월/버리기, "모두 버리기") |
| 진행 막대 | 목표별 actual/target, null이면 회색 "기록 없음" | 목표를 누르면 그 주의 Log 목록 |
| 이번 주 할 일 | PLAN 전체(요일 지정 표시) | 추가, 수정, 버리기 |
| 잡무 | TODO CHORE, D-day 표시, 지난 마감은 빨간색 | 체크하면 DONE |
| 하단 | 체중 최근값과 7일 평균, "마지막 백업 N일 전"(2일 이상이면 경고색) | |
| 목표 관리 | 우측 상단 ⚙ → 시트: 목록, 추가, 수정, archive 토글, 순서 변경 | |

### 5.4 기록실 `/records`
**알고리즘 탭**
- 상단 입력:
  - 백준 번호
  - 제목
  - 태그(쉼표 구분)
  - 결과(SELF/HINT/EDITORIAL/FAIL)
  - 시간(분)
  - 메모
  - 저장
  - 처리: Problem upsert 후 Attempt 생성. 한 번에 끝난다.
- 목록: 번호, 제목, 태그, 마지막 결과, 다음 복습일. "복습 예정만" 필터.
- 상세: 시도 이력과 새 시도 추가.
- 태그 집계 표: 태그별 SELF/HINT/EDITORIAL/FAIL 개수.

**CS 탭**
- 분야 필터.
- 질문 트리(들여쓰기). 각 질문에 중요도와 이해도(●○○)를 표시한다.
- 추가: 분야, 질문, 중요도. 선택한 질문이 있으면 그 하위로 추가한다.
- 상세:
  - 노트(텍스트)
  - 이해도 변경
  - 복습 결과 버튼 GOOD/PARTIAL/FAIL과 메모

---

## 6. 비기능
- 응답 목표: 모든 API p95 < 300ms(단일 사용자, 로컬/VM)[estimated]
- 백업: 매일 03:30 KST `pg_dump -Fc`, 7일 보관, 외부 복사. 성공하면 `/backups/last_backup.txt`(ISO 시각) 갱신. 앱은 이 파일을 읽어 표시한다.
- 로그: Spring 기본 로그 + 요청 1줄 로그. 건강 데이터(체중, 메모)는 로그에 남기지 않는다.
- 비밀값: 환경변수 `APP_USERNAME`, `APP_PASSWORD_BCRYPT`, `REMEMBER_ME_KEY`, `DB_PASSWORD`. `.env`는 git에 넣지 않는다.

---

## 7. 완료 기준 (단계별 Definition of Done)
| 단계 | 완료 조건 |
|---|---|
| 1 스키마 | `./gradlew test`에서 Flyway V1이 Testcontainers에 적용되고, 제약 테스트(UNIQUE, CHECK)가 통과한다 |
| 2 배포 | 폰에서 HTTPS로 로그인하고, 재배포 후에도 로그인이 유지된다 |
| 3 공통 | LogicalDate, ReviewSchedule, 주간 집계 단위 테스트가 통과한다 |
| 4 오늘 | 컨디션, 할 일 체크, 한 줄 기록, 소급 입력이 되고 draft 재전송 시 중복이 없다 |
| 5 이번 주 | 진행 막대(null 구분), 이월 더블클릭 시 1건, 목표 관리, 잡무가 동작한다 |
| 6 기록실 | 문제 upsert와 시도 기록 시 복습일이 갱신되고, CS 트리와 복습이 동작한다 |
| 7 백업 | 빈 컨테이너에 복원했을 때 테이블 행 수가 같다 |
