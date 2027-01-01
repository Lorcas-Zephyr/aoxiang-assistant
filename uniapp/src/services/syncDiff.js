import { mergeGradeChronology } from './gradeTime.js'
export { gradePublishedAt } from './gradeTime.js'

const canonical = (value) => {
  if (Array.isArray(value)) return value.map(canonical)
  if (value && typeof value === 'object') return Object.fromEntries(Object.keys(value).sort().map((key) => [key, canonical(value[key])]))
  return value ?? ''
}

export function snapshotSignature(rows, fields) {
  return JSON.stringify((rows || [])
    .map((row) => fields.map((field) => canonical(row?.[field])))
    .sort((a, b) => JSON.stringify(a).localeCompare(JSON.stringify(b))))
}

const gradeKey = row => String(row?.course || row?.name || '').trim().replace(/\s+/g, ' ').toLowerCase()
const finiteValue = n => n == null || String(n).trim() === '' || !Number.isFinite(+n) ? null : +n
const numeric = n => finiteValue(n) == null ? null : Number((+n).toFixed(6))
const fields = (row, harmony) => [
  numeric(row.credits) ?? 0, numeric(row.point),
  numeric(row.score) ?? (harmony ? String(row.score ?? '').trim() || null : null),
]

export function bestGrades(rows = []) {
  const best = new Map()
  for (const row of rows) {
    const key = gradeKey(row)
    if (!key) continue
    const old = best.get(key)
    const score = numeric(row.score) ?? -Infinity
    const oldScore = numeric(old?.score) ?? -Infinity
    if (!old || score > oldScore || (score === oldScore && (numeric(row.point) ?? -Infinity) > (numeric(old.point) ?? -Infinity))) best.set(key, row)
  }
  return [...best.values()]
}

function gradeMap(rows, harmony = false) {
  return new Map(bestGrades(rows).map(row => [gradeKey(row), JSON.stringify(fields(row, harmony))]))
}

export function gradeSnapshotSignature(rows, harmony = false) {
  return JSON.stringify([...gradeMap(rows, harmony)].sort(([a], [b]) => a < b ? -1 : a > b ? 1 : 0))
}

export function missingGrades(previous, next) {
  const current = gradeMap(next)
  return [...gradeMap(previous).keys()].some(key => !current.has(key))
}

export function applyTranscript(state, result, now = Date.now()) {
  const next = bestGrades(result.grades)
  if (!next.length || result.complete === false || (result.pageOnly && missingGrades(state.grades, next))) return []
  const before = gradeMap(state.grades, result.harmony)
  const changed = []
  if (before.size && state.preferences.gradeNotices && (state.sync.gradeBaselineReady || state.sync.grades)) {
    for (const row of next) {
      if (before.get(gradeKey(row)) !== JSON.stringify(fields(row, result.harmony))) changed.push(row.course || row.name)
    }
  }
  state.grades = mergeGradeChronology(bestGrades(state.grades), next, now)
  if (!state.profile || typeof state.profile !== 'object') state.profile = {}
  if (result.profileName && !state.profile.name) state.profile.name = result.profileName
  if (/^[A-Za-z0-9_-]{3,40}$/.test(String(result.studentId || ''))) state.profile.studentId = String(result.studentId)
  state.sync.gradeBaselineSignature = gradeSnapshotSignature(next, result.harmony)
  state.sync.gradeBaselineReady = true
  if (result.gpa != null) state.profile.gpa = result.gpa
  if (result.gradeRanks) state.gradeRanks = { ...state.gradeRanks, ...result.gradeRanks }
  return changed
}

