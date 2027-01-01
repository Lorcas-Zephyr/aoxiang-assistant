import test from 'node:test'
import assert from 'node:assert/strict'
import { pendingReminders, reconcileReminders } from '../src/services/reminders.js'

const now = Date.parse('2026-03-02T07:00')
function schedule() {
  const slot = {dayOfWeek:1, classSections:[1,2], repeatRule:'ODD'}
  return {
    preferences:{courseReminderEnabled:true, selectedSemesterId:'old', mattersEnabled:false},
    semesters:[{id:'old',startDate:'2025-09-01',endDate:'2026-01-01'},
      {id:'term',startDate:'2026-03-02',endDate:'2026-07-01'}],
    courses:[{id:'a',semesterId:'term',name:'数学',location:'教西',timeSlots:[slot,slot]},
      {id:'b',semesterId:'old',name:'旧课',timeSlots:[slot]}],
  }
}

test('course reminders follow actual semester, odd weeks, custom sections and lead time', () => {
  const state = schedule()
  const entries = pendingReminders(state, now)
  assert.equal(entries.length, 1)
  assert.equal(entries[0].at, Date.parse('2026-03-02T08:15'))
  assert.match(entries[0].content, /08:30.*数学.*教西/)
  assert.deepEqual(pendingReminders(state, Date.parse('2026-03-02T08:17')), [])
  state.preferences.courseReminderMinutes = 30
  state.semesters[1].sectionTimes = [{start:'09:05'}]
  assert.equal(pendingReminders(state, now)[0].at, Date.parse('2026-03-02T08:35'))
  state.semesters[1].endDate = '2026-03-08'
  state.courses[0].timeSlots[0].repeatRule = 'EVEN'
  assert.deepEqual(pendingReminders(state, now), [])
})

test('reschedules room changes, cancels when disabled and avoids double delivery', async () => {
  const state = schedule()
  const cache = new Map(), calls = []
  const storage = {getStorageSync:k=>cache.get(k),setStorageSync:(k,v)=>cache.set(k,v)}
  const command = async cmd => String(calls.push(cmd))
  const update = time => reconcileReminders(pendingReminders(state,time), time, storage, command, () => calls.push('duplicate'))
  await update(now)
  await update(now)
  state.courses[0].location = '教东'
  await update(now)
  state.preferences.courseReminderEnabled = false
  await update(now)
  assert.deepEqual(calls, ['notify','cancel','notify','cancel'])
  state.preferences.courseReminderEnabled = true
  await update(now)
  await update(Date.parse('2026-03-02T08:15:01'))
  await update(Date.parse('2026-03-02T08:15:20'))
  assert.equal(calls.length, 5)
})
