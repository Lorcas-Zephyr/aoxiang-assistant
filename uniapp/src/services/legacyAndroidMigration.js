import { gradeSnapshotSignature } from './syncDiff.js'

const ELECTRICITY_HOME = 'https://yktapp.nwpu.edu.cn/plat/shouyeUser'
const TAB_IDS = ['home', 'schedule', 'grades', 'manage', 'settings', 'matters']

function parseJson(value, fallback) {
  if (!value) return fallback
  try {
    const parsed = JSON.parse(value)
    return parsed == null ? fallback : parsed
  } catch (_) {
    return fallback
  }
}

function finite(value) {
  if (value == null || String(value).trim() === '') return null
  const number = Number(value)
  return Number.isFinite(number) ? number : null
}

function interval(read, sourcePrefix, targetPrefix, fallbackValue, fallbackUnit = '分钟') {
  const value = Number(read.int(`${sourcePrefix}_interval_value`, fallbackValue))
  const unit = read.string(`${sourcePrefix}_interval_unit`) || fallbackUnit
  return {
    [`${targetPrefix}IntervalValue`]: Number.isFinite(value) && value > 0 ? value : fallbackValue,
    [`${targetPrefix}IntervalUnit`]: ['分钟', '小时', '天'].includes(unit) ? unit : fallbackUnit,
  }
}

/** Converts the old Android SharedPreferences values into the uni-app snapshot shape. */
export function mapLegacyAndroidPreferences(read) {
  const semesters = parseJson(read.string('schedule_semesters'), [])
  const courses = parseJson(read.string('schedule_courses'), [])
  const grades = parseJson(read.string('grades'), [])
  const exams = parseJson(read.string('schedule_exams'), [])
  const events = parseJson(read.string('manual_events_v1'), [])
  const checklists = parseJson(read.string('checklists_v1'), [])
  const busSnapshot = parseJson(read.string('bus_snapshot'), {})
  const busReminded = parseJson(read.string('bus_reminded'), {})
  const busNo = read.string('bus_no') || String(busSnapshot.no || '')
  const startupIndex = read.int('startup_tab', 0)
  const electricityBalance = read.string('electricity_balance_source') === ELECTRICITY_HOME
    ? finite(read.string('electricity_balance'))
    : null
  const networkFeeBalance = finite(read.string('net_fee_balance'))
  const gpa = finite(read.string('portrait_gpa'))
  const threshold = finite(read.string('electricity_alert_threshold'))
  const toIso = (value) => Number(value) > 0 ? new Date(Number(value)).toISOString() : ''
  const gradeSignatureReady = Array.isArray(grades) && grades.length > 0
  const reminderKeys = []
  for (const checklist of Array.isArray(checklists) ? checklists : []) {
    const deadlineKey = String(checklist?.deadline || '').replace(/[^0-9]/g, '')
    if (!checklist?.id || !deadlineKey || Number(checklist?.reminderMinutes) < 0) continue
    const legacyKey = `checklist_reminded_${checklist.id}_${deadlineKey}`
    if (read.bool(legacyKey, false)) reminderKeys.push(`aoxiang.reminded.${checklist.id}.${checklist.deadline}`)
  }
  const busReminderKeys = []
  const reservations = Array.isArray(busSnapshot.reservations) ? busSnapshot.reservations : []
  for (const row of reservations) {
    const date = String(row?.date || '').replaceAll('/', '-')
    const time = String(row?.departTime || row?.startTime || '').slice(0, 5)
    const identity = String(row?.orderNo || row?.yydh || row?.reservationNo || row?.id || [row?.routeName || '', date, time].join('|'))
    const legacyKey = `departure:${identity}|${date}|${time}`
    if (busReminded && Object.prototype.hasOwnProperty.call(busReminded, legacyKey)) {
      busReminderKeys.push(`aoxiang.bus.reminded.${identity}.${date}.${time}`)
    }
  }

  const preferences = {
    mattersEnabled: read.bool('matters_enabled', true),
    darkMode: read.bool('schedule_dark_mode', false),
    themeColor: read.string('schedule_theme_color') || '#5f7fe8',
    startupTab: TAB_IDS[startupIndex] || 'home',
    bootAutoStart: read.bool('boot_auto_start', true),
    autoGrade: read.bool('auto_grade_enabled', true),
    autoSchedule: read.bool('auto_schedule_enabled', true),
    autoElectricity: read.bool('auto_electricity_enabled', true),
    autoNetworkFee: read.bool('auto_network_fee_enabled', true),
    autoBus: read.bool('auto_bus_enabled', false),
    gradeNotices: read.bool('grade_update_notification_enabled', true),
    scheduleNotices: read.bool('schedule_update_notification_enabled', true),
    electricityNotices: read.bool('electricity_alert_enabled', true),
    busNotices: read.bool('bus_status_reminder_enabled', true) || read.bool('bus_departure_reminder_enabled', true),
    electricityThreshold: threshold != null && threshold >= 0 ? threshold : 20,
    busDepartureReminder: read.bool('bus_departure_reminder_enabled', true),
    busStatusReminder: read.bool('bus_status_reminder_enabled', true),
    selectedSemesterId: read.string('schedule_selected_semester') || '',
    scheduleShowExams: read.bool('schedule_show_exams', true),
    showGradeCollectionWeb: read.bool('show_grade_collection_web', false),
    showScheduleCollectionWeb: read.bool('show_schedule_collection_web', false),
    showElectricityCollectionWeb: read.bool('show_electricity_collection_web', false),
    showBusCollectionWeb: read.bool('show_bus_collection_web', false),
  }
  Object.assign(preferences, interval(read, 'grade', 'grade', Math.max(1, Math.ceil(read.int('grade_interval_seconds', 600) / 60))))
  Object.assign(preferences, interval(read, 'schedule', 'schedule', 60))
  Object.assign(preferences, interval(read, 'electricity', 'electricity', 10))
  Object.assign(preferences, interval(read, 'bus', 'bus', 60))
  Object.assign(preferences, interval(read, 'network_fee', 'networkFee', 10))
  if (!preferences.mattersEnabled && preferences.startupTab === 'matters') preferences.startupTab = 'home'

  const busUpdatedAt = Number(busSnapshot.updatedAt || read.long('bus_last_sync', 0))
  const networkFeeUpdatedAt = read.long('net_fee_updated', 0)
  const sync = {
    // auto_last_* also includes failed attempts and retry deadlines.
    grades: read.long('last_success_grades', 0),
    schedule: read.long('last_success_schedule', 0),
    electricity: read.long('last_success_electricity', 0),
    bus: read.long('last_success_bus', 0) || busUpdatedAt,
    networkFee: read.long('last_success_network_fee', 0) || networkFeeUpdatedAt,
    gradeBaselineReady: gradeSignatureReady,
    gradeBaselineSignature: gradeSignatureReady ? gradeSnapshotSignature(grades) : '',
  }

  return {
    format: 'aoxiang-uni-snapshot',
    schemaVersion: 2,
    profile: { gpa, studentId: busNo },
    preferences,
    courses: Array.isArray(courses) ? courses : [],
    semesters: Array.isArray(semesters) ? semesters : [],
    grades: Array.isArray(grades) ? grades : [],
    exams: Array.isArray(exams) ? exams : [],
    events: Array.isArray(events) ? events : [],
    checklists: Array.isArray(checklists) ? checklists : [],
    gradeRanks: parseJson(read.string('grade_class_ranks'), {}),
    bus: {
      ...busSnapshot,
      no: busNo,
      routes: Array.isArray(busSnapshot.routes) ? busSnapshot.routes : [],
      trips: Array.isArray(busSnapshot.trips) ? busSnapshot.trips : [],
      reservations: Array.isArray(busSnapshot.reservations) ? busSnapshot.reservations : [],
      updatedAt: toIso(busUpdatedAt),
    },
    electricity: { balance: electricityBalance, updatedAt: '' },
    networkFee: { balance: networkFeeBalance, updatedAt: toIso(networkFeeUpdatedAt) },
    sync,
    legacyReminderKeys: [...reminderKeys, ...busReminderKeys],
  }
}

