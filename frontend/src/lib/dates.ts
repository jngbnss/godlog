// 날짜 계산은 화면 이동용 단순 산술만 한다. "오늘"이 언제인지는 서버(logicalToday)가 정한다.

export function addDays(isoDate: string, days: number): string {
  const d = new Date(isoDate + 'T00:00:00Z')
  d.setUTCDate(d.getUTCDate() + days)
  return d.toISOString().slice(0, 10)
}

const WEEKDAYS = ['일', '월', '화', '수', '목', '금', '토']

export function weekday(isoDate: string): string {
  return WEEKDAYS[new Date(isoDate + 'T00:00:00Z').getUTCDay()]
}

/** 12/2 (수) */
export function shortDate(isoDate: string): string {
  const [, m, d] = isoDate.split('-')
  return `${Number(m)}/${Number(d)} (${weekday(isoDate)})`
}

/** 마감까지 남은 날. 지났으면 음수. */
export function daysUntil(isoDate: string, today: string): number {
  return Math.round((Date.parse(isoDate + 'T00:00:00Z') - Date.parse(today + 'T00:00:00Z')) / 86_400_000)
}

export function dday(isoDate: string, today: string): string {
  const n = daysUntil(isoDate, today)
  if (n === 0) return 'D-day'
  return n > 0 ? `D-${n}` : `D+${-n}`
}