export function applyHarmonyTranscript(state, book, now) {
  const updated = book.terms.filter(term => term.grades !== null)
  if (!updated.length) throw new Error('教务系统未返回可用的成绩')
  const sameOwner = state.profile.gradeOwner === book.owner
  const available = new Set(updated.map(term => term.id))
  const previous = sameOwner ? state.grades : []
  const fresh = updated.flatMap(term => term.grades)
  const freshCourses = new Set(fresh.map(gradeKey))
  // Page results and older API snapshots have no semester ID. A matching
  // fresh grade supersedes them, even when the corrected score is lower.
  const grades = fresh.concat(previous.filter(row => row.semesterId
    ? !available.has(String(row.semesterId)) : !freshCourses.has(gradeKey(row))))
  if (!sameOwner) {
    state.grades = []
    state.gradeRanks = {}
    state.profile.gpa = null
  }
  const changed = applyTranscript(state, { grades, gpa: book.portraitGpa, harmony:true }, now)
  if (!grades.length) {
    state.grades = []
    state.sync.gradeBaselineSignature = gradeSnapshotSignature([])
    state.sync.gradeBaselineReady = true
    if (book.portraitGpa != null) state.profile.gpa = book.portraitGpa
  }
  state.profile.gradeOwner = book.owner
  state.gradeRanks = Object.fromEntries(grades.filter(row => row.rank).map(row => [row.id, row.rank]))
  return changed
}

export function gradeRank(ranks, row) {
  return ranks[row.courseId || row.id]
}

export function applyHarmonyBus(previous, snapshot) {
  if (!snapshot.trips && !snapshot.reservations) throw new Error('校车未返回可用的数据')
  const sameOwner = previous.owner === snapshot.owner
  const trips = snapshot.trips?.map(row => ({
    ...row, routeId: row.route, routeName: row.route, departTime: row.time, hint: row.note,
  })) ?? (sameOwner ? previous.trips : [])
  const reservations = snapshot.reservations?.map(row => ({
    ...row, routeName: row.route, departTime: row.time,
  })) ?? (sameOwner ? previous.reservations : [])
  const routes = [...new Set(trips.map(row => row.routeName))].map(name => ({ objId: name, name }))
  return { trips, reservations, routes, no: '', owner: snapshot.owner }
}

export function shouldNotifyChange(previousSignature, nextSignature, noticesEnabled) {
  return Boolean(noticesEnabled && previousSignature && previousSignature !== nextSignature)
}

export function formatGradeMetric(value) {
  return finiteValue(value)?.toFixed(3) ?? '—'
}

export function formatCoursePoint(value) {
  const point = finiteValue(value)
  return point == null ? '—' : (Math.round(point * 10) / 10).toFixed(1)
}

export function gradeStats(state) {
  const average = (field) => {
    const rows = state.grades.filter(row => finiteValue(row[field]) != null && finiteValue(row.credits) > 0)
    const weight = rows.reduce((n,row) => n + +row.credits, 0)
    return weight ? rows.reduce((n,row) => n + +row[field] * +row.credits, 0) / weight : null
  }
  return {
    gpa: formatGradeMetric(finiteValue(state.profile?.gpa) ?? average('point')),
    weighted: formatGradeMetric(average('score')),
    credits: state.grades.length ? state.grades.reduce((n,row) => n + (numeric(row.credits) || 0), 0).toFixed(1) : '—',
  }
}

const courseKey = row => `${String(row.code || '').trim().toLowerCase()}|${gradeKey(row)}`
const manual = row => row.source === 'manual' || (!row.source && String(row.id).startsWith('course-'))
function scheduleByName(courses, exams, semester) {
  const names = new Map()
  function weeks(slot) {
    const raw = Array.isArray(slot.weekIndexes) && slot.weekIndexes.length
      ? slot.weekIndexes.map(Number)
      : String(slot.weekRange || '').match(/\d+(?:\s*[-~至–]\s*\d+)?/g)?.flatMap(part => {
        const [start, end = start] = part.split(/[-~至–]/).map(Number)
        return Array.from({length:Math.min(60, end)-start+1}, (_, i) => start+i)
      }) || Array.from({length:Math.max(1,Number(semester?.weekCount)||18)}, (_,i)=>i+1)
    const rule = String(slot.repeatRule || '').toUpperCase()
    return [...new Set( raw.filter(n => n > 0 && n <= 60 &&
      !((rule === 'ODD' || rule.includes('单')) && n % 2 === 0) &&
      !((rule === 'EVEN' || rule.includes('双')) && n % 2 === 1)) )].sort((a,b)=>a-b).join(',')
  }
  function add(name, value) {
    if (!names.has(name)) names.set(name, [])
    names.get(name).push(value)
  }
  for (const course of courses) {
    const slots = (course.timeSlots || []).map(slot => ({ day:slot.dayOfWeek || slot.weekday,
      sections:slot.classSections, weeks:weeks(slot), location:String(slot.location || course.location || '').replace(/\s+/g,' ').trim(),
      teacher:String(slot.teacher || course.teacher || '').replace(/\s+/g,' ').trim() }))
      .sort((a,b)=>JSON.stringify(a).localeCompare(JSON.stringify(b)))
    add(course.name, JSON.stringify(slots))
  }
  for (const exam of exams) add(exam.name || exam.course, snapshotSignature([exam], ['date','startTime','endTime','location','seat','type']))
  return new Map([...names].map(([name, items]) => [name, JSON.stringify(items.sort())]))
}

