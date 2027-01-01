import test from 'node:test'
import assert from 'node:assert/strict'
import { gradeSnapshotSignature, shouldNotifyChange, gradePublishedAt, applySchedule, gradeStats, formatGradeMetric, formatCoursePoint } from '../src/services/syncDiff.js'

test('grade signature ignores API ordering and object-key ordering', () => {
  const first = [{ course: 'A', score: 92, credits: 3, detail: { final: 90, mid: 94 } }, { course: 'B', score: 80 }]
  const next = [{ course: 'B', score: 80 }, { course: 'A', score: 92, credits: 3, detail: { mid: 94, final: 90 } }]
  assert.equal(gradeSnapshotSignature(first), gradeSnapshotSignature(next))
})

test('grade changes produce one stable notification decision', () => {
  const before = gradeSnapshotSignature([{ course: 'A', score: 80 }])
  const after = gradeSnapshotSignature([{ course: 'A', score: 90 }])
  assert.equal(shouldNotifyChange(before, after, true), true)
  assert.equal(shouldNotifyChange(after, after, true), false)
  assert.equal(shouldNotifyChange(before, after, false), false)
})

import { applyTranscript } from '../src/services/syncDiff.js'
import { applyHarmonyBus, applyHarmonyTranscript } from '../src/services/syncDiff.js'
import { collectorSource } from '../src/services/collectorSource.js'
import { readFileSync } from 'node:fs'

test('HarmonyOS keeps grades for unread terms only for the same account', () => {
  const previous = { id: '1', semesterId: 'fall', course: 'Math', rank: '2/20' }
  const fresh = { id: '2', semesterId: 'spring', course: 'English' }
  const book = { owner: 'one', terms: [{ id: 'fall', grades: null }, { id: 'spring', grades: [fresh] }] }
  const state = { profile: { gradeOwner: 'one', gpa: 4 }, grades: [previous], gradeRanks: {}, preferences: {}, sync: {} }
  applyHarmonyTranscript(state, book)
  assert.deepEqual(state.grades.map(row => row.id).sort(), ['1', '2'])
  assert.equal(state.gradeRanks['1'], '2/20')
  applyHarmonyTranscript(state, { ...book, owner: 'two' })
  assert.deepEqual(state.grades.map(row => row.id), ['2'])
  assert.equal(state.profile.gpa, null)
  assert.deepEqual(state.gradeRanks, {})
})

test('HarmonyOS keeps unread bus reservations for the same account and maps route and departure', () => {
  const reservations = [{ id: 'booking' }]
  const previous = { owner: 'one', trips: [], reservations }
  const snapshot = { owner: 'one', trips: [{ id: 'trip', route: '长安到友谊', time: '08:00', remaining: 0 }], reservations: null }
  const result = applyHarmonyBus(previous, snapshot)
  assert.equal(result.trips[0].departTime, '08:00')
  assert.equal(result.trips[0].routeId, result.routes[0].objId)
  assert.deepEqual(result.reservations, reservations)
  assert.deepEqual(applyHarmonyBus(previous, { ...snapshot, owner: 'two' }).reservations, [])
  assert.throws(() => applyHarmonyBus(previous, { ...snapshot, trips: null }))
})

test('all portal script modes compile, including quoted mode and literal template keys', () => {
  for (const name of ['api', 'auto']) {
    const template = readFileSync(new URL(`../src/assets/${name}_collect.js`, import.meta.url), 'utf8')
    for (const target of ['grades', 'schedule', 'bus', 'electricity']) {
      const script = collectorSource(template, target, true, '"$&__MODE__', true)
      assert.ok(script.trim().endsWith(`})("${target}");`))
      assert.ok(!script.includes('__NEEDS_PROFILE__'))
      assert.doesNotThrow(() => new Function(script))
    }
  }
})

test('only changed final grades alert, even after reordering, retakes, failed reads and repeat sync', () => {
  const state = { preferences: {gradeNotices: true}, grades: [], profile: {}, sync: {}, gradeRanks: {id:'2/22'} }
  const rows = [{course:'数学',score:89,point:3.9,credits:2},{course:'English  A',score:'95.00'}]
  const sync = (grades, extra) => applyTranscript(state, { grades, ...extra })
  assert.deepEqual(sync(rows), [])
  assert.deepEqual(sync([{course:'english a',score:95}, {...rows[0], detail:'变更',courseId:'new'}, {course:'数学',score:70}]), [])
  assert.deepEqual(sync([rows[0]], {pageOnly:true}), [])
  assert.deepEqual(sync([rows[0]], {complete:false}), [])
  assert.equal(state.grades.length, 2)
  assert.deepEqual(sync([{...rows[0],score:93}, rows[1]]), ['数学'])
  assert.deepEqual(sync(state.grades), [])
  state.preferences.gradeNotices = false
  assert.deepEqual(sync(rows), [])
  state.preferences.gradeNotices = true
  assert.deepEqual(sync(rows), [])
  assert.equal(state.gradeRanks.id, '2/22')
})


