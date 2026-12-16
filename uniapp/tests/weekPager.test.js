import test from 'node:test'
import assert from 'node:assert/strict'
import { weekPagerSwipe, shiftPagerWeek, WEEK_PAGER_CENTER } from '../src/services/weekPager.js'

const ymd = date => `${date.getFullYear()}-${String(date.getMonth()+1).padStart(2,'0')}-${String(date.getDate()).padStart(2,'0')}`

test('week swipe supports previous weeks and recenters before the next gesture', () => {
  const selected = new Date('2026-12-16T12:00:00')
  const previous = weekPagerSwipe(selected, 0)
  assert.equal(ymd(previous.date), '2026-12-09')
  assert.equal(previous.current, WEEK_PAGER_CENTER)
  assert.equal(previous.moved, true)

  const next = weekPagerSwipe(previous.date, 2)
  assert.equal(ymd(next.date), '2026-12-16')
  assert.equal(next.current, WEEK_PAGER_CENTER)
})

test('arrow navigation shifts exactly one week and today can rebase from any week', () => {
  const selected = new Date('2026-12-16T12:00:00')
  const earlier = shiftPagerWeek(selected, -1)
  assert.equal(ymd(earlier), '2026-12-09')
  const today = new Date('2026-12-16T12:00:00')
  assert.equal(ymd(today), '2026-12-16')
  assert.equal(WEEK_PAGER_CENTER, 1)
})

test('center swipe is a no-op and malformed slide indices cannot move the week', () => {
  const selected = new Date('2026-12-16T12:00:00')
  assert.equal(weekPagerSwipe(selected, 1).moved, false)
  assert.equal(weekPagerSwipe(selected, 7).moved, false)
  assert.equal(ymd(weekPagerSwipe(selected, 1).date), '2026-12-16')
})

test('a delayed swiper callback from before an arrow or today rebase is ignored', () => {
  const selected = new Date('2026-12-16T12:00:00')
  const stale = weekPagerSwipe(selected, 0, 4, 5)
  assert.equal(stale.moved, false)
  assert.equal(stale.stale, true)
  assert.equal(ymd(stale.date), '2026-12-16')

  const currentGesture = weekPagerSwipe(selected, 0, 5, 5)
  assert.equal(currentGesture.moved, true)
  assert.equal(ymd(currentGesture.date), '2026-12-09')
})
