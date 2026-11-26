import { useMutation, useQuery } from '@tanstack/react-query'
import { useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { api, ApiError } from '../api/client'
import { FIELD_LABEL, METRIC_UNIT, type CheckIn, type Condition, type Goal, type Log, type Task, type TodayView } from '../api/types'
import { Button, Card, Empty } from '../components/ui'
import { addDays, shortDate } from '../lib/dates'
import { clearDraft, loadDraft, saveDraft, type Draft } from '../lib/draft'

const CONDITIONS: { value: Condition; label: string; emoji: string }[] = [
  { value: 'GOOD', label: '좋음', emoji: '😀' },
  { value: 'OK', label: '보통', emoji: '🙂' },
  { value: 'BAD', label: '나쁨', emoji: '😫' },
]

export default function TodayPage() {
  const [params, setParams] = useSearchParams()
  const requested = params.get('date')
  const { data, isLoading } = useQuery({
    queryKey: ['today', requested],
    queryFn: () => api<TodayView>('GET', `/api/today${requested ? `?date=${requested}` : ''}`),
  })

  if (isLoading || !data) return <p className="text-slate-400">불러오는 중…</p>

  const isToday = data.date === data.logicalToday
  const goTo = (date: string) => setParams(date === data.logicalToday ? {} : { date })

  return (
    <div className="space-y-4">
      <header className="flex items-center justify-between">
        <div className="flex items-center gap-2">
          <button aria-label="전날" className="px-2 text-xl" onClick={() => goTo(addDays(data.date, -1))}>
            ◀
          </button>
          <h1 className="text-xl font-bold">{shortDate(data.date)}</h1>
          <button aria-label="다음날" className="px-2 text-xl" disabled={isToday} onClick={() => goTo(addDays(data.date, 1))}>
            ▶
          </button>
        </div>
        {!isToday && (
          <Button variant="ghost" onClick={() => goTo(data.logicalToday)}>
            오늘로
          </Button>
        )}
      </header>
      {!isToday && <p className="-mt-2 text-sm text-amber-600">지난 날짜를 보고 있어요. 여기서 남기는 기록은 이 날짜로 저장돼요.</p>}

      <CheckInCard date={data.date} checkIn={data.checkIn} />
      <TasksCard view={data} />
      <QuickLogCard date={data.date} goals={data.goals} />
      <LogsCard logs={data.logs} goals={data.goals} />
      <DueCard view={data} />
    </div>
  )
}

function CheckInCard({ date, checkIn }: { date: string; checkIn: CheckIn | null }) {
  const [open, setOpen] = useState(false)
  const [weight, setWeight] = useState('')
  const [sleep, setSleep] = useState('')
  const [memo, setMemo] = useState('')

  useEffect(() => {
    setWeight(checkIn?.weightKg?.toString() ?? '')
    setSleep(checkIn?.sleepHours?.toString() ?? '')
    setMemo(checkIn?.memo ?? '')
  }, [checkIn, date])

  const save = useMutation({
    mutationFn: (next: Partial<CheckIn>) =>
      api('PUT', `/api/check-ins/${date}`, {
        condition: checkIn?.condition ?? null,
        sleepHours: checkIn?.sleepHours ?? null,
        weightKg: checkIn?.weightKg ?? null,
        memo: checkIn?.memo ?? null,
        ...next,
      }),
  })

  const num = (s: string) => (s.trim() === '' ? null : Number(s))

  return (
    <Card title="컨디션" action={<button className="text-sm text-slate-400" onClick={() => setOpen(!open)}>{open ? '접기' : '체중·수면·메모'}</button>}>
      <div className="grid grid-cols-3 gap-2">
        {CONDITIONS.map((c) => {
          const active = checkIn?.condition === c.value
          return (
            <button
              key={c.value}
              aria-pressed={active}
              className={`rounded-xl py-3 text-sm ${active ? 'bg-indigo-600 text-white' : 'bg-slate-100 dark:bg-slate-800'}`}
              onClick={() => save.mutate({ condition: active ? null : c.value })}
            >
              <span className="block text-2xl">{c.emoji}</span>
              {c.label}
            </button>
          )
        })}
      </div>
      {open && (
        <form
          className="mt-3 grid grid-cols-2 gap-2"
          onSubmit={(e) => {
            e.preventDefault()
            save.mutate({ weightKg: num(weight), sleepHours: num(sleep), memo: memo.trim() || null })
          }}
        >
          <label className="text-sm">
            체중(kg)
            <input className="mt-1 w-full" inputMode="decimal" value={weight} onChange={(e) => setWeight(e.target.value)} />
          </label>
          <label className="text-sm">
            수면(시간)
            <input className="mt-1 w-full" inputMode="decimal" value={sleep} onChange={(e) => setSleep(e.target.value)} />
          </label>
          <input className="col-span-2" placeholder="메모" value={memo} onChange={(e) => setMemo(e.target.value)} />
          <Button className="col-span-2" disabled={save.isPending}>
            저장
          </Button>
        </form>
      )}
    </Card>
  )
}

function TasksCard({ view }: { view: TodayView }) {
  const [adding, setAdding] = useState(false)
  const [showRest, setShowRest] = useState(false)
  const goalTitle = (id: number | null) => view.goals.find((g) => g.id === id)?.title

  const toggle = useMutation({
    mutationFn: (t: Task) => api('PATCH', `/api/tasks/${t.id}`, { version: t.version, status: t.status === 'DONE' ? 'TODO' : 'DONE' }),
  })

  // 컨디션이 나쁜 날은 가장 중요한 할 일 하나만 펼친다.
  const bad = view.checkIn?.condition === 'BAD'
  const firstTodo = view.tasks.find((t) => t.status === 'TODO')
  const visible = bad && !showRest && firstTodo ? [firstTodo] : view.tasks
  const hidden = view.tasks.length - visible.length

  return (
    <Card title="할 일" action={<Button variant="ghost" onClick={() => setAdding(!adding)}>+ 할 일</Button>}>
      {adding && <AddTaskForm date={view.date} goals={view.goals} onDone={() => setAdding(false)} />}
      {bad && firstTodo && !showRest && <p className="mb-2 text-sm text-slate-500">오늘은 하나만 해도 충분해요.</p>}
      {view.tasks.length === 0 ? (
        <Empty>이번 주 할 일을 추가해 보세요.</Empty>
      ) : (
        <ul className="divide-y divide-slate-100 dark:divide-slate-800">
          {visible.map((t) => (
            <li key={t.id} className="flex items-center gap-3 py-2">
              <input type="checkbox" className="size-5" checked={t.status === 'DONE'} onChange={() => toggle.mutate(t)} aria-label={t.title} />
              <span className={t.status === 'DONE' ? 'text-slate-400 line-through' : ''}>{t.title}</span>
              {goalTitle(t.goalId) && <span className="ml-auto rounded-full bg-slate-100 px-2 py-0.5 text-xs text-slate-500 dark:bg-slate-800">{goalTitle(t.goalId)}</span>}
            </li>
          ))}
        </ul>
      )}
      {hidden > 0 && (
        <button className="mt-2 text-sm text-slate-400" onClick={() => setShowRest(true)}>
          나머지 {hidden}개 보기
        </button>
      )}
    </Card>
  )
}

function AddTaskForm({ date, goals, onDone }: { date: string; goals: Goal[]; onDone: () => void }) {
  const [title, setTitle] = useState('')
  const [goalId, setGoalId] = useState('')
  const [onlyToday, setOnlyToday] = useState(true)
  const create = useMutation({
    mutationFn: () =>
      api('POST', '/api/tasks', {
        kind: 'PLAN',
        title,
        goalId: goalId ? Number(goalId) : null,
        date: onlyToday ? date : null,
        weekStart: null,
      }),
    onSuccess: onDone,
  })
  return (
    <form
      className="mb-3 space-y-2 rounded-xl bg-slate-50 p-3 dark:bg-slate-800/50"
      onSubmit={(e) => {
        e.preventDefault()
        if (title.trim()) create.mutate()
      }}
    >
      <input autoFocus className="w-full" placeholder="예: 백준 2문제" value={title} onChange={(e) => setTitle(e.target.value)} />
      <div className="flex flex-wrap items-center gap-2">
        <select value={goalId} onChange={(e) => setGoalId(e.target.value)}>
          <option value="">목표 없음</option>
          {goals.map((g) => (
            <option key={g.id} value={g.id}>
              {g.title}
            </option>
          ))}
        </select>
        <label className="flex items-center gap-1 text-sm">
          <input type="checkbox" checked={onlyToday} onChange={(e) => setOnlyToday(e.target.checked)} />이 날짜에만
        </label>
        <Button className="ml-auto" disabled={!title.trim() || create.isPending}>
          추가
        </Button>
      </div>
    </form>
  )
}

function QuickLogCard({ date, goals }: { date: string; goals: Goal[] }) {
  const [draft, setDraft] = useState<Draft>(() => loadDraft())
  const [failed, setFailed] = useState(false)
  const goal = goals.find((g) => g.id === draft.goalId)
  const metric = goal?.metricType

  const update = (patch: Partial<Draft>) => {
    const next = { ...draft, ...patch }
    setDraft(next)
    saveDraft(next)
  }

  const save = useMutation({
    mutationFn: () => {
      const n = draft.value.trim() === '' ? null : Number(draft.value)
      return api<Log>('POST', '/api/logs', {
        clientId: draft.clientId,
        date,
        goalId: draft.goalId,
        text: draft.text,
        minutes: metric === 'MINUTES' || (!goal && n != null) ? n : null,
        count: metric === 'COUNT' ? n : null,
      })
    },
    onSuccess: () => {
      setFailed(false)
      setDraft(clearDraft(draft.goalId))
    },
    onError: (e) => {
      // 네트워크 오류면 초안(clientId 포함)을 그대로 두고 다시 보낼 수 있게 한다.
      if (e instanceof ApiError && e.status === 0) setFailed(true)
    },
  })

  const canSave = (metric === 'DAYS' || !metric ? true : draft.value.trim() !== '') && (draft.goalId != null || draft.text.trim() !== '')

  return (
    <Card title="한 줄 기록">
      <form
        className="space-y-2"
        onSubmit={(e) => {
          e.preventDefault()
          if (canSave) save.mutate()
        }}
      >
        <div className="flex gap-2">
          <select className="min-w-0 flex-1" value={draft.goalId ?? ''} onChange={(e) => update({ goalId: e.target.value ? Number(e.target.value) : null, value: '' })}>
            <option value="">목표 없이</option>
            {goals.map((g) => (
              <option key={g.id} value={g.id}>
                {g.title}
              </option>
            ))}
          </select>
          {metric !== 'DAYS' && (
            <div className="flex w-28 items-center gap-1">
              <input className="w-full" inputMode="numeric" placeholder="0" value={draft.value} onChange={(e) => update({ value: e.target.value.replace(/[^0-9]/g, '') })} />
              <span className="text-sm text-slate-500">{metric ? METRIC_UNIT[metric] : '분'}</span>
            </div>
          )}
        </div>
        <div className="flex gap-2">
          <input className="min-w-0 flex-1" placeholder="메모 (예: 러닝 5km)" value={draft.text} onChange={(e) => update({ text: e.target.value })} />
          <Button disabled={!canSave || save.isPending}>저장</Button>
        </div>
        {failed && (
          <p className="text-sm text-rose-600">
            저장 안 됨 ·{' '}
            <button type="button" className="underline" onClick={() => save.mutate()}>
              다시 시도
            </button>
          </p>
        )}
      </form>
    </Card>
  )
}

function LogsCard({ logs, goals }: { logs: Log[]; goals: Goal[] }) {
  const remove = useMutation({ mutationFn: (id: number) => api('DELETE', `/api/logs/${id}`) })
  const label = (l: Log) => {
    const g = goals.find((x) => x.id === l.goalId)
    const value = l.minutes != null ? `${l.minutes}분` : l.count != null ? `${l.count}개` : ''
    return [g?.title, value].filter(Boolean).join(' · ')
  }
  return (
    <Card title={`기록 ${logs.length}개`}>
      {logs.length === 0 ? (
        <Empty>아직 기록이 없어요.</Empty>
      ) : (
        <ul className="divide-y divide-slate-100 dark:divide-slate-800">
          {logs.map((l) => (
            <li key={l.id} className="flex items-center gap-2 py-2 text-sm">
              <span className="font-medium">{label(l) || '기록'}</span>
              <span className="truncate text-slate-500">{l.text}</span>
              <button aria-label="기록 삭제" className="ml-auto px-2 text-slate-400" onClick={() => remove.mutate(l.id)}>
                🗑
              </button>
            </li>
          ))}
        </ul>
      )}
    </Card>
  )
}

function DueCard({ view }: { view: TodayView }) {
  if (view.dueProblems.length === 0 && view.dueQuestions.length === 0) return null
  return (
    <Card title="복습 예정">
      <ul className="space-y-1 text-sm">
        {view.dueProblems.map((p) => (
          <li key={`p${p.id}`}>
            <Link className="hover:underline" to={`/records?tab=algo&problem=${p.id}`}>
              🧩 {p.bojId} {p.title}
            </Link>
          </li>
        ))}
        {view.dueQuestions.map((q) => (
          <li key={`q${q.id}`}>
            <Link className="hover:underline" to={`/records?tab=cs&question=${q.id}`}>
              💬 [{FIELD_LABEL[q.field]}] {q.question}
            </Link>
          </li>
        ))}
      </ul>
    </Card>
  )
}
