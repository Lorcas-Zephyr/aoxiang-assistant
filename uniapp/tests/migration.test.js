import test from 'node:test'
import assert from 'node:assert/strict'
import { gzipSync } from 'fflate'

globalThis.uni = {
  getStorageSync() { return '' },
  setStorageSync() {},
}
const store = await import('../src/store/index.js')
const { courseOccurs, eventOccursOn, sectionStartFor, semesterWeek } = await import('../src/services/scheduleMath.js')

test('imports the Android backup shape without dropping campus data', () => {
  const oldBackup = {
    version: '2.0',
    profile: { gpa: 3.72 },
    settings: { darkMode: true, themeColor: '#1e88e5', semesters: [{ id: 's1', name: '2026春', startDate: '2026-02-23', endDate: '2026-06-28', weekCount: 18, sectionCount: 13, sectionTimes: [] }] },
    courses: [{ id: 'c1', name: '高等数学', semesterId: 's1', teacher: '教师', location: '友谊校区', credits: 5, timeSlots: [{ weekRange: '1-17', repeatRule: '', dayOfWeek: 1, classSections: [1, 2], teacher: '教师', location: '友谊校区' }] }],
    grades: [{ course: '高等数学', credits: 5, score: 92, point: 4.2, detail: '平时 90' }],
    exams: [{ name: '高等数学', date: '2026-06-20', startTime: '09:00', location: '教学楼' }],
    events: [{ id: 'e1', title: '讲座', date: '2026-03-02', startTime: '10:00', endTime: '11:00', weekly: true, repeatWeeks: 3 }],
    checklists: [{ id: 'l1', title: '毕业事项', deadline: '2026-06-01 23:59', reminderMinutes: 60, items: [{ id: 'i1', text: '提交材料', done: false }] }],
  }
  store.importSnapshot(oldBackup)
  assert.equal(store.appState.profile.gpa, 3.72)
  assert.equal(store.appState.preferences.darkMode, true)
  assert.equal(store.appState.preferences.themeColor, '#1e88e5')
  assert.equal(store.appState.courses[0].timeSlots[0].classSections.length, 2)
  assert.equal(store.appState.grades[0].score, 92)
  assert.equal(store.appState.exams[0].name, '高等数学')
  assert.equal(store.appState.events[0].repeatWeeks, 3)
  assert.equal(store.appState.checklists[0].items[0].text, '提交材料')
  assert.equal(store.appState.sync.gradeBaselineReady, true)
  assert.notEqual(store.appState.sync.gradeBaselineSignature, '')
  const exported = store.createExportSnapshot()
  assert.ok(Array.isArray(exported.settings.semesters))
  assert.equal(exported.settings.themeColor, store.appState.preferences.themeColor)
})

test('reads compressed Android QR backup payloads', () => {
  const json = JSON.stringify({ courses: [{ id: 'c', name: '课程' }], settings: { semesters: [] } })
  const payload = Buffer.from(gzipSync(new TextEncoder().encode(json))).toString('base64')
  const parsed = store.parseBackupText(`aoxiang-schedule:v1:${payload}`)
  assert.equal(parsed.courses[0].name, '课程')
})

test('course week and friendship-campus class times follow selected date', () => {
  const semester = { startDate: '2026-02-23', sectionTimes: [{ start: '08:30', end: '09:15' }] }
  const course = { dayOfWeek: 1, location: '友谊校区', timeSlots: [{ weekday: 1, weekIndexes: [1, 3], weekRange: '1,3', classSections: [1], location: '友谊校区' }] }
  assert.equal(semesterWeek(new Date(2026, 2, 2), semester), 2)
  assert.equal(courseOccurs(course, 1, 1), true)
  assert.equal(courseOccurs(course, 2, 1), false)
  assert.equal(sectionStartFor(course, 1, 7, new Date(2026, 6, 1), semester), '14:30')
  assert.equal(sectionStartFor(course, 1, 7, new Date(2026, 0, 1), semester), '14:00')
})

test('manual weekly events stop at their configured week count', () => {
  const event = { date: '2026-03-02', weekly: true, repeatWeeks: 3 }
  assert.equal(eventOccursOn(event, new Date(2026, 2, 16)), true)
  assert.equal(eventOccursOn(event, new Date(2026, 2, 23)), false)
})
