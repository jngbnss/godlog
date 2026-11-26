// 백엔드 DTO와 1:1로 맞춘 타입. (OpenAPI 자동 생성은 컷 순서 4번에 따라 수동 타입으로 대체)

export type Area = 'HEALTH' | 'PORTFOLIO' | 'ALGORITHM' | 'CS' | 'JOB' | 'ENGLISH' | 'ECONOMY' | 'GROOMING' | 'LIFE'
export type Tier = 'PRIMARY' | 'RECOMMENDED'
export type MetricType = 'COUNT' | 'MINUTES' | 'DAYS'
export type Condition = 'GOOD' | 'OK' | 'BAD'
export type TaskKind = 'PLAN' | 'CHORE'
export type TaskStatus = 'TODO' | 'DONE' | 'DROPPED'
export type AttemptResult = 'SELF' | 'HINT' | 'EDITORIAL' | 'FAIL'
export type CsField = 'NETWORK' | 'DATABASE' | 'OS' | 'JAVA' | 'SPRING' | 'ETC'
export type Importance = 'S' | 'A' | 'B'
export type CsResult = 'GOOD' | 'PARTIAL' | 'FAIL'

export interface Goal {
  id: number
  area: Area
  tier: Tier
  title: string
  metricType: MetricType
  weeklyTarget: number | null
  archived: boolean
  sortOrder: number
  version: number
}

export interface Task {
  id: number
  goalId: number | null
  title: string
  kind: TaskKind
  weekStart: string | null
  date: string | null
  dueDate: string | null
  status: TaskStatus
  sortOrder: number
  carriedFromId: number | null
  version: number
}

export interface Log {
  id: number
  clientId: string
  date: string
  goalId: number | null
  text: string
  minutes: number | null
  count: number | null
}

export interface CheckIn {
  date: string
  condition: Condition | null
  sleepHours: number | null
  weightKg: number | null
  memo: string | null
}

export interface DueProblem {
  id: number
  bojId: number
  title: string
  nextReviewDate: string
}

export interface DueQuestion {
  id: number
  field: CsField
  question: string
  nextReviewDate: string
}

export interface TodayView {
  date: string
  logicalToday: string
  weekStart: string
  checkIn: CheckIn | null
  tasks: Task[]
  logs: Log[]
  dueProblems: DueProblem[]
  dueQuestions: DueQuestion[]
  goals: Goal[]
}

export interface Progress {
  goalId: number
  title: string
  area: Area
  tier: Tier
  metricType: MetricType
  weeklyTarget: number | null
  actual: number | null
  ratio: number | null
}

export interface WeekView {
  weekStart: string
  progress: Progress[]
  tasks: Task[]
  backlogCount: number
  weight: { latest: number | null; avg7: number | null }
  backup: { lastBackupAt: string | null; daysAgo: number | null }
}

export interface Backlog {
  weeks: { weekStart: string; tasks: Task[] }[]
}

export interface Problem {
  id: number
  bojId: number
  title: string
  level: string | null
  tags: string[]
  reviewIntervalDays: number | null
  nextReviewDate: string | null
  lastResult: AttemptResult | null
  lastAttemptDate: string | null
}

export interface Attempt {
  id: number
  date: string
  minutes: number | null
  result: AttemptResult
  memo: string | null
}

export interface TagStat {
  tag: string
  total: number
  self: number
  hint: number
  editorial: number
  fail: number
}

export interface CsQuestion {
  id: number
  field: CsField
  parentId: number | null
  question: string
  importance: Importance
  understanding: number
  reviewIntervalDays: number | null
  nextReviewDate: string | null
  note: string | null
}

export interface CsReview {
  id: number
  date: string
  result: CsResult
  memo: string | null
}

export const AREA_LABEL: Record<Area, string> = {
  HEALTH: '건강',
  PORTFOLIO: '포트폴리오',
  ALGORITHM: '알고리즘',
  CS: 'CS',
  JOB: '취업',
  ENGLISH: '영어',
  ECONOMY: '경제',
  GROOMING: '그루밍',
  LIFE: '생활',
}

export const METRIC_UNIT: Record<MetricType, string> = { MINUTES: '분', COUNT: '개', DAYS: '일' }

export const FIELD_LABEL: Record<CsField, string> = {
  NETWORK: '네트워크',
  DATABASE: 'DB',
  OS: '운영체제',
  JAVA: 'Java',
  SPRING: 'Spring',
  ETC: '기타',
}

export const RESULT_LABEL: Record<AttemptResult, string> = {
  SELF: '혼자 해결',
  HINT: '힌트 후 해결',
  EDITORIAL: '해설 봄',
  FAIL: '실패',
}

export const CS_RESULT_LABEL: Record<CsResult, string> = { GOOD: '설명 가능', PARTIAL: '일부', FAIL: '못 함' }