/** Runs only in the Android App runtime; account secrets are intentionally not copied. */
export function readLegacyAndroidSnapshot() {
  try {
    if (typeof plus === 'undefined' || plus.os?.name !== 'Android' || !plus.android) return null
    const activity = plus.android.runtimeMainActivity()
    const prefs = plus.android.invoke(activity, 'getSharedPreferences', 'campus_private', 0)
    if (!prefs) return null
    const legacyKeys = ['schedule_courses', 'schedule_semesters', 'schedule_exams', 'grades', 'grade_class_ranks', 'manual_events_v1', 'checklists_v1', 'bus_snapshot', 'bus_reminded', 'electricity_balance', 'net_fee_balance', 'login_credentials', 'matters_enabled', 'schedule_theme_color']
    const found = legacyKeys.some((key) => { try { return Boolean(plus.android.invoke(prefs, 'contains', key)) } catch (_) { return false } })
    if (!found) return null
    const call = (method, key, fallback) => plus.android.invoke(prefs, method, key, fallback)
    const read = {
      string: (key) => {
        try { const value = call('getString', key, ''); return value == null ? '' : String(value) } catch (_) { return '' }
      },
      bool: (key, fallback) => {
        try { return Boolean(call('getBoolean', key, fallback)) } catch (_) { return fallback }
      },
      int: (key, fallback) => {
        try { const value = Number(call('getInt', key, fallback)); return Number.isFinite(value) ? value : fallback } catch (_) { return fallback }
      },
      long: (key, fallback) => {
        try { const value = Number(call('getLong', key, fallback)); return Number.isFinite(value) ? value : fallback } catch (_) { return fallback }
      },
    }
    return mapLegacyAndroidPreferences(read)
  } catch (_) {
    return null
  }
}
