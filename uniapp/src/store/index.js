import { nativeShell, nativeDelta, readNative, sendNative, androidCourse } from '../services/androidShell.js'
import { reactive } from 'vue'
import { gunzipSync, strFromU8 } from 'fflate'
import { defaultTimes } from '../services/scheduleMath.js'
import { gradeSnapshotSignature, bestGrades } from '../services/syncDiff.js'
import { readLegacyAndroidSnapshot } from '../services/legacyAndroidMigration.js'

const STORAGE_KEY = 'aoxiang.uni.snapshot.v2'
const OLD_STORAGE_KEYS = ['aoxiang.uni.snapshot.v1']
const empty = () => ({
  preferences: {
    mattersEnabled: true,
    gradeNotices: true,
    scheduleNotices: true,
    electricityNotices: true,
    busNotices: true,
    darkMode: false,
    themeColor: '#5f7fe8',
    startupTab: 'home',
    autoGrade: true,
    autoSchedule: true,
    autoElectricity: true,
    autoNetworkFee: false,
    autoBus: false,
    electricityThreshold: 20,
    busDepartureReminder: true,
    busStatusReminder: true,
    scheduleView: 'week',
    selectedSemesterId: '',
    showGradeCollectionWeb: false,
    showScheduleCollectionWeb: false,
    showElectricityCollectionWeb: false,
    showBusCollectionWeb: false,
    showNetworkFeeCollectionWeb: false,
    scheduleShowExams: true,
    scheduleShowAllCourses: false,
    bootAutoStart: true,
    gradeIntervalValue: 10,
    gradeIntervalUnit: '分钟',
    scheduleIntervalValue: 60,
    scheduleIntervalUnit: '分钟',
    electricityIntervalValue: 10,
    electricityIntervalUnit: '分钟',
    busIntervalValue: 60,
    busIntervalUnit: '分钟',
    networkFeeIntervalValue: 60,
    networkFeeIntervalUnit: '分钟',
  },
  profile: { name: '', studentId: '', signedIn: false, gpa: null },
  courses: [], grades: [], exams: [], events: [], checklists: [], semesters: [],
  gradeRanks: {}, bus: { no: '', routes: [], reservations: [], trips: [], updatedAt: '' },
  electricity: { balance: null, updatedAt: '' },
  networkFee: { balance: null, updatedAt: '' },
  sync: { grades: 0, schedule: 0, electricity: 0, bus: 0, networkFee: 0, gradeBaselineSignature: '', gradeBaselineReady: false },
  importedAt: '',
})

function safeParse(value) {
  try {
    return typeof value === 'string' ? JSON.parse(value) : value
  } catch (_) {
    return null
  }
}

function legacyChecklistGroups(entries = []) {
  return entries.flatMap((entry, index) => {
    if (!entry || typeof entry !== 'object') return []
    if (Array.isArray(entry.items)) {
      const group = { ...entry, items: entry.items.map((item, itemIndex) => ({
        id: String(item?.id || `${entry.id || index}-${itemIndex}`),
        text: String(item?.text || item?.title || '').trim(),
        done: Boolean(item?.done),
      })).filter((item) => item.text) }
      if (!group.id) group.id = `list-${index}`
      if (!group.title) group.title = `清单 ${index + 1}`
      return [group]
    }
    const text = String(entry.text || entry.title || '').trim()
    if (!text) return []
    const id = String(entry.id || `task-${index}`)
    return [{
      id,
      title: text,
      deadline: entry.deadline || '',
      reminderMinutes: Number.isFinite(Number(entry.reminderMinutes)) ? Number(entry.reminderMinutes) : -1,
      items: [{ id: `${id}-item`, text, done: Boolean(entry.done) }],
    }]
  })
}

