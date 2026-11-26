-- Godlog Flyway V1 (PostgreSQL 16)
-- 구현 시 backend/src/main/resources/db/migration/V1__init.sql 로 옮긴다.

CREATE TABLE goal (
    id            BIGSERIAL PRIMARY KEY,
    area          VARCHAR(20)  NOT NULL CHECK (area IN ('HEALTH','PORTFOLIO','ALGORITHM','CS','JOB','ENGLISH','ECONOMY','GROOMING','LIFE')),
    tier          VARCHAR(12)  NOT NULL CHECK (tier IN ('PRIMARY','RECOMMENDED')),
    title         VARCHAR(100) NOT NULL,
    metric_type   VARCHAR(10)  NOT NULL CHECK (metric_type IN ('COUNT','MINUTES','DAYS')),
    weekly_target INT          CHECK (weekly_target IS NULL OR weekly_target > 0),
    archived      BOOLEAN      NOT NULL DEFAULT FALSE,
    sort_order    INT          NOT NULL DEFAULT 0,
    version       BIGINT       NOT NULL DEFAULT 0,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE task (
    id              BIGSERIAL PRIMARY KEY,
    goal_id         BIGINT       REFERENCES goal(id),
    title           VARCHAR(200) NOT NULL,
    kind            VARCHAR(10)  NOT NULL CHECK (kind IN ('PLAN','CHORE')),
    week_start      DATE,
    date            DATE,
    due_date        DATE,
    status          VARCHAR(10)  NOT NULL DEFAULT 'TODO' CHECK (status IN ('TODO','DONE','DROPPED')),
    sort_order      INT          NOT NULL DEFAULT 0,
    carried_from_id BIGINT       UNIQUE REFERENCES task(id),
    completed_at    TIMESTAMPTZ,
    version         BIGINT       NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    -- PLAN은 주 소속 필수 + 월요일, CHORE는 주 소속 없음
    CONSTRAINT task_plan_week  CHECK ((kind = 'PLAN' AND week_start IS NOT NULL) OR (kind = 'CHORE' AND week_start IS NULL)),
    CONSTRAINT task_week_mon   CHECK (week_start IS NULL OR EXTRACT(ISODOW FROM week_start) = 1),
    CONSTRAINT task_date_in_wk CHECK (date IS NULL OR (week_start IS NOT NULL AND date >= week_start AND date < week_start + 7)),
    CONSTRAINT task_due_chore  CHECK (due_date IS NULL OR kind = 'CHORE'),
    CONSTRAINT task_done_at    CHECK ((status = 'DONE') = (completed_at IS NOT NULL))
);
CREATE INDEX idx_task_week_status ON task (week_start, status);
CREATE INDEX idx_task_date        ON task (date);
CREATE INDEX idx_task_chore       ON task (kind, status, due_date);

CREATE TABLE log (
    id         BIGSERIAL PRIMARY KEY,
    client_id  UUID         NOT NULL UNIQUE,
    date       DATE         NOT NULL,
    goal_id    BIGINT       REFERENCES goal(id),
    text       VARCHAR(500) NOT NULL DEFAULT '',
    minutes    INT          CHECK (minutes IS NULL OR minutes BETWEEN 1 AND 1440),
    count      INT          CHECK (count   IS NULL OR count   BETWEEN 1 AND 1000),
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_log_date      ON log (date);
CREATE INDEX idx_log_goal_date ON log (goal_id, date);

CREATE TABLE check_in (
    date        DATE PRIMARY KEY,
    condition   VARCHAR(4)   CHECK (condition IS NULL OR condition IN ('GOOD','OK','BAD')),
    sleep_hours NUMERIC(3,1) CHECK (sleep_hours IS NULL OR sleep_hours BETWEEN 0 AND 24),
    weight_kg   NUMERIC(5,2) CHECK (weight_kg   IS NULL OR weight_kg   BETWEEN 20 AND 300),
    memo        VARCHAR(500),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE problem (
    id                   BIGSERIAL PRIMARY KEY,
    boj_id               INT          NOT NULL UNIQUE CHECK (boj_id > 0),
    title                VARCHAR(200) NOT NULL DEFAULT '',
    level                VARCHAR(20),
    review_interval_days INT          CHECK (review_interval_days IS NULL OR review_interval_days BETWEEN 1 AND 120),
    next_review_date     DATE,
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_problem_next_review ON problem (next_review_date);

CREATE TABLE problem_tag (
    problem_id BIGINT      NOT NULL REFERENCES problem(id) ON DELETE CASCADE,
    tag        VARCHAR(30) NOT NULL CHECK (tag = lower(btrim(tag)) AND tag <> ''),
    PRIMARY KEY (problem_id, tag)
);
CREATE INDEX idx_problem_tag_tag ON problem_tag (tag);

CREATE TABLE attempt (
    id         BIGSERIAL PRIMARY KEY,
    problem_id BIGINT      NOT NULL REFERENCES problem(id) ON DELETE CASCADE,
    date       DATE        NOT NULL,
    minutes    INT         CHECK (minutes IS NULL OR minutes BETWEEN 1 AND 600),
    result     VARCHAR(10) NOT NULL CHECK (result IN ('SELF','HINT','EDITORIAL','FAIL')),
    memo       VARCHAR(1000),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_attempt_problem_date ON attempt (problem_id, date DESC);

CREATE TABLE cs_question (
    id                   BIGSERIAL PRIMARY KEY,
    field                VARCHAR(10)  NOT NULL CHECK (field IN ('NETWORK','DATABASE','OS','JAVA','SPRING','ETC')),
    parent_id            BIGINT       REFERENCES cs_question(id),
    question             VARCHAR(300) NOT NULL,
    importance           CHAR(1)      NOT NULL CHECK (importance IN ('S','A','B')),
    understanding        SMALLINT     NOT NULL DEFAULT 1 CHECK (understanding BETWEEN 1 AND 3),
    review_interval_days INT          CHECK (review_interval_days IS NULL OR review_interval_days BETWEEN 1 AND 120),
    next_review_date     DATE,
    note                 TEXT,
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT cs_not_self_parent CHECK (parent_id IS NULL OR parent_id <> id)
);
CREATE INDEX idx_cs_field       ON cs_question (field);
CREATE INDEX idx_cs_next_review ON cs_question (next_review_date);

CREATE TABLE cs_review (
    id          BIGSERIAL PRIMARY KEY,
    question_id BIGINT      NOT NULL REFERENCES cs_question(id) ON DELETE CASCADE,
    date        DATE        NOT NULL,
    result      VARCHAR(10) NOT NULL CHECK (result IN ('GOOD','PARTIAL','FAIL')),
    memo        VARCHAR(1000),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_cs_review_q_date ON cs_review (question_id, date DESC);
