import test from 'node:test'
import assert from 'node:assert/strict'
import { parsePortalResult } from '../src/services/portalParsers.js'
import { applyTranscript, applyHarmonyTranscript, applySchedule, gradeRank } from '../src/services/syncDiff.js'
import { pendingReminders, reconcileReminders } from '../src/services/reminders.js'

function model() {
  return { profile:{}, preferences:{ gradeNotices:true, mattersEnabled:true }, sync:{},
    grades:[], courses:[], semesters:[], exams:[], checklists:[] }
}
function manual(state, score) {
  const row = { id:'1:0', semesterId:'1', course:'Math', score, rank:'3/40', credits:2 }
  return applyHarmonyTranscript(state, { owner:'account', terms:[{ id:'1', grades:[row] }] })
}
function api(score, harmony = true) {
  const grade = { course:{ nameZh:'Math', credits:2 }, gaGrade:score }
  return parsePortalResult('grades', { phase:'grade_api_raw',
    gradeResponses:[{ semesterId2studentGrades:{ 1:[grade] } }] }, harmony)
}

test('Harmony list and detail resolve native grade IDs and prefer API course IDs', () => {
  const state = model()
  manual(state, 90)
  assert.equal(gradeRank(state.gradeRanks, state.grades[0]), '3/40')
  state.gradeRanks.math = '2/40'
  assert.equal(gradeRank(state.gradeRanks, { ...state.grades[0], courseId:'math' }), '2/40')
})

test('Harmony manual corrections supersede API and untagged page grades', () => {
  const state = model()
  manual(state, 95)
  applyTranscript(state, api(95))
  assert.equal(state.grades[0].semesterId, '1')
  assert.deepEqual(manual(state, 80), ['Math'])
  assert.equal(state.grades[0].score, 80)
  applyTranscript(state, parsePortalResult('grades', { phase:'data', rows:[['Math',2,null,90]] }, true))
  manual(state, 75)
  assert.equal(state.grades[0].score, 75)
})

test('Harmony compares text scores across manual, API and page sync without duplicate notices', () => {
  const state = model()
  manual(state, '不合格')
  assert.deepEqual(manual(state, '合格'), ['Math'])
  assert.deepEqual(applyTranscript(state, api('合格')), [])
  assert.equal(state.grades[0].score, '合格')
  assert.deepEqual(applyTranscript(state, api('优秀')), ['Math'])
  const page = parsePortalResult('grades', { phase:'data', rows:[['Math',2,null,'优秀']] }, true)
  assert.deepEqual(applyTranscript(state, page), [])
  assert.equal(state.grades[0].score, '优秀')
  assert.equal(api('合格', false).grades[0].score, null)
  assert.equal(api(90, false).grades[0].semesterId, undefined)
})

test('Harmony rejects a partial timetable before merging while the default parser is unchanged', () => {
  const state = model()
  const a = { courseName:'A', weekday:1, startUnit:1, endUnit:2, weekIndexes:[1] }
  const b = { ...a, courseName:'B', weekday:2 }
  const payload = { phase:'schedule_api_raw', semester:{ id:'1', startDate:'2026-03-02' },
    printData:{ activities:[a,b] } }
  applySchedule(state, parsePortalResult('schedule', payload, true))
  for (const invalid of [{ weekday:0 }, { endUnit:0 }, { weekIndexes:['bad'] }]) {
    payload.printData.activities = [a, { ...b, ...invalid }]
    assert.throws(() => applySchedule(state, parsePortalResult('schedule', payload, true)), /课表/)
    assert.deepEqual(state.courses.map(row => row.name), ['A','B'])
  }
  payload.printData.activities = [a, { ...b, weekday:0 }]
  assert.equal(parsePortalResult('schedule', payload).courses.length, 1)
})

test('Harmony foreground fallback catches a missed start once and skips stale events', async () => {
  const state = model()
  state.events = [{ id:'x', date:'2026-03-02', startTime:'09:00', title:'讲座', reminderMinutes:0 }]
  const start = Date.parse('2026-03-02T09:00')
  const saved = new Map()
  const storage = { getStorageSync:k => saved.get(k), setStorageSync:(k,v) => saved.set(k,v) }
  const notices = []
  for (const now of [start-45000, start+15000, start+30000]) {
    await reconcileReminders(pendingReminders(state, now, true), now, storage,
      async () => { throw new Error('unavailable') }, title => notices.push(title))
  }
  assert.deepEqual(notices, ['日程提醒'])
  assert.deepEqual(pendingReminders(state, start+180000, true), [])
  assert.deepEqual(pendingReminders(state, start), [])
})