function migrateSnapshot(source) {
  const base = empty()
  const data = source && typeof source === 'object' && !Array.isArray(source) ? source : {}
  const settings = data.settings && typeof data.settings === 'object' ? data.settings : {}
  const preferences = { ...base.preferences, ...(data.preferences || {}) }
  if (typeof settings.darkMode === 'boolean') preferences.darkMode = settings.darkMode
  if (settings.themeColor) preferences.themeColor = settings.themeColor
  if (settings.selectedSemesterId) preferences.selectedSemesterId = settings.selectedSemesterId
  if (typeof data.mattersEnabled === 'boolean') preferences.mattersEnabled = data.mattersEnabled
  if (!preferences.mattersEnabled && preferences.startupTab === 'matters') preferences.startupTab = 'home'

  return {
    ...base,
    ...data,
    preferences,
    profile: { ...base.profile, ...(data.profile || {}) },
    courses: Array.isArray(data.courses) ? data.courses : Array.isArray(data.schedule) ? data.schedule : [],
    grades: Array.isArray(data.grades) ? bestGrades(data.grades) : [],
    exams: Array.isArray(data.exams) ? data.exams : [],
    events: Array.isArray(data.events) ? data.events : [],
    checklists: legacyChecklistGroups(Array.isArray(data.checklists) ? data.checklists : []),
    semesters: Array.isArray(data.semesters) ? data.semesters : Array.isArray(settings.semesters) ? settings.semesters : [],
    gradeRanks: data.gradeRanks && typeof data.gradeRanks === 'object' ? data.gradeRanks : {},
    bus: { ...base.bus, ...(data.bus || {}) },
    electricity: { ...base.electricity, ...(data.electricity || {}) },
    networkFee: { ...base.networkFee, ...(data.networkFee || {}) },
    sync: { ...base.sync, ...(data.sync || {}) },
  }
}

function readStored() {
  if (nativeShell) return readNative()
  try {
    const current = safeParse(uni.getStorageSync(STORAGE_KEY))
    if (current && typeof current === 'object') return current
    for (const key of OLD_STORAGE_KEYS) {
      const old = safeParse(uni.getStorageSync(key))
      if (old && typeof old === 'object') return migrateSnapshot(old)
    }
  } catch (_) {}
  return empty()
}

const appState = reactive(migrateSnapshot(readStored()))
export { appState }
if (nativeShell) nativeDelta(appState)

export function refreshNative() {
  const next = migrateSnapshot(readNative())
  Object.assign(appState, next)
  nativeDelta(appState)
}

export function clearAccount() {
  const { preferences, events, checklists } = appState
  Object.assign(appState, empty(), { preferences: { ...preferences, selectedSemesterId: '' }, events, checklists })
  persistState()
}

export function migrateLegacyAndroidData() {
  if (nativeShell) return false
  const marker = 'aoxiang.android-legacy-migration.v1'
  try {
    if (uni.getStorageSync(marker)) return false
    const hasCurrentData = appState.importedAt || appState.courses.length || appState.grades.length
      || appState.exams.length || appState.events.length || appState.checklists.length
      || appState.semesters.length || appState.profile.gpa != null
    if (hasCurrentData) {
      uni.setStorageSync(marker, 'existing')
      return false
    }
    const snapshot = readLegacyAndroidSnapshot()
    if (!snapshot) return false
    appState.profile.studentId = snapshot.profile.studentId
    importSnapshot(snapshot)
    for (const key of snapshot.legacyReminderKeys || []) uni.setStorageSync(key, true)
    uni.setStorageSync(marker, 'migrated')
    return true
  } catch (_) {
    return false
  }
}

export function persistState() {
  if (nativeShell) {
    const delta = nativeDelta(appState)
    if (Object.keys(delta).length) sendNative('save', JSON.stringify(delta))
    return
  }
  try {
    uni.setStorageSync(STORAGE_KEY, JSON.parse(JSON.stringify(appState)))
  } catch (error) {
    console.warn('[aoxiang] local save failed', error)
  }
}

export function setPreference(key, value) {
  appState.preferences[key] = value
  if (!appState.preferences.mattersEnabled && appState.preferences.startupTab === 'matters') appState.preferences.startupTab = 'home'
  persistState()
}

export function saveChecklist({id, title, deadline = '', reminderMinutes = -1, color}) {
  title = String(title || '').trim()
  deadline = deadline.replace(' ', 'T')
  if (!title || (deadline && !Number.isFinite(Date.parse(deadline)))) return false
  const existing = appState.checklists.find(row => row.id === id)
  const now = Date.now()
  const value = { title, deadline, reminderMinutes: deadline ? Number(reminderMinutes) : -1, color: color || '#477cdc', updatedAt: now }
  if (existing) Object.assign(existing, value)
  else appState.checklists.unshift({ ...value, id: `list-${now}`, createdAt: now, items: [] })
  persistState()
  return true
}

export function addChecklist(title, deadline, reminderMinutes) {
  return saveChecklist({ title, deadline, reminderMinutes })
}

export function addChecklistItem(text) {
  const clean = String(text || '').trim()
  if (!clean) return false
  if (!appState.checklists.length) addChecklist('我的清单')
  const list = appState.checklists[0]
  list.items.push({ id: `task-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`, text: clean, done: false })
  persistState()
  return true
}

