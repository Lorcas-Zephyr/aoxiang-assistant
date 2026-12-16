import test from 'node:test'
import assert from 'node:assert/strict'
import { mapLegacyAndroidPreferences } from '../src/services/legacyAndroidMigration.js'

function reader(values = {}) {
  return {
    string: (key) => String(values[key] ?? ''),
    bool: (key, fallback) => values[key] ?? fallback,
    int: (key, fallback) => values[key] ?? fallback,
    long: (key, fallback) => values[key] ?? fallback,
  }
}

test('maps legacy Android data and preferences into the cross-platform snapshot', () => {
  const state = mapLegacyAndroidPreferences(reader({
    schedule_courses: JSON.stringify([{ id: 'c1', name: '高数' }]),
    schedule_semesters: JSON.stringify([{ id: 's1', name: '2026春' }]),
    schedule_exams: JSON.stringify([{ id: 'e1', name: '高数', date: '2026-06-20' }]),
    grades: JSON.stringify([{ course: '高数', score: 90, credits: 5 }]),
    manual_events_v1: JSON.stringify([{ id: 'm1', title: '讲座' }]),
    checklists_v1: JSON.stringify([{ id: 'l1', title: '清单', deadline: '2026-12-20 23:59', reminderMinutes: 30, items: [{ id: 'i1', text: '报名' }] }]),
    bus_snapshot: JSON.stringify({ no: '20260001', updatedAt: 1780000000000, routes: [{ name: '机场线' }], trips: [], reservations: [{ orderNo: 'order-1', routeName: '机场线', date: '2026-12-20', departTime: '09:30' }] }),
    bus_reminded: JSON.stringify({ 'departure:order-1|2026-12-20|09:30': 1780000000000 }),
    checklist_reminded_l1_202612202359: true,
    portrait_gpa: '3.8',
    grade_class_ranks: JSON.stringify({ c1: '2/80' }),
    matters_enabled: false,
    schedule_dark_mode: true,
    schedule_theme_color: '#3949ab',
    startup_tab: 1,
    auto_bus_enabled: true,
    grade_interval_value: 30,
    grade_interval_unit: '分钟',
    net_fee_balance: '42.5',
    net_fee_updated: 1780000000000,
    electricity_balance_source: 'https://yktapp.nwpu.edu.cn/plat/shouyeUser',
    electricity_balance: '16.25',
  }))

  assert.equal(state.courses[0].name, '高数')
  assert.equal(state.semesters[0].id, 's1')
  assert.equal(state.exams[0].id, 'e1')
  assert.equal(state.grades[0].score, 90)
  assert.equal(state.events[0].id, 'm1')
  assert.equal(state.checklists[0].items[0].text, '报名')
  assert.equal(state.bus.routes[0].name, '机场线')
  assert.equal(state.profile.studentId, '20260001')
  assert.deepEqual(state.legacyReminderKeys, [
    'aoxiang.reminded.l1.2026-12-20 23:59',
    'aoxiang.bus.reminded.order-1.2026-12-20.09:30',
  ])
  assert.equal(state.profile.gpa, 3.8)
  assert.equal(state.gradeRanks.c1, '2/80')
  assert.equal(state.preferences.mattersEnabled, false)
  assert.equal(state.preferences.darkMode, true)
  assert.equal(state.preferences.startupTab, 'schedule')
  assert.equal(state.preferences.autoBus, true)
  assert.equal(state.preferences.gradeIntervalValue, 30)
  assert.equal(state.electricity.balance, 16.25)
  assert.equal(state.networkFee.balance, 42.5)
  assert.equal(state.sync.gradeBaselineReady, true)
})

test('ignores invalid legacy JSON and rejects invalid balances', () => {
  const state = mapLegacyAndroidPreferences(reader({
    grades: '{',
    schedule_courses: 'null',
    electricity_balance_source: 'https://example.org/',
    electricity_balance: '12.5',
    net_fee_balance: 'unknown',
  }))
  assert.deepEqual(state.grades, [])
  assert.equal(state.profile.gpa, null)
  assert.equal(state.networkFee.balance, null)
  assert.deepEqual(state.courses, [])
  assert.equal(state.electricity.balance, null)
  assert.equal(state.networkFee.balance, null)
})


test('prefers last successful sync times over retry-attempt timestamps', () => {
  const state = mapLegacyAndroidPreferences(reader({
    last_success_grades: 1000,
    auto_last_grades: 2000,
    last_success_schedule: 3000,
    auto_last_schedule: 4000,
  }))
  assert.equal(state.sync.grades, 1000)
  assert.equal(state.sync.schedule, 3000)
})
