import { useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router'
import { login } from '../api/client'
import { Button } from '../components/ui'

export default function LoginPage() {
  const navigate = useNavigate()
  const [params] = useSearchParams()
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [remember, setRemember] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  const next = params.get('next')
  const target = next && next.startsWith('/') && !next.startsWith('//') ? next : '/'

  async function submit(e: React.FormEvent) {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      await login(username, password, remember)
      navigate(target, { replace: true })
    } catch {
      setError('아이디 또는 비밀번호가 틀렸어요')
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="flex min-h-screen items-center justify-center p-4">
      <form onSubmit={submit} className="w-full max-w-sm space-y-3 rounded-2xl bg-white p-6 shadow-sm ring-1 ring-slate-200 dark:bg-slate-900 dark:ring-slate-800">
        <h1 className="text-xl font-bold">godlog</h1>
        <input className="w-full" placeholder="아이디" autoComplete="username" value={username} onChange={(e) => setUsername(e.target.value)} />
        <input className="w-full" type="password" placeholder="비밀번호" autoComplete="current-password" value={password} onChange={(e) => setPassword(e.target.value)} />
        <label className="flex items-center gap-2 text-sm">
          <input type="checkbox" checked={remember} onChange={(e) => setRemember(e.target.checked)} />
          로그인 유지
        </label>
        {error && <p className="text-sm text-rose-600">{error}</p>}
        <Button className="w-full" disabled={busy || !username || !password}>
          로그인
        </Button>
      </form>
    </div>
  )
}