export function addTaskToList(listId, text) {
  const clean = String(text || '').trim()
  const list = appState.checklists.find((row) => row.id === listId)
  if (!clean || !list) return false
  list.items.push({ id: `task-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`, text: clean, done: false })
  persistState()
  return true
}

export function editChecklistItem(listId, id, text) {
  const list = appState.checklists.find((row) => row.id === listId)
  const item = list?.items?.find((row) => row.id === id)
  const clean = String(text || '').trim()
  if (!item || !clean) return false
  item.text = clean
  persistState()
  return true
}

export function deleteChecklistItem(listId, id) {
  const list = appState.checklists.find((row) => row.id === listId)
  if (!list) return
  list.items = list.items.filter((row) => row.id !== id)
  persistState()
}

export function toggleChecklistItem(id, listId) {
  const list = appState.checklists.find((row) => !listId || row.id === listId)
  const item = list?.items?.find((row) => row.id === id)
  if (!item) return
  item.done = !item.done
  persistState()
}

export function deleteChecklist(id) {
  appState.checklists = appState.checklists.filter((row) => row.id !== id)
  persistState()
}

export function upsertSemester(input) {
  const semester = { ...input, customDates: true }
  if (!Number.isInteger(+semester.weekCount) || +semester.weekCount < 1 || +semester.weekCount > 60 || !Number.isInteger(+semester.sectionCount) || +semester.sectionCount < 1 || +semester.sectionCount > 24) return false
  semester.id = String(semester.id || `semester-${Date.now()}`)
  semester.name = String(semester.name || '').trim()
  semester.weekCount = Math.max(1, Number(semester.weekCount) || 17)
  semester.sectionCount = Math.max(1, Number(semester.sectionCount) || 13)
  semester.sectionTimes = Array.isArray(semester.sectionTimes) ? semester.sectionTimes : []
  if (!semester.name || !semester.startDate) return false
  const start = new Date(`${semester.startDate}T00:00:00`)
  if (Number.isNaN(start.getTime())) return false
  start.setDate(start.getDate() - ((start.getDay() || 7) - 1))
  semester.startDate = `${start.getFullYear()}-${String(start.getMonth()+1).padStart(2,'0')}-${String(start.getDate()).padStart(2,'0')}`
  const end = new Date(start)
  end.setDate(end.getDate() + semester.weekCount * 7 - 1)
  semester.endDate = `${end.getFullYear()}-${String(end.getMonth()+1).padStart(2,'0')}-${String(end.getDate()).padStart(2,'0')}`
  for (const existing of appState.semesters) {
    if (existing.id === semester.id || !existing.startDate || !existing.endDate) continue
    if (semester.startDate <= existing.endDate && semester.endDate >= existing.startDate) return false
  }
  semester.sectionTimes = Array.from({ length: semester.sectionCount }, (_, i) => ({ ...(semester.sectionTimes[i] || defaultTimes[i] || {}) }))
  if (semester.sectionTimes.some(slot => !slot.start || !slot.end || slot.start >= slot.end)) return false
  const index = appState.semesters.findIndex((row) => row.id === semester.id)
  if (index < 0) appState.semesters.push(semester)
  else appState.semesters.splice(index, 1, semester)
  appState.semesters.sort((a, b) => String(b.startDate || '').localeCompare(String(a.startDate || '')))
  appState.preferences.selectedSemesterId = semester.id
  persistState()
  return true
}

export function deleteSemester(id) {
  appState.semesters = appState.semesters.filter((row) => row.id !== id)
  appState.courses = appState.courses.filter((row) => row.semesterId !== id)
  appState.exams = appState.exams.filter((row) => row.semesterId !== id)
  if (appState.preferences.selectedSemesterId === id) appState.preferences.selectedSemesterId = appState.semesters[0]?.id || ''
  persistState()
}

