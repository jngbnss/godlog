import { MutationCache, QueryCache, QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { useEffect, useState } from 'react'
import { NavLink, Navigate, Route, Routes, useLocation, useNavigate } from 'react-router'
import { ApiError, logout, setUnauthorizedHandler } from './api/client'
import { ToastProvider, useToast } from './components/ui'
import LoginPage from './pages/LoginPage'
import RecordsPage from './pages/RecordsPage'
import TodayPage from './pages/TodayPage'
import WeekPage from './pages/WeekPage'

function useQueryClient() {
  const toast = useToast()
  const [client] = useState(() => {
    const qc: QueryClient = new QueryClient({
      defaultOptions: {
        queries: { retry: (n, e) => !(e instanceof ApiError && e.status > 0) && n < 2, staleTime: 10_000 },
      },
      queryCache: new QueryCache({
        onError: (e) => {
          if (e instanceof ApiError && e.status !== 401) toast(e.message)
        },
      }),
      mutationCache: new MutationCache({
        onError: (e) => {
          if (!(e instanceof ApiError) || e.status === 401) return
          if (e.code === 'ALREADY_CARRIED') return // 이미 이월됨: 성공으로 본다
          toast(e.message)
          if (e.code === 'VERSION_CONFLICT') qc.invalidateQueries()
        },
        onSettled: () => qc.invalidateQueries(),
      }),
    })
    return qc
  })
  return client
}

const NAV = [
  { to: '/', label: '오늘', icon: '☀️' },
  { to: '/week', label: '이번 주', icon: '📅' },
  { to: '/records', label: '기록실', icon: '📚' },
]

function Shell() {
  const navigate = useNavigate()
  const location = useLocation()
  const queryClient = useQueryClient()

  useEffect(() => {
    setUnauthorizedHandler(() => {
      if (window.location.pathname !== '/login') {
        navigate(`/login?next=${encodeURIComponent(window.location.pathname + window.location.search)}`)
      }
    })
  }, [navigate])

  if (location.pathname === '/login') {
    return (
      <QueryClientProvider client={queryClient}>
        <LoginPage />
      </QueryClientProvider>
    )
  }

  return (
    <QueryClientProvider client={queryClient}>
      <div className="md:flex">
        <nav className="fixed inset-x-0 bottom-0 z-30 flex border-t border-slate-200 bg-white/95 backdrop-blur md:sticky md:top-0 md:h-screen md:w-44 md:flex-col md:border-t-0 md:border-r md:p-3 dark:border-slate-800 dark:bg-slate-900/95">
          <div className="hidden px-3 py-4 text-lg font-bold md:block">godlog</div>
          {NAV.map((n) => (
            <NavLink
              key={n.to}
              to={n.to}
              end={n.to === '/'}
              className={({ isActive }) =>
                `flex flex-1 flex-col items-center gap-0.5 py-2 text-xs md:flex-none md:flex-row md:gap-2 md:rounded-lg md:px-3 md:text-sm ${
                  isActive ? 'font-semibold text-indigo-600 md:bg-indigo-50 dark:text-indigo-400 md:dark:bg-slate-800' : 'text-slate-500'
                }`
              }
            >
              <span aria-hidden>{n.icon}</span>
              {n.label}
            </NavLink>
          ))}
          <button
            className="hidden px-3 py-2 text-left text-sm text-slate-400 md:mt-auto md:block"
            onClick={async () => {
              await logout()
              queryClient.clear()
              navigate('/login')
            }}
          >
            로그아웃
          </button>
        </nav>
        <main className="mx-auto w-full max-w-3xl px-4 pt-4 pb-24 md:pb-8">
          <Routes>
            <Route path="/" element={<TodayPage />} />
            <Route path="/week" element={<WeekPage />} />
            <Route path="/records" element={<RecordsPage />} />
            <Route path="*" element={<Navigate to="/" replace />} />
          </Routes>
        </main>
      </div>
    </QueryClientProvider>
  )
}

export default function App() {
  return (
    <ToastProvider>
      <Shell />
    </ToastProvider>
  )
}
