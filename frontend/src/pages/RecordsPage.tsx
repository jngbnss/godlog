import { useMutation, useQuery } from '@tanstack/react-query'
import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router'
import { api } from '../api/client'
import {
  CS_RESULT_LABEL,
  FIELD_LABEL,
  RESULT_LABEL,
  type Attempt,
  type AttemptResult,
  type CsField,
  type CsQuestion,
  type CsResult,
  type CsReview,
  type Importance,
  type Problem,
  type TagStat,
  type TodayView,
} from '../api/types'
import { Button, Card, Empty, Sheet } from '../components/ui'

export default function RecordsPage() {
  const [params, setParams] = useSearchParams()
  const tab = params.get('tab') === 'cs' ? 'cs' : 'algo'
  return (
    <div className="space-y-4">
      <div className="flex gap-2">
        {(['algo', 'cs'] as const).map((t) => (
          <button
            key={t}
            className={`rounded-full px-4 py-1.5 text-sm ${tab === t ? 'bg-indigo-600 text-white' : 'bg-slate-100 dark:bg-slate-800'}`}
            onClick={() => setParams({ tab: t })}
          >
            {t === 'algo' ? '알고리즘' : 'CS'}
          </button>
        ))}
      </div>
      {tab === 'algo' ? <AlgorithmTab /> : <CsTab />}
    </div>
  )
}

function useLogicalToday() {
  return useQuery({ queryKey: ['today', null], queryFn: () => api<TodayView>('GET', '/api/today') }).data?.logicalToday
}

const RESULTS = Object.keys(RESULT_LABEL) as AttemptResult[]