export function upsertCourse(input) {
  const course = { ...input, source: 'manual' }
  course.id = String(course.id || `course-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`)
  course.name = String(course.name || course.course || '').trim()
  course.course = course.name
  course.semesterId = String(course.semesterId || appState.preferences.selectedSemesterId || appState.semesters[0]?.id || '')
  const slots = Array.isArray(course.timeSlots) ? course.timeSlots : []
  const defaultWeeks = `1-${appState.semesters.find((row) => row.id === course.semesterId)?.weekCount || 17}`
  const semester = appState.semesters.find(row => row.id === course.semesterId)
  if (!semester || slots.some(slot => {
    const weeks = String(slot.weekRange || defaultWeeks).replace(/[，、]/g, ',').split(',')
    if (weeks.some(range => {
      const m = range.trim().match(/^(\d+)(?:[-~](\d+))?$/)
      return !m || +m[1] < 1 || +(m[2] || m[1]) < +m[1] || +(m[2] || m[1]) > +semester.weekCount
    })) return true
    const start = Number(slot.startSection ?? slot.classSections?.[0]), end = Number(slot.endSection ?? slot.classSections?.at(-1) ?? start)
    return !Number.isInteger(start) || !Number.isInteger(end) || start < 1 || end < start || end > (semester.sectionCount || 13)
  })) return false
  if (slots.length) {
    course.timeSlots = slots.map((slot) => {
      const start = Math.max(1, Number(slot.startSection || slot.classSections?.[0]) || 1)
      const end = Math.max(start, Number(slot.endSection || slot.classSections?.at(-1)) || start)
      const normalized = { ...slot,
        dayOfWeek: Math.min(7, Math.max(1, Number(slot.dayOfWeek || slot.weekday) || 1)),
        weekRange: String(slot.weekRange || defaultWeeks),
        repeatRule: slot.repeatRule || '',
        classSections: Array.from({ length: end - start + 1 }, (_, i) => start + i),
        teacher: slot.teacher || course.teacher || '',
        location: slot.location || course.location || '',
      }
      delete normalized.weekIndexes
      delete normalized.weekday
      delete normalized.startSection
      delete normalized.endSection
      return normalized
    })
  } else if (Number(course.dayOfWeek) >= 1) {
    const start = Math.max(1, Number(course.startSection) || 1)
    const end = Math.max(start, Number(course.endSection) || start)
    course.timeSlots = [{ weekRange: String(course.weekRange || defaultWeeks), repeatRule: course.repeatRule || '', dayOfWeek: Number(course.dayOfWeek), classSections: Array.from({ length: end - start + 1 }, (_, i) => start + i), teacher: course.teacher || '', location: course.location || '' }]
  }
  course.dayOfWeek = Number(course.dayOfWeek || course.timeSlots?.[0]?.dayOfWeek || 1)
  course.startSection = Number(course.startSection || course.timeSlots?.[0]?.classSections?.[0] || 1)
  course.credits = Number(course.credits) || 0
  if (!course.name || !course.semesterId || !course.timeSlots?.length) return false
  const index = appState.courses.findIndex((row) => row.id === course.id)
  if (index < 0) appState.courses.push(course)
  else appState.courses.splice(index, 1, course)
  persistState()
  return true
}

export function deleteCourse(id) {
  appState.courses = appState.courses.filter((row) => row.id !== id)
  persistState()
}

export function addManualEvent(event) {
  const value = { id: event.id || `event-${Date.now()}`, title: String(event.title || '').trim(), date: event.date || '', startTime: event.startTime || '08:00', endTime: event.endTime || '09:00', note: event.note || '', color: event.color || '#5f7fe8', weekly: Boolean(event.weekly), repeatWeeks: Number(event.repeatWeeks) || 1 }
  if (!value.title || !value.date || value.endTime <= value.startTime) return false
  if (value.weekly && (!Number.isInteger(value.repeatWeeks) || value.repeatWeeks < 1 || value.repeatWeeks > 60)) return false
  const index = appState.events.findIndex(row => row.id === value.id)
  if (index >= 0) appState.events.splice(index, 1, value)
  else appState.events.push(value)
  appState.events.sort((a, b) => `${a.date} ${a.startTime}`.localeCompare(`${b.date} ${b.startTime}`))
  persistState()
  return true
}

export function deleteManualEvent(id) {
  appState.events = appState.events.filter((row) => row.id !== id)
  persistState()
}