export function applySchedule(state, result) {
  const term = result.semesters?.[0]
  if (!term?.id || !Array.isArray(result.courses)) throw new Error('课表数据暂不完整')
  const existing = state.semesters.find(s => s.id === term.id || s.dataSemester === term.id)
    || state.semesters.find(s => s.name === term.name && (!s.startDate || !term.startDate || s.startDate === term.startDate))
  const id = existing?.id || term.id
  const before = state.courses.filter(c => c.semesterId === id)
  const matchesExam = e => e.semesterId === id || e.semesterId === term.id
  const oldExams = state.exams.filter(matchesExam)
  const freshExamSnapshot = Array.isArray(result.exams) && !(result.pageOnly && result.exams.length < oldExams.length)
  const incoming = new Map(result.courses.map(c => [courseKey(c), { ...c, semesterId: id, source: 'portal' }]))
  if (!incoming.size && before.some(c => !manual(c))) throw new Error('课表数据暂不完整')
  const kept = []
  for (const saved of before) {
    const key = courseKey(saved)
    const row = incoming.get(key)
    // Backups predating source tags may contain locally-created courses.
    if (manual(saved) || (result.pageOnly && (!row || row.timeSlots.length < saved.timeSlots?.length))) {
      kept.push(saved)
      incoming.delete(key)
    } else if (row) {
      row.id = saved.id
      row.notes = saved.notes
      row.color = saved.color
      row.assessmentMethod = saved.assessmentMethod || row.assessmentMethod
    } else if (saved.source !== 'portal') kept.push(saved)
  }
  const next = kept.concat([...incoming.values()])
  const exams = freshExamSnapshot
    ? result.exams.map(exam => ({ ...exam, semesterId: id })) : oldExams
  const merged = { ...term, id, examSyncFailed: !freshExamSnapshot }
  if (existing) {
    if (existing.sectionTimes?.length) {
      merged.sectionTimes = existing.sectionTimes
      merged.sectionCount = existing.sectionCount
    }
    if (!term.startDate || !term.endDate || existing.customDates) {
      for (const field of ['startDate','endDate','weekCount','customDates']) merged[field] = existing[field]
    }
  }
  state.semesters = state.semesters.filter(s => s.id !== id).concat(merged)
  state.courses = state.courses.filter(c => c.semesterId !== id).concat(next)
  state.exams = state.exams.filter(e => !matchesExam(e)
    && !(freshExamSnapshot && !String(e.semesterId || '').trim())).concat(exams)
  if (result.profileName) state.profile.name = result.profileName
  if (/^[A-Za-z0-9_-]{3,40}$/.test(String(result.studentId || ''))) state.profile.studentId = String(result.studentId)
  if (!existing || !state.sync.schedule || !state.preferences.scheduleNotices) return []
  const previous = scheduleByName(before, oldExams, term)
  const current = scheduleByName(next, exams, term)
  return [...new Set([...previous.keys(), ...current.keys()])].filter(name => name && previous.get(name) !== current.get(name))
}