function AlgorithmTab() {
  const [params, setParams] = useSearchParams()
  const today = useLogicalToday()
  const [dueOnly, setDueOnly] = useState(false)
  const [tag, setTag] = useState('')
  const problems = useQuery({
    queryKey: ['problems', tag, dueOnly],
    queryFn: () => api<Problem[]>('GET', `/api/problems?due=${dueOnly}${tag ? `&tag=${encodeURIComponent(tag)}` : ''}`),
  })
  const stats = useQuery({ queryKey: ['tagStats'], queryFn: () => api<TagStat[]>('GET', '/api/problems/stats/tags') })
  const openId = params.get('problem')

  const [form, setForm] = useState({ bojId: '', title: '', tags: '', result: 'SELF' as AttemptResult, minutes: '', memo: '' })
  const save = useMutation({
    mutationFn: async () => {
      const problem = await api<Problem>('POST', '/api/problems', {
        bojId: Number(form.bojId),
        title: form.title || null,
        tags: form.tags.split(',').map((t) => t.trim()).filter(Boolean),
      })
      await api('POST', `/api/problems/${problem.id}/attempts`, {
        date: today,
        result: form.result,
        minutes: form.minutes ? Number(form.minutes) : null,
        memo: form.memo || null,
      })
    },
    onSuccess: () => setForm({ bojId: '', title: '', tags: '', result: 'SELF', minutes: '', memo: '' }),
  })

  return (
    <>
      <Card title="오늘 푼 문제 기록">
        <form
          className="grid grid-cols-2 gap-2 md:grid-cols-4"
          onSubmit={(e) => {
            e.preventDefault()
            if (form.bojId && today) save.mutate()
          }}
        >
          <input inputMode="numeric" placeholder="백준 번호" value={form.bojId} onChange={(e) => setForm({ ...form, bojId: e.target.value.replace(/[^0-9]/g, '') })} />
          <input className="md:col-span-3" placeholder="제목(처음 한 번만)" value={form.title} onChange={(e) => setForm({ ...form, title: e.target.value })} />
          <input className="col-span-2" placeholder="태그: 구현, 시뮬레이션" value={form.tags} onChange={(e) => setForm({ ...form, tags: e.target.value })} />
          <select value={form.result} onChange={(e) => setForm({ ...form, result: e.target.value as AttemptResult })}>
            {RESULTS.map((r) => (
              <option key={r} value={r}>
                {RESULT_LABEL[r]}
              </option>
            ))}
          </select>
          <input inputMode="numeric" placeholder="걸린 시간(분)" value={form.minutes} onChange={(e) => setForm({ ...form, minutes: e.target.value.replace(/[^0-9]/g, '') })} />
          <input className="col-span-2 md:col-span-3" placeholder="메모(막힌 곳, 실수)" value={form.memo} onChange={(e) => setForm({ ...form, memo: e.target.value })} />
          <Button disabled={!form.bojId || save.isPending}>저장</Button>
        </form>
      </Card>

      <Card
        title="문제 목록"
        action={
          <div className="flex items-center gap-2 text-sm">
            <input className="w-24 py-1" placeholder="태그" value={tag} onChange={(e) => setTag(e.target.value)} />
            <label className="flex items-center gap-1">
              <input type="checkbox" checked={dueOnly} onChange={(e) => setDueOnly(e.target.checked)} />
              복습 예정만
            </label>
          </div>
        }
      >
        {(problems.data ?? []).length === 0 ? (
          <Empty>기록한 문제가 없어요.</Empty>
        ) : (
          <ul className="divide-y divide-slate-100 dark:divide-slate-800">
            {problems.data!.map((p) => (
              <li key={p.id}>
                <button className="flex w-full items-center gap-2 py-2 text-left text-sm" onClick={() => setParams({ tab: 'algo', problem: String(p.id) })}>
                  <span className="w-14 font-mono">{p.bojId}</span>
                  <span className="flex-1 truncate">{p.title}</span>
                  <span className="hidden text-xs text-slate-400 md:inline">{p.tags.join(', ')}</span>
                  {p.lastResult && <span className="text-xs">{RESULT_LABEL[p.lastResult]}</span>}
                  <span className={`w-20 text-right text-xs ${today && p.nextReviewDate && p.nextReviewDate <= today ? 'font-semibold text-amber-600' : 'text-slate-400'}`}>{p.nextReviewDate ?? '-'}</span>
                </button>
              </li>
            ))}
          </ul>
        )}
      </Card>

      <Card title="태그별 결과">
        {(stats.data ?? []).length === 0 ? (
          <Empty>태그를 달면 유형별 약점이 보여요.</Empty>
        ) : (
          <table className="w-full text-sm">
            <thead className="text-xs text-slate-400">
              <tr>
                <th className="text-left">태그</th>
                <th>전체</th>
                <th>혼자</th>
                <th>힌트</th>
                <th>해설</th>
                <th>실패</th>
              </tr>
            </thead>
            <tbody className="text-center">
              {stats.data!.map((s) => (
                <tr key={s.tag}>
                  <td className="py-1 text-left">{s.tag}</td>
                  <td>{s.total}</td>
                  <td>{s.self}</td>
                  <td>{s.hint}</td>
                  <td>{s.editorial}</td>
                  <td>{s.fail}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </Card>

      {openId && <ProblemSheet id={Number(openId)} today={today} onClose={() => setParams({ tab: 'algo' })} />}
    </>
  )
}

function ProblemSheet({ id, today, onClose }: { id: number; today?: string; onClose: () => void }) {
  const view = useQuery({ queryKey: ['problem', id], queryFn: () => api<{ problem: Problem; attempts: Attempt[] }>('GET', `/api/problems/${id}`) })
  const [result, setResult] = useState<AttemptResult>('SELF')
  const [minutes, setMinutes] = useState('')
  const [memo, setMemo] = useState('')
  const add = useMutation({
    mutationFn: () => api('POST', `/api/problems/${id}/attempts`, { date: today, result, minutes: minutes ? Number(minutes) : null, memo: memo || null }),
    onSuccess: () => {
      setMinutes('')
      setMemo('')
    },
  })
  const p = view.data?.problem
  return (
    <Sheet title={p ? `${p.bojId} ${p.title}` : '문제'} onClose={onClose}>
      {p && (
        <div className="space-y-3 text-sm">
          <p>
            <a className="text-indigo-600 underline" href={`https://www.acmicpc.net/problem/${p.bojId}`} target="_blank" rel="noreferrer">
              백준에서 열기
            </a>{' '}
            · 다음 복습 {p.nextReviewDate ?? '-'} · 태그 {p.tags.join(', ') || '없음'}
          </p>
          <form
            className="flex flex-wrap gap-2"
            onSubmit={(e) => {
              e.preventDefault()
              if (today) add.mutate()
            }}
          >
            <select value={result} onChange={(e) => setResult(e.target.value as AttemptResult)}>
              {RESULTS.map((r) => (
                <option key={r} value={r}>
                  {RESULT_LABEL[r]}
                </option>
              ))}
            </select>
            <input className="w-24" inputMode="numeric" placeholder="분" value={minutes} onChange={(e) => setMinutes(e.target.value.replace(/[^0-9]/g, ''))} />
            <input className="min-w-0 flex-1" placeholder="메모" value={memo} onChange={(e) => setMemo(e.target.value)} />
            <Button disabled={add.isPending}>다시 풀기 기록</Button>
          </form>
          <ul className="divide-y divide-slate-100 dark:divide-slate-800">
            {view.data!.attempts.map((a) => (
              <li key={a.id} className="py-2">
                <span className="font-medium">{a.date}</span> · {RESULT_LABEL[a.result]}
                {a.minutes != null && ` · ${a.minutes}분`}
                {a.memo && <p className="text-slate-500">{a.memo}</p>}
              </li>
            ))}
          </ul>
        </div>
      )}
    </Sheet>
  )
}

const FIELDS = Object.keys(FIELD_LABEL) as CsField[]
const CS_RESULTS = Object.keys(CS_RESULT_LABEL) as CsResult[]

function CsTab() {
  const [params, setParams] = useSearchParams()
  const [field, setField] = useState<CsField | ''>('')
  const questions = useQuery({ queryKey: ['csQuestions', field], queryFn: () => api<CsQuestion[]>('GET', `/api/cs-questions${field ? `?field=${field}` : ''}`) })
  const [form, setForm] = useState({ field: 'NETWORK' as CsField, question: '', importance: 'S' as Importance, parentId: '' })
  const create = useMutation({
    mutationFn: () => api('POST', '/api/cs-questions', { ...form, parentId: form.parentId ? Number(form.parentId) : null }),
    onSuccess: () => setForm({ ...form, question: '', parentId: '' }),
  })
  const openId = params.get('question')
  const all = questions.data ?? []

  // 부모 아래에 자식을 들여쓰기로 붙인 평면 목록
  const ordered: { q: CsQuestion; depth: number }[] = []
  const visit = (parentId: number | null, depth: number) => {
    for (const q of all.filter((x) => x.parentId === parentId)) {
      ordered.push({ q, depth })
      visit(q.id, depth + 1)
    }
  }
  visit(null, 0)
  // 필터 때문에 부모가 목록에 없으면 최상위로 보여준다.
  for (const q of all) if (!ordered.some((o) => o.q.id === q.id)) ordered.push({ q, depth: 0 })

  return (
    <>
      <Card title="질문 추가">
        <form
          className="grid grid-cols-2 gap-2 md:grid-cols-4"
          onSubmit={(e) => {
            e.preventDefault()
            if (form.question.trim()) create.mutate()
          }}
        >
          <select value={form.field} onChange={(e) => setForm({ ...form, field: e.target.value as CsField, parentId: '' })}>
            {FIELDS.map((f) => (
              <option key={f} value={f}>
                {FIELD_LABEL[f]}
              </option>
            ))}
          </select>
          <select value={form.importance} onChange={(e) => setForm({ ...form, importance: e.target.value as Importance })}>
            <option value="S">중요도 S</option>
            <option value="A">중요도 A</option>
            <option value="B">중요도 B</option>
          </select>
          <select className="col-span-2" value={form.parentId} onChange={(e) => setForm({ ...form, parentId: e.target.value })}>
            <option value="">최상위 질문</option>
            {all
              .filter((q) => q.field === form.field)
              .map((q) => (
                <option key={q.id} value={q.id}>
                  ↳ {q.question}
                </option>
              ))}
          </select>
          <input className="col-span-2 md:col-span-3" placeholder="예: TCP와 UDP의 차이는?" value={form.question} onChange={(e) => setForm({ ...form, question: e.target.value })} />
          <Button disabled={!form.question.trim() || create.isPending}>추가</Button>
        </form>
      </Card>

      <Card
        title="질문 목록"
        action={
          <select className="py-1 text-sm" value={field} onChange={(e) => setField(e.target.value as CsField | '')}>
            <option value="">전체 분야</option>
            {FIELDS.map((f) => (
              <option key={f} value={f}>
                {FIELD_LABEL[f]}
              </option>
            ))}
          </select>
        }
      >
        {ordered.length === 0 ? (
          <Empty>면접 질문을 하나 추가해 보세요.</Empty>
        ) : (
          <ul>
            {ordered.map(({ q, depth }) => (
              <li key={q.id}>
                <button className="flex w-full items-center gap-2 py-1.5 text-left text-sm" style={{ paddingLeft: depth * 16 }} onClick={() => setParams({ tab: 'cs', question: String(q.id) })}>
                  {depth > 0 && <span className="text-slate-300">↳</span>}
                  <span className="rounded bg-slate-100 px-1 text-xs dark:bg-slate-800">{q.importance}</span>
                  <span className="flex-1">{q.question}</span>
                  <span className="text-xs tracking-tighter text-indigo-500" aria-label={`이해도 ${q.understanding}`}>
                    {'●'.repeat(q.understanding)}
                    {'○'.repeat(3 - q.understanding)}
                  </span>
                </button>
              </li>
            ))}
          </ul>
        )}
      </Card>

      {openId && <QuestionSheet id={Number(openId)} onClose={() => setParams({ tab: 'cs' })} />}
    </>
  )
}

function QuestionSheet({ id, onClose }: { id: number; onClose: () => void }) {
  const today = useLogicalToday()
  const view = useQuery({ queryKey: ['csQuestion', id], queryFn: () => api<{ question: CsQuestion; reviews: CsReview[] }>('GET', `/api/cs-questions/${id}`) })
  const q = view.data?.question
  const [note, setNote] = useState('')
  const [memo, setMemo] = useState('')
  useEffect(() => setNote(q?.note ?? ''), [q?.note])

  const patch = useMutation({ mutationFn: (body: object) => api('PATCH', `/api/cs-questions/${id}`, body) })
  const review = useMutation({
    mutationFn: (result: CsResult) => api('POST', `/api/cs-questions/${id}/reviews`, { date: today, result, memo: memo || null }),
    onSuccess: () => setMemo(''),
  })

  return (
    <Sheet title={q?.question ?? '질문'} onClose={onClose}>
      {q && (
        <div className="space-y-3 text-sm">
          <div className="flex items-center gap-2">
            <span className="text-slate-500">이해도</span>
            {[1, 2, 3].map((n) => (
              <button key={n} className={`rounded-full px-3 py-1 ${q.understanding === n ? 'bg-indigo-600 text-white' : 'bg-slate-100 dark:bg-slate-800'}`} onClick={() => patch.mutate({ understanding: n })}>
                {n}
              </button>
            ))}
            <span className="ml-auto text-xs text-slate-400">다음 복습 {q.nextReviewDate ?? '-'}</span>
          </div>
          <textarea className="h-40 w-full" placeholder="내 말로 정리한 답, 꼬리질문, 참고 링크" value={note} onChange={(e) => setNote(e.target.value)} />
          <Button variant="ghost" disabled={note === (q.note ?? '') || patch.isPending} onClick={() => patch.mutate({ note })}>
            노트 저장
          </Button>
          <div className="rounded-xl bg-slate-50 p-3 dark:bg-slate-800/50">
            <p className="mb-2 text-slate-500">오늘 설명해 봤나요?</p>
            <input className="mb-2 w-full" placeholder="메모(막힌 부분)" value={memo} onChange={(e) => setMemo(e.target.value)} />
            <div className="grid grid-cols-3 gap-2">
              {CS_RESULTS.map((r) => (
                <Button key={r} variant={r === 'FAIL' ? 'danger' : r === 'GOOD' ? 'primary' : 'ghost'} disabled={!today || review.isPending} onClick={() => review.mutate(r)}>
                  {CS_RESULT_LABEL[r]}
                </Button>
              ))}
            </div>
          </div>
          <ul className="divide-y divide-slate-100 dark:divide-slate-800">
            {view.data!.reviews.map((r) => (
              <li key={r.id} className="py-2">
                {r.date} · {CS_RESULT_LABEL[r.result]}
                {r.memo && <p className="text-slate-500">{r.memo}</p>}
              </li>
            ))}
          </ul>
        </div>
      )}
    </Sheet>
  )
}
