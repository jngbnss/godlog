import { useMutation, useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { useSearchParams } from 'react-router'
import { api } from '../api/client'
import { AREA_LABEL, METRIC_UNIT, type Area, type Backlog, type Goal, type MetricType, type Task, type Tier, type TodayView, type WeekView } from '../api/types'
import { Button, Card, Empty, ProgressBar, Sheet } from '../components/ui'
import { addDays, dday, daysUntil, shortDate, weekday } from '../lib/dates'

export default function WeekPage() {
  const [params, setParams] = useSearchParams()
  // "이번 주"는 서버의 논리 날짜로 정한다.
  const today = useQuery({ queryKey: ['today', null], queryFn: () => api<TodayView>('GET', '/api/today') })
  const weekStart = params.get('week') ?? today.data?.weekStart
  const week = useQuery({
    queryKey: ['week', weekStart],
    queryFn: () => api<WeekView>('GET', `/api/weeks/${weekStart}`),
    enabled: !!weekStart,
  })
  const goals = useQuery({ queryKey: ['goals', true], queryFn: () => api<Goal[]>('GET', '/api/goals?includeArchived=true') })
  const [sheet, setSheet] = useState<'backlog' | 'goals' | null>(null)

  if (!week.data || !today.data || !weekStart) return <p className="text-slate-400">불러오는 중…</p>
  const w = week.data
  const isThisWeek = weekStart === today.data.weekStart
  const activeGoals = (goals.data ?? []).filter((g) => !g.archived)

  return (
    <div className="space-y-4">
      <header className="flex items-center justify-between">
        <div className="flex items-center gap-2">
          <button aria-label="지난주" className="px-2 text-xl" onClick={() => setParams({ week: addDays(weekStart, -7) })}>
            ◀
          </button>
          <h1 className="text-xl font-bold">
            {shortDate(weekStart).split(' ')[0]} ~ {shortDate(addDays(weekStart, 6)).split(' ')[0]}
          </h1>
          <button aria-label="다음주" className="px-2 text-xl" disabled={isThisWeek} onClick={() => setParams({ week: addDays(weekStart, 7) })}>
            ▶
          </button>
        </div>
        <button aria-label="목표 관리" className="text-xl" onClick={() => setSheet('goals')}>
          ⚙️
        </button>
      </header>

      {w.backlogCount > 0 && (
        <button className="w-full rounded-xl bg-amber-50 p-3 text-left text-sm text-amber-800 dark:bg-amber-950 dark:text-amber-200" onClick={() => setSheet('backlog')}>
          지난 주 할 일 {w.backlogCount}개 정리하기 →
        </button>
      )}

      <Card title="목표별 진행">
        {w.progress.length === 0 ? (
          <Empty>⚙️에서 목표를 추가해 보세요.</Empty>
        ) : (
          <ul className="space-y-3">
            {w.progress.map((p) => (
              <li key={p.goalId}>
                <div className="mb-1 flex justify-between text-sm">
                  <span>
                    {p.tier === 'PRIMARY' && <span className="mr-1 text-indigo-500">●</span>}
                    {p.title}
                  </span>
                  {p.actual == null ? (
                    <span className="text-slate-400">기록 없음</span>
                  ) : (
                    <span>
                      {p.actual}
                      {p.weeklyTarget != null && ` / ${p.weeklyTarget}`}
                      {METRIC_UNIT[p.metricType]}
                    </span>
                  )}
                </div>
                <ProgressBar ratio={p.ratio} />
              </li>
            ))}
          </ul>
        )}
      </Card>

      <WeekTasksCard weekStart={weekStart} tasks={w.tasks} goals={activeGoals} />
      <ChoresCard today={today.data.logicalToday} />

      <Card>
        <div className="flex flex-wrap justify-between gap-2 text-sm text-slate-500">
          <span>
            체중 {w.weight.latest ?? '-'}kg · 7일 평균 {w.weight.avg7 ?? '-'}kg
          </span>
          <span className={w.backup.daysAgo == null || w.backup.daysAgo >= 2 ? 'text-amber-600' : ''}>
            {w.backup.daysAgo == null ? '백업 기록 없음' : `마지막 백업 ${w.backup.daysAgo === 0 ? '오늘' : `${w.backup.daysAgo}일 전`}`}
          </span>
        </div>
      </Card>

      {sheet === 'backlog' && <BacklogSheet onClose={() => setSheet(null)} />}
      {sheet === 'goals' && <GoalsSheet goals={goals.data ?? []} onClose={() => setSheet(null)} />}
    </div>
  )
}

function WeekTasksCard({ weekStart, tasks, goals }: { weekStart: string; tasks: Task[]; goals: Goal[] }) {
  const [title, setTitle] = useState('')
  const [goalId, setGoalId] = useState('')
  const [day, setDay] = useState('')
  const create = useMutation({
    mutationFn: () => api('POST', '/api/tasks', { kind: 'PLAN', title, goalId: goalId ? Number(goalId) : null, weekStart, date: day || null }),
    onSuccess: () => {
      setTitle('')
      setDay('')
    },
  })
  const patch = useMutation({ mutationFn: ({ t, body }: { t: Task; body: object }) => api('PATCH', `/api/tasks/${t.id}`, { version: t.version, ...body }) })
  const days = Array.from({ length: 7 }, (_, i) => addDays(weekStart, i))
  const goalTitle = (id: number | null) => goals.find((g) => g.id === id)?.title

  return (
    <Card title="이번 주 할 일">
      <form
        className="mb-3 flex flex-wrap gap-2"
        onSubmit={(e) => {
          e.preventDefault()
          if (title.trim()) create.mutate()
        }}
      >
        <input className="min-w-0 flex-1" placeholder="할 일 추가" value={title} onChange={(e) => setTitle(e.target.value)} />
        <select value={goalId} onChange={(e) => setGoalId(e.target.value)}>
          <option value="">목표 없음</option>
          {goals.map((g) => (
            <option key={g.id} value={g.id}>
              {g.title}
            </option>
          ))}
        </select>
        <select value={day} onChange={(e) => setDay(e.target.value)} aria-label="요일">
          <option value="">요일 없음</option>
          {days.map((d) => (
            <option key={d} value={d}>
              {weekday(d)}
            </option>
          ))}
        </select>
        <Button disabled={!title.trim() || create.isPending}>추가</Button>
      </form>
      {tasks.length === 0 ? (
        <Empty>이번 주 계획이 없어요.</Empty>
      ) : (
        <ul className="divide-y divide-slate-100 dark:divide-slate-800">
          {tasks.map((t) => (
            <li key={t.id} className="flex items-center gap-2 py-2 text-sm">
              <input type="checkbox" className="size-5" checked={t.status === 'DONE'} aria-label={t.title} onChange={() => patch.mutate({ t, body: { status: t.status === 'DONE' ? 'TODO' : 'DONE' } })} />
              <span className={t.status === 'DONE' ? 'text-slate-400 line-through' : ''}>{t.title}</span>
              {t.date && <span className="text-xs text-slate-400">{weekday(t.date)}</span>}
              {goalTitle(t.goalId) && <span className="rounded-full bg-slate-100 px-2 text-xs text-slate-500 dark:bg-slate-800">{goalTitle(t.goalId)}</span>}
              {t.status === 'TODO' && (
                <button className="ml-auto px-1 text-xs text-slate-400" onClick={() => patch.mutate({ t, body: { status: 'DROPPED' } })}>
                  버리기
                </button>
              )}
            </li>
          ))}
        </ul>
      )}
    </Card>
  )
}

function ChoresCard({ today }: { today: string }) {
  const chores = useQuery({ queryKey: ['chores'], queryFn: () => api<Task[]>('GET', '/api/tasks/chores') })
  const [title, setTitle] = useState('')
  const [due, setDue] = useState('')
  const create = useMutation({
    mutationFn: () => api('POST', '/api/tasks', { kind: 'CHORE', title, dueDate: due || null }),
    onSuccess: () => {
      setTitle('')
      setDue('')
    },
  })
  const done = useMutation({ mutationFn: (t: Task) => api('PATCH', `/api/tasks/${t.id}`, { version: t.version, status: 'DONE' }) })

  return (
    <Card title="잡무">
      <form
        className="mb-3 flex flex-wrap gap-2"
        onSubmit={(e) => {
          e.preventDefault()
          if (title.trim()) create.mutate()
        }}
      >
        <input className="min-w-0 flex-1" placeholder="잡무 추가" value={title} onChange={(e) => setTitle(e.target.value)} />
        <input type="date" aria-label="마감일" value={due} onChange={(e) => setDue(e.target.value)} />
        <Button disabled={!title.trim() || create.isPending}>추가</Button>
      </form>
      {(chores.data ?? []).length === 0 ? (
        <Empty>남은 잡무가 없어요.</Empty>
      ) : (
        <ul className="divide-y divide-slate-100 dark:divide-slate-800">
          {chores.data!.map((t) => (
            <li key={t.id} className="flex items-center gap-2 py-2 text-sm">
              <input type="checkbox" className="size-5" aria-label={t.title} onChange={() => done.mutate(t)} />
              <span>{t.title}</span>
              {t.dueDate && <span className={`ml-auto text-xs ${daysUntil(t.dueDate, today) < 0 ? 'font-semibold text-rose-600' : 'text-slate-400'}`}>{dday(t.dueDate, today)}</span>}
            </li>
          ))}
        </ul>
      )}
    </Card>
  )
}

function BacklogSheet({ onClose }: { onClose: () => void }) {
  const backlog = useQuery({ queryKey: ['backlog'], queryFn: () => api<Backlog>('GET', '/api/tasks/backlog') })
  const carry = useMutation({ mutationFn: (id: number) => api('POST', `/api/tasks/${id}/carry`) })
  const drop = useMutation({ mutationFn: (ids: number[]) => api('POST', '/api/tasks/drop', { ids }) })
  const weeks = backlog.data?.weeks ?? []
  const allIds = weeks.flatMap((w) => w.tasks.map((t) => t.id))

  return (
    <Sheet title="지난 주 할 일 정리" onClose={onClose}>
      {weeks.length === 0 ? (
        <Empty>정리할 할 일이 없어요.</Empty>
      ) : (
        <div className="space-y-4">
          {weeks.map((w) => (
            <div key={w.weekStart}>
              <h3 className="mb-1 text-xs font-semibold text-slate-400">{shortDate(w.weekStart).split(' ')[0]} 주</h3>
              <ul className="divide-y divide-slate-100 dark:divide-slate-800">
                {w.tasks.map((t) => (
                  <li key={t.id} className="flex items-center gap-2 py-2 text-sm">
                    <span className="flex-1">{t.title}</span>
                    <Button variant="ghost" disabled={carry.isPending} onClick={() => carry.mutate(t.id)}>
                      이번 주로
                    </Button>
                    <Button variant="danger" onClick={() => drop.mutate([t.id])}>
                      버리기
                    </Button>
                  </li>
                ))}
              </ul>
            </div>
          ))}
          <Button variant="danger" className="w-full" onClick={() => drop.mutate(allIds)}>
            모두 버리기 ({allIds.length}개)
          </Button>
        </div>
      )}
    </Sheet>
  )
}

const AREAS = Object.keys(AREA_LABEL) as Area[]

function GoalsSheet({ goals, onClose }: { goals: Goal[]; onClose: () => void }) {
  const [form, setForm] = useState({ title: '', area: 'HEALTH' as Area, tier: 'PRIMARY' as Tier, metricType: 'MINUTES' as MetricType, weeklyTarget: '' })
  const create = useMutation({
    mutationFn: () => api('POST', '/api/goals', { ...form, weeklyTarget: form.weeklyTarget ? Number(form.weeklyTarget) : null }),
    onSuccess: () => setForm({ ...form, title: '', weeklyTarget: '' }),
  })
  const patch = useMutation({ mutationFn: ({ g, body }: { g: Goal; body: object }) => api('PATCH', `/api/goals/${g.id}`, { version: g.version, ...body }) })
  const archive = useMutation({ mutationFn: (g: Goal) => api('POST', `/api/goals/${g.id}/archive`, { archived: !g.archived }) })
  const active = goals.filter((g) => !g.archived)

  const move = (g: Goal, dir: -1 | 1) => {
    const i = active.indexOf(g)
    const other = active[i + dir]
    if (!other || other.tier !== g.tier) return
    patch.mutate({ g, body: { sortOrder: other.sortOrder } })
    patch.mutate({ g: other, body: { sortOrder: g.sortOrder } })
  }

  return (
    <Sheet title="목표 관리" onClose={onClose}>
      <form
        className="mb-4 grid grid-cols-2 gap-2"
        onSubmit={(e) => {
          e.preventDefault()
          if (form.title.trim()) create.mutate()
        }}
      >
        <input className="col-span-2" placeholder="목표 이름" value={form.title} onChange={(e) => setForm({ ...form, title: e.target.value })} />
        <select value={form.area} onChange={(e) => setForm({ ...form, area: e.target.value as Area })}>
          {AREAS.map((a) => (
            <option key={a} value={a}>
              {AREA_LABEL[a]}
            </option>
          ))}
        </select>
        <select value={form.tier} onChange={(e) => setForm({ ...form, tier: e.target.value as Tier })}>
          <option value="PRIMARY">최우선</option>
          <option value="RECOMMENDED">권장</option>
        </select>
        <select value={form.metricType} onChange={(e) => setForm({ ...form, metricType: e.target.value as MetricType })}>
          <option value="MINUTES">시간(분)</option>
          <option value="COUNT">개수</option>
          <option value="DAYS">한 날 수</option>
        </select>
        <input inputMode="numeric" placeholder="주간 목표(선택)" value={form.weeklyTarget} onChange={(e) => setForm({ ...form, weeklyTarget: e.target.value.replace(/[^0-9]/g, '') })} />
        <Button className="col-span-2" disabled={!form.title.trim() || create.isPending}>
          목표 추가
        </Button>
      </form>
      <ul className="divide-y divide-slate-100 dark:divide-slate-800">
        {goals.map((g) => (
          <li key={g.id} className={`flex items-center gap-2 py-2 text-sm ${g.archived ? 'opacity-50' : ''}`}>
            <span className="flex-1">
              {g.tier === 'PRIMARY' && <span className="mr-1 text-indigo-500">●</span>}
              {g.title} <span className="text-xs text-slate-400">{AREA_LABEL[g.area]}</span>
            </span>
            {!g.archived && (
              <>
                <input
                  aria-label={`${g.title} 주간 목표`}
                  className="w-16 py-1"
                  inputMode="numeric"
                  defaultValue={g.weeklyTarget ?? ''}
                  onBlur={(e) => {
                    const v = e.target.value.trim()
                    if (v === String(g.weeklyTarget ?? '')) return
                    patch.mutate({ g, body: v ? { weeklyTarget: Number(v) } : { clearWeeklyTarget: true } })
                  }}
                />
                <span className="text-xs text-slate-400">{METRIC_UNIT[g.metricType]}</span>
                <button aria-label="위로" className="px-1" onClick={() => move(g, -1)}>
                  ↑
                </button>
                <button aria-label="아래로" className="px-1" onClick={() => move(g, 1)}>
                  ↓
                </button>
              </>
            )}
            <button className="px-1 text-xs text-slate-400" onClick={() => archive.mutate(g)}>
              {g.archived ? '복원' : '보관'}
            </button>
          </li>
        ))}
      </ul>
    </Sheet>
  )
}
