import { dateKey, entriesForDate, selectedSemester, shiftDate } from './scheduleMath.js'
import { gradeStats } from './syncDiff.js'

// Only the strings visible on a form are shared with its extension. Keep a
// rolling week so that midnight refreshes also work when the UI is closed.
export function cardSnapshot(state, today = new Date()) {
  const { gpa, weighted } = gradeStats(state)
  const days = []
  for (let i = 0; i < 8; i++) {
    const date = shiftDate(today, i)
    const rows = entriesForDate(state, date, selectedSemester(state, date))
    days.push({ date: dateKey(date), lines: rows.slice(0, 3).map(row =>
      [row.startTime, row.name, row.location].filter(Boolean).join('  ').slice(0, 32)) })
  }
  return JSON.stringify({ gpa, weighted, electricity: String(state.electricity.balance ?? '—'),
    network: String(state.networkFee.balance ?? '—'), days })
}
