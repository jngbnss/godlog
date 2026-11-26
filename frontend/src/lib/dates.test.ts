import { describe, expect, it } from 'vitest'
import { addDays, dday, shortDate } from './dates'

describe('dates', () => {
  it('월과 해를 넘겨 이동한다', () => {
    expect(addDays('2026-11-30', 2)).toBe('2026-12-02')
    expect(addDays('2026-12-28', 7)).toBe('2027-01-04')
    expect(addDays('2026-12-01', -1)).toBe('2026-11-30')
  })

  it('요일을 붙여 짧게 보여준다', () => {
    expect(shortDate('2026-12-02')).toBe('12/2 (수)')
  })

  it('마감까지 남은 날을 D-day로 보여준다', () => {
    expect(dday('2026-12-05', '2026-12-02')).toBe('D-3')
    expect(dday('2026-12-02', '2026-12-02')).toBe('D-day')
    expect(dday('2026-11-30', '2026-12-02')).toBe('D+2')
  })
})
