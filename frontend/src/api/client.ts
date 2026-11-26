export class ApiError extends Error {
  readonly status: number
  readonly code: string
  readonly errors?: { field: string; message: string }[]

  constructor(status: number, code: string, message: string, errors?: { field: string; message: string }[]) {
    super(message)
    this.status = status
    this.code = code
    this.errors = errors
  }
}

let onUnauthorized: () => void = () => {}

/** 401을 받으면 부를 함수(로그인 화면 이동). App에서 등록한다. */
export function setUnauthorizedHandler(handler: () => void) {
  onUnauthorized = handler
}

function csrfToken(): string | undefined {
  const raw = document.cookie
    .split('; ')
    .find((c) => c.startsWith('XSRF-TOKEN='))
    ?.slice('XSRF-TOKEN='.length)
  return raw ? decodeURIComponent(raw) : undefined
}

/** 로그인 직후 등으로 CSRF 쿠키가 없으면 GET 한 번으로 받아 둔다. */
async function ensureCsrf() {
  if (!csrfToken()) {
    await fetch('/api/auth/me', { credentials: 'same-origin' })
  }
}

async function send(method: string, path: string, body?: unknown, form?: URLSearchParams): Promise<Response> {
  const headers: Record<string, string> = {}
  if (method !== 'GET') {
    await ensureCsrf()
    const token = csrfToken()
    if (token) headers['X-XSRF-TOKEN'] = token
  }
  let payload: BodyInit | undefined
  if (form) {
    payload = form
  } else if (body !== undefined) {
    headers['Content-Type'] = 'application/json'
    payload = JSON.stringify(body)
  }
  return fetch(path, { method, headers, body: payload, credentials: 'same-origin' })
}

export async function api<T>(method: string, path: string, body?: unknown): Promise<T> {
  let res: Response
  try {
    res = await send(method, path, body)
    // CSRF 토큰이 바뀐 경우(로그인 직후) 한 번만 다시 시도한다.
    if (res.status === 403 && method !== 'GET') {
      document.cookie = 'XSRF-TOKEN=; Max-Age=0; path=/'
      res = await send(method, path, body)
    }
  } catch {
    throw new ApiError(0, 'NETWORK', '서버에 연결할 수 없어요')
  }
  if (res.status === 401) {
    onUnauthorized()
    throw new ApiError(401, 'UNAUTHORIZED', '로그인이 필요해요')
  }
  if (!res.ok) {
    let problem: { code?: string; detail?: string; errors?: { field: string; message: string }[] } = {}
    try {
      problem = await res.json()
    } catch {
      // 본문 없는 오류
    }
    throw new ApiError(res.status, problem.code ?? 'ERROR', problem.detail ?? '문제가 생겼어요', problem.errors)
  }
  if (res.status === 204) return undefined as T
  return (await res.json()) as T
}

export async function login(username: string, password: string, remember: boolean): Promise<void> {
  const form = new URLSearchParams({ username, password })
  if (remember) form.set('remember-me', 'on')
  let res = await send('POST', '/api/auth/login', undefined, form)
  if (res.status === 403) {
    document.cookie = 'XSRF-TOKEN=; Max-Age=0; path=/'
    res = await send('POST', '/api/auth/login', undefined, form)
  }
  if (!res.ok) throw new ApiError(res.status, 'LOGIN_FAILED', '아이디 또는 비밀번호가 틀렸어요')
}

export async function logout(): Promise<void> {
  await send('POST', '/api/auth/logout')
}
