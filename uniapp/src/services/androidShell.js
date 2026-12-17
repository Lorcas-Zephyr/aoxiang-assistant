import { mapLegacyAndroidPreferences } from './legacyAndroidMigration.js'

export const nativeShell = typeof window !== 'undefined' && !!window.CampusApp
export const androidTabs = ['home', 'schedule', 'grades', 'manage', 'settings', 'matters']
export function sendNative(action, value = '') {
  if (nativeShell) window.CampusApp.send(action, String(value))
}

export function longSessionAction(android) {
  if (!android) return ''
  if (android.longSessionBusy) return android.longSessionReady ? '正在刷新…' : '正在建立…'
  return android.longSessionReady ? '刷新长期会话' : '建立长期会话'
}

const fields = {
  mattersEnabled: 'matters_enabled', darkMode: 'schedule_dark_mode', themeColor: 'schedule_theme_color',
  scheduleShowExams: 'schedule_show_exams', selectedSemesterId: 'schedule_selected_semester',
  bootAutoStart: 'boot_auto_start', gradeNotices: 'grade_update_notification_enabled',
  scheduleNotices: 'schedule_update_notification_enabled', electricityNotices: 'electricity_alert_enabled',
  busNotices: 'bus_notices', electricityThreshold: 'electricity_alert_threshold', scheduleView: 'schedule_view',
}
const targets = { grade: 'grade', schedule: 'schedule', electricity: 'electricity', networkFee: 'network_fee', bus: 'bus' }
for (const [field, key] of Object.entries(targets)) {
  const label = field[0].toUpperCase() + field.slice(1)
  fields[`auto${label}`] = `auto_${key}_enabled`
  fields[`show${label}CollectionWeb`] = `show_${key}_collection_web`
  fields[`${field}IntervalValue`] = `${key}_interval_value`
  fields[`${field}IntervalUnit`] = `${key}_interval_unit`
}

export function fromAndroid(data) {
  const get = (key, fallback) => data[key] ?? fallback
  const state = mapLegacyAndroidPreferences({ string: key => get(key, ''), int: get, bool: get, long: get })
  state.preferences.scheduleView = data.schedule_view || 'week'
  state.preferences.bootAutoStart = get('boot_auto_start', true)
  state.preferences.busNotices = get('bus_notices', state.preferences.busNotices)
  state.preferences.busDepartureReminder = get('bus_pref_departure', state.preferences.busDepartureReminder)
  state.preferences.busStatusReminder = get('bus_pref_status', state.preferences.busStatusReminder)
  state.preferences.showNetworkFeeCollectionWeb = get('show_network_fee_collection_web', false)
  state.android = { alarm: data.alarmAllowed, battery: data.batteryAllowed, notifications: data.notificationsAllowed,
    webSessionReady: !!data.webSessionReady, longSessionReady: !!data.longSessionReady,
    longSessionBusy: !!data.longSessionBusy }
  state.profile.signedIn = !!data.signedIn
  state.profile.name = state.profile.signedIn ? String(data.profileName || '').trim() : ''
  state.electricity.updatedAt = state.sync.electricity || ''
  return state
}

export function androidCourse(course) {
  return { ...course, timeSlots: (course.timeSlots || []).map(slot => ({ ...slot,
    dayOfWeek: Number(slot.dayOfWeek || slot.weekday || course.dayOfWeek),
    repeatRule: ({ ODD: '仅单周', EVEN: '仅双周' })[slot.repeatRule] || slot.repeatRule || '',
  })) }
}

export function androidFields(state) {
  const p = state.preferences
  const values = {
    startup_tab: Math.max(0, androidTabs.indexOf(p.startupTab)),
    schedule_courses: state.courses.map(androidCourse), schedule_semesters: state.semesters, schedule_exams: state.exams,
    manual_events_v1: state.events, checklists_v1: state.checklists.map(row => ({ ...row, deadline: (row.deadline || '').replace(' ', 'T') })),
    grades: state.grades, grade_class_ranks: state.gradeRanks, portrait_gpa: state.profile.gpa,
    electricity_balance: state.electricity.balance, net_fee_balance: state.networkFee.balance,
    net_fee_updated: Date.parse(state.networkFee.updatedAt) || 0,
    bus_snapshot: { ...state.bus, updatedAt: Date.parse(state.bus.updatedAt) || 0 },
    bus_pref_status: p.busStatusReminder, bus_pref_departure: p.busDepartureReminder,
    bus_status_reminder_enabled: p.busNotices && p.busStatusReminder,
    bus_departure_reminder_enabled: p.busNotices && p.busDepartureReminder,
  }
  for (const [key, name] of Object.entries(fields)) values[name] = p[key]
  return values
}

// Diff against the state that was rendered. A concurrent native refresh must not
// be overwritten by an unrelated edit (for example changing the theme).
let rendered = {}
export function readNative() { return fromAndroid(JSON.parse(window.CampusApp.snapshot())) }
export function nativeDelta(state) {
  const delta = {}
  for (const [key, value] of Object.entries(androidFields(state))) {
    const json = JSON.stringify(value)
    if (json !== rendered[key]) delta[key] = value
    rendered[key] = json
  }
  return delta
}