test('transcript sync initializes an absent profile before applying name and GPA', () => {
  const state = { preferences: { gradeNotices: false }, grades: [], sync: {} }
  assert.doesNotThrow(() => applyTranscript(state, {
    grades: [{ course: '数学', score: 90 }],
    profileName: '测试学生',
    gpa: 3.8,
  }))
  assert.deepEqual(state.profile, { name: '测试学生', gpa: 3.8 })
})

test('published grade timestamps parse without relying on collection order',()=>{
  assert.ok(gradePublishedAt({publishedAt:'2026-06-18 10:30:00'}) > gradePublishedAt({publishDate:'2026-06-17'}))
  assert.equal(gradePublishedAt({publishedAt:''}),null)
})

test('course points display one decimal while GPA and change detection keep the original precision', () => {
  const row = { course: 'A', credits: 2, point: 3.76, score: 91 }
  assert.equal(formatCoursePoint(row.point), '3.8')
  assert.equal(formatCoursePoint('3.65'), '3.7')
  assert.equal(formatCoursePoint(4), '4.0')
  assert.equal(formatCoursePoint(0), '0.0')
  for (const value of [null, undefined, ' ', '无', NaN, Infinity]) {
    assert.equal(formatCoursePoint(value), '—')
  }
  assert.equal(gradeStats({ grades: [row] }).gpa, '3.760')
  assert.notEqual(gradeSnapshotSignature([row]), gradeSnapshotSignature([{ ...row, point: 3.8 }]))
})

test('grade summary uses the reported GPA and displays both metrics with three decimals', () => {
  const state = {
    profile: { gpa: 3.697 },
    grades: [
      { course: 'A', credits: 3, point: 3.8, score: 91 },
      { course: 'B', credits: 2, point: 3.2, score: 88 },
    ],
  }
  assert.deepEqual(gradeStats(state), { gpa: '3.697', weighted: '89.800', credits: '5.0' })
})

test('GPA falls back to full-precision credit-weighted points and keeps zero distinct from missing', () => {
  const state = { profile: {}, grades: [
    { credits: 1, point: 3.5, score: 89 }, { credits: 2, point: 4, score: 90 },
    { credits: 2, point: ' ', score: null },
  ] }
  assert.deepEqual(gradeStats(state), { gpa: '3.833', weighted: '89.667', credits: '5.0' })
  assert.equal(gradeStats({ ...state, profile: { gpa: 0 } }).gpa, '0.000')
  assert.deepEqual(gradeStats({ grades: [] }), { gpa: '—', weighted: '—', credits: '—' })
  assert.equal(formatGradeMetric('3.8'), '3.800')
  assert.equal(formatGradeMetric(3.7129), '3.713')
  assert.equal(formatGradeMetric(' '), '—')
  assert.equal(formatGradeMetric(NaN), '—')
})

test('schedule synchronization carries only the verified student display name',()=>{
  const state = { semesters:[],courses:[],exams:[],preferences:{scheduleNotices:true},sync:{},profile:{name:''} }
  applySchedule(state,{semesters:[{id:'s1',name:'秋'}],courses:[],exams:[],profileName:'测试同学'})
  assert.equal(state.profile.name,'测试同学')
})

test('successful grade and schedule syncs persist the student identity for bus requests',()=>{
  const state = { preferences:{gradeNotices:false,scheduleNotices:false},grades:[],sync:{},profile:{studentId:''},gradeRanks:{},semesters:[],courses:[],exams:[] }
  applyTranscript(state,{grades:[{course:'数学',score:90}],studentId:'student_2026'})
  assert.equal(state.profile.studentId,'student_2026')
  applySchedule(state,{semesters:[{id:'s1',name:'秋'}],courses:[],exams:[],studentId:'student-2027'})
  assert.equal(state.profile.studentId,'student-2027')
})


test('full exam refresh removes ambiguous legacy rows without a semester',()=>{
  const state = {
    semesters:[{id:'fall',name:'秋季',startDate:'2026-08-31',endDate:'2027-01-17',weekCount:20}],
    courses:[],
    exams:[
      {name:'工程制图',date:'2026-12-17',startTime:'09:30',endTime:'11:00',location:'西楼 105',semesterId:''},
      {name:'其他学期考试',date:'2026-04-05',semesterId:'spring'},
    ],
    preferences:{scheduleNotices:false},sync:{},profile:{name:''},grades:[],
  }
  applySchedule(state,{
    semesters:[{id:'fall',name:'秋季',startDate:'2026-08-31',endDate:'2027-01-17',weekCount:20}],
    courses:[],exams:[{name:'新考试',date:'2026-12-20'}],
  })
  assert.deepEqual(state.exams.map(e=>e.name),['其他学期考试','新考试'])
})

test('distinguishes unavailable exam data from a confirmed empty term', () => {
  const state = { semesters:[], courses:[], exams:[{semesterId:'s1',name:'数学'}], preferences:{}, sync:{} }
  const result = { semesters:[{id:'s1', name:'秋'}], courses:[], exams:null }
  applySchedule(state,result)
  assert.equal(state.semesters[0].examSyncFailed,true)
  assert.equal(state.exams.length,1)
  applySchedule(state,{...result, exams:[]})
  assert.equal(state.semesters[0].examSyncFailed,false)
  assert.equal(state.exams.length,0)
})
