import { beforeEach, describe, expect, it } from 'vitest'
import { clearDraft, loadDraft, saveDraft } from './draft'

class MemoryStorage implements Storage {
  private map = new Map<string, string>()
  get length() {
    return this.map.size
  }
  clear() {
    this.map.clear()
  }
  getItem(key: string) {
    return this.map.get(key) ?? null
  }
  key(i: number) {
    return [...this.map.keys()][i] ?? null
  }
  removeItem(key: string) {
    this.map.delete(key)
  }
  setItem(key: string, value: string) {
    this.map.set(key, value)
  }
}

describe('draft', () => {
  let storage: MemoryStorage

  beforeEach(() => {
    storage = new MemoryStorage()
  })

  it('새로고침해도 같은 clientId로 다시 보낸다', () => {
    const draft = { ...loadDraft(storage), goalId: 3, value: '30', text: '러닝' }
    saveDraft(draft, storage)

    const reloaded = loadDraft(storage)

    expect(reloaded).toEqual(draft)
  })

  it('저장에 성공하면 새 clientId를 쓰고 목표는 유지한다', () => {
    const draft = { ...loadDraft(storage), goalId: 3, value: '30' }
    saveDraft(draft, storage)

    const next = clearDraft(3, storage)

    expect(next.clientId).not.toBe(draft.clientId)
    expect(next).toMatchObject({ goalId: 3, value: '', text: '' })
    expect(loadDraft(storage).clientId).toBe(next.clientId)
  })

  it('깨진 값이 있으면 새 초안으로 시작한다', () => {
    storage.setItem('godlog.draft', '{not json')

    expect(loadDraft(storage).clientId).toMatch(/[0-9a-f-]{36}/)
  })

  it('저장소를 못 쓰는 환경에서도 동작한다', () => {
    const broken = {
      getItem: () => {
        throw new Error('blocked')
      },
      setItem: () => {
        throw new Error('blocked')
      },
    } as unknown as Storage

    const draft = loadDraft(broken)
    expect(() => saveDraft(draft, broken)).not.toThrow()
  })
})