export function importSnapshot(input) {
  const parsed = input && typeof input === 'object' ? input : parseBackupText(input)
  if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) throw new Error('JSON 格式无效')
  for (const key of ['courses','schedule','grades','exams','events','checklists','semesters']) {
    if (key in parsed && (!Array.isArray(parsed[key]) || parsed[key].some(item => !item || typeof item !== 'object' || Array.isArray(item)))) throw new Error('备份格式无效')
  }
  for (const course of parsed.courses || parsed.schedule || []) {
    if (course.timeSlots != null && (!Array.isArray(course.timeSlots) || course.timeSlots.some(slot => !slot || !Array.isArray(slot.classSections) || !slot.classSections.length))) throw new Error('课程时段无效')
  }
  for (const block of ['routes','trips','reservations']) {
    const rows = parsed.bus?.[block]
    if (rows != null && (!Array.isArray(rows) || rows.some(row => !row || typeof row !== 'object'))) throw new Error('校车数据无效')
  }
  const migrated = migrateSnapshot(parsed)
  const hasData = ['courses','schedule','grades','exams','events','checklists','semesters','bus','electricity','networkFee','sync'].some((key) => Object.prototype.hasOwnProperty.call(parsed, key))
    || (parsed.settings && typeof parsed.settings === 'object' && Array.isArray(parsed.settings.semesters))
  if (!hasData) throw new Error('没有可导入的数据')

  const aliases = { courses: ['courses','schedule'], semesters: ['semesters'] }
  const keys = ['courses','grades','exams','events','checklists','semesters','gradeRanks','bus','electricity','networkFee','sync']
  for (const key of keys) {
    const sourceKeys = aliases[key] || [key]
    const present = sourceKeys.some((name) => Object.prototype.hasOwnProperty.call(parsed, name))
      || (key === 'semesters' && Array.isArray(parsed.settings?.semesters))
    if (present) appState[key] = migrated[key]
  }
  if (Object.prototype.hasOwnProperty.call(parsed, 'grades')) {
    appState.sync.gradeBaselineSignature = gradeSnapshotSignature(appState.grades)
    appState.sync.gradeBaselineReady = appState.grades.length > 0
  }
  if (parsed.profile && 'gpa' in Object(parsed.profile)) appState.profile.gpa = migrated.profile.gpa
  if (parsed.preferences && typeof parsed.preferences === 'object') Object.assign(appState.preferences, migrated.preferences)
  else if (parsed.settings && typeof parsed.settings === 'object') {
    if (typeof parsed.settings.darkMode === 'boolean') appState.preferences.darkMode = parsed.settings.darkMode
    if (parsed.settings.themeColor) appState.preferences.themeColor = parsed.settings.themeColor
    if (parsed.settings.selectedSemesterId) appState.preferences.selectedSemesterId = parsed.settings.selectedSemesterId
  }
  appState.importedAt = new Date().toISOString()
  persistState()
  return appState
}

export function createExportSnapshot() {
  return {
    format: 'aoxiang-uni-snapshot', schemaVersion: 2, exportedAt: new Date().toISOString(),
    profile: { gpa: appState.profile.gpa },
    preferences: JSON.parse(JSON.stringify(appState.preferences)),
    courses: JSON.parse(JSON.stringify(appState.courses.map(androidCourse))),
    grades: JSON.parse(JSON.stringify(appState.grades)),
    exams: JSON.parse(JSON.stringify(appState.exams)),
    events: JSON.parse(JSON.stringify(appState.events)),
    checklists: JSON.parse(JSON.stringify(appState.checklists)),
    semesters: JSON.parse(JSON.stringify(appState.semesters)),
    gradeRanks: JSON.parse(JSON.stringify(appState.gradeRanks)),
    bus: JSON.parse(JSON.stringify({ ...appState.bus, no: '' })),
    electricity: JSON.parse(JSON.stringify(appState.electricity)),
    networkFee: JSON.parse(JSON.stringify(appState.networkFee)),
    sync: JSON.parse(JSON.stringify(appState.sync)),
    settings: {
      semesters: JSON.parse(JSON.stringify(appState.semesters)),
      themeColor: appState.preferences.themeColor,
      darkMode: appState.preferences.darkMode,
      selectedSemesterId: appState.preferences.selectedSemesterId,
    },
  }
}

function decodeBase64(value) {
  const alphabet = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/'
  const input = String(value).replace(/-/g, '+').replace(/_/g, '/').replace(/[^A-Za-z0-9+/]/g, '')
  const output = new Uint8Array(Math.floor(input.length * 3 / 4))
  let accumulator = 0, bits = 0, offset = 0
  for (const char of input) {
    const digit = alphabet.indexOf(char)
    if (digit < 0) continue
    accumulator = (accumulator << 6) | digit
    bits += 6
    if (bits >= 8) { bits -= 8; output[offset++] = (accumulator >> bits) & 255 }
  }
  return output.subarray(0, offset)
}

export function parseBackupText(raw) {
  const value = String(raw || '').trim()
  if (!value.startsWith('aoxiang-schedule:')) return safeParse(value) || value
  let payload = value.slice(value.indexOf(':') + 1)
  if (payload.startsWith('v1:')) payload = payload.slice(3)
  const bytes = decodeBase64(payload)
  let decoded
  try { decoded = strFromU8(gunzipSync(bytes)) } catch (_) { decoded = strFromU8(bytes) }
  return JSON.parse(decoded)
}

export function enabledTabs() {
  const order = ['home', 'schedule', 'grades', 'matters', 'manage', 'settings']
  return order.filter((id) => id !== 'matters' || appState.preferences.mattersEnabled)
}
