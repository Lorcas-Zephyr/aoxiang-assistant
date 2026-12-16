import { shiftDate } from './scheduleMath.js'

export const WEEK_PAGER_CENTER = 1

export function weekPagerDelta(index) {
  const current = Number(index)
  return Number.isInteger(current) && current >= 0 && current <= 2
    ? current - WEEK_PAGER_CENTER
    : 0
}

export function shiftPagerWeek(date, weeks) {
  return shiftDate(date, Number(weeks) * 7)
}

export function weekPagerSwipe(date, index, eventRevision, currentRevision) {
  if (eventRevision != null && Number(eventRevision) !== Number(currentRevision)) {
    return { date: new Date(date), current: WEEK_PAGER_CENTER, moved: false, stale: true }
  }
  const delta = weekPagerDelta(index)
  return { date: shiftPagerWeek(date, delta), current: WEEK_PAGER_CENTER, moved: delta !== 0, stale: false }
}
