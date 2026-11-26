// 한 줄 기록 입력 중 내용을 브라우저에 임시 저장한다.
// clientId를 같이 저장해서, 응답이 유실된 뒤 새로고침하고 다시 보내도 서버에 기록이 하나만 남는다.

const KEY = 'godlog.draft'

export interface Draft {
  clientId: string
  goalId: number | null
  value: string
  text: string
}

export function newDraft(goalId: number | null = null): Draft {
  return { clientId: crypto.randomUUID(), goalId, value: '', text: '' }
}

export function loadDraft(storage: Storage | undefined = safeStorage()): Draft {
  try {
    const raw = storage?.getItem(KEY)
    if (raw) {
      const parsed = JSON.parse(raw) as Partial<Draft>
      if (typeof parsed.clientId === 'string' && parsed.clientId.length > 0) {
        return {
          clientId: parsed.clientId,
          goalId: typeof parsed.goalId === 'number' ? parsed.goalId : null,
          value: typeof parsed.value === 'string' ? parsed.value : '',
          text: typeof parsed.text === 'string' ? parsed.text : '',
        }
      }
    }
  } catch {
    // 깨진 값이나 접근 불가(사생활 보호 모드)는 새로 시작한다.
  }
  return newDraft()
}

export function saveDraft(draft: Draft, storage: Storage | undefined = safeStorage()) {
  try {
    storage?.setItem(KEY, JSON.stringify(draft))
  } catch {
    // 저장소를 못 써도 입력은 계속된다.
  }
}

/** 서버 저장에 성공한 뒤 부른다. 같은 목표를 유지한 새 초안(새 clientId)을 돌려준다. */
export function clearDraft(keepGoalId: number | null, storage: Storage | undefined = safeStorage()): Draft {
  const next = newDraft(keepGoalId)
  saveDraft(next, storage)
  return next
}

function safeStorage(): Storage | undefined {
  try {
    return window.localStorage
  } catch {
    return undefined
  }
}
