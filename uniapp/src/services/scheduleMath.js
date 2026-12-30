export function mondayOf(value) {
  const date = new Date(value)
  date.setHours(0, 0, 0, 0)
  const day = date.getDay() || 7
  date.setDate(date.getDate() - day + 1)
  return date
}

export function semesterWeek(dateValue, semester) {
  if (!semester?.startDate) return 1
  const date = mondayOf(dateValue)
  const start = mondayOf(`${semester.startDate}T00:00:00`)
  return Math.max(1, Math.round((date - start) / 604800000) + 1)
}

function listedWeek(slot, week) {
  if (Array.isArray(slot.weekIndexes) && slot.weekIndexes.length) return slot.weekIndexes.map(Number).includes(week)
  const rule = String(slot.repeatRule || '').toUpperCase()
  if ((rule === 'ODD' || rule.includes('单')) && week % 2 !== 1) return false
  if ((rule === 'EVEN' || rule.includes('双')) && week % 2 !== 0) return false
  const range = String(slot.weekRange || '').trim()
  if (!range) return true
  const normalized = range.replace(/[周次]/g, '').replace(/[，、]/g, ',')
  return normalized.split(',').some((part) => {
    const numbers = part.match(/\d+/g)?.map(Number) || []
    if (numbers.length === 1) return numbers[0] === week
    if (numbers.length > 1) return week >= numbers[0] && week <= numbers[1]
    return false
  })
}

export function courseOccurs(course, week, weekday) {
  const slots = Array.isArray(course.timeSlots) && course.timeSlots.length ? course.timeSlots : [course]
  return slots.some((slot) => Number(slot.dayOfWeek || slot.weekday || course.dayOfWeek || course.weekday) === weekday && listedWeek(slot, week))
}

export function slotsForDay(course, weekday) {
  const slots = Array.isArray(course.timeSlots) && course.timeSlots.length ? course.timeSlots : [course]
  return slots.filter((slot) => Number(slot.dayOfWeek || slot.weekday || course.dayOfWeek || course.weekday) === weekday)
}

const FRIENDSHIP_SUMMER = [['08:00','08:50'],['09:00','09:50'],['10:10','11:00'],['11:10','12:00'],['12:20','13:05'],['13:05','13:50'],['14:30','15:20'],['15:30','16:20'],['16:40','17:30'],['17:40','18:30'],['19:30','20:20'],['20:30','21:20'],['21:30','22:20']]
const FRIENDSHIP_WINTER = [['08:00','08:50'],['09:00','09:50'],['10:10','11:00'],['11:10','12:00'],['12:20','13:05'],['13:05','13:50'],['14:00','14:50'],['15:00','15:50'],['16:10','17:00'],['17:10','18:00'],['19:00','19:50'],['20:00','20:50'],['21:00','21:50']]

export function sectionStartFor(course, weekday, section, date, semester) {
  const slot = slotsForDay(course, weekday)[0] || course.timeSlots?.[0] || course
  const location = String(slot.location || course.location || '')
  return sectionTimes(semester, new Date(date), location)[section-1]?.start || `第${section}节`
}

export function eventOccursOn(event, dateValue) {
  const target = new Date(dateValue)
  const start = new Date(`${String(event.date || '').slice(0, 10)}T00:00:00`)
  if (Number.isNaN(target.getTime()) || Number.isNaN(start.getTime()) || target < start) return false
  const days = Math.round((target.setHours(0, 0, 0, 0) - start.setHours(0, 0, 0, 0)) / 86400000)
  if (!event.weekly) return days === 0
  const weeks = Math.max(1, Number(event.repeatWeeks) || 1)
  return days % 7 === 0 && days / 7 < weeks
}

export const defaultTimes = [
  ['08:30','09:15'],['09:25','10:10'],['10:30','11:15'],['11:25','12:10'],
  ['12:20','13:05'],['13:05','13:50'],['14:00','14:45'],['14:55','15:40'],
  ['16:00','16:45'],['16:55','17:40'],['19:00','19:45'],['19:55','20:40'],['20:40','21:25'],
].map(([start,end]) => ({start,end}))
export const pad = n => String(n).padStart(2,'0')
export const dateKey = d => `${d.getFullYear()}-${pad(d.getMonth()+1)}-${pad(d.getDate())}`
function examTime(value) {
  const match = /^([01]?\d|2[0-3]):([0-5]\d)(?::[0-5]\d)?$/.exec(String(value ?? '').trim())
  return match ? pad(match[1]) + ':' + match[2] : ''
}

export function examsForList(exams, now = new Date()) {
  const today = dateKey(now)
  const clock = pad(now.getHours()) + ':' + pad(now.getMinutes())
  const upcoming = [], finished = []
  for (const exam of exams) {
    const start = examTime(exam.startTime)
    const end = examTime(exam.endTime)
    // 缺少结束时间时，当天仍按未结束处理。
    if (exam.date < today || (exam.date === today && end && end <= clock)) {
      finished.push({ exam, key: [exam.date, end || start, start].join(' ') })
    } else {
      upcoming.push({ exam, key: [exam.date, start || end].join(' ') })
    }
  }
  upcoming.sort((a, b) => a.key.localeCompare(b.key))
  finished.sort((a, b) => b.key.localeCompare(a.key))
  return upcoming.concat(finished).map(row => row.exam)
}

export function shiftDate(d, days) {
  const next = new Date(d)
  next.setDate(next.getDate() + days)
  return next
}
export function sectionTimes(semester, date, location) {
  if (location?.includes('友谊')) {
    const month = date.getMonth() + 1
    return (month >= 5 && month <= 9 ? FRIENDSHIP_SUMMER : FRIENDSHIP_WINTER).map(([start,end]) => ({start,end}))
  }
  return semester?.sectionTimes?.length ? semester.sectionTimes : defaultTimes
}
export function selectedSemester(state, date = new Date()) {
  const today = dateKey(date)
  return state.semesters.find(s => s.id === state.preferences.selectedSemesterId) ||
    state.semesters.find(s => s.startDate <= today && s.endDate >= today) || state.semesters[0]
}
export function slotLabel(slot) {
  const day = '一二三四五六日'[Number(slot.dayOfWeek || slot.weekday)-1]
  const sections = slot.classSections || [slot.startSection]
  const rule = /ODD|单/.test(slot.repeatRule) ? '单' : /EVEN|双/.test(slot.repeatRule) ? '双' : ''
  const range = slot.weekRange || slot.weekIndexes?.join(',')
  return `周${day} ${sections[0]}${sections.length > 1 ? '–' + sections.at(-1) : ''}节${range ? ` · ${range}${rule}周` : ''}`
}
export function entriesForDate(state, date, semester = selectedSemester(state), all = false) {
  const key = dateKey(date), day = date.getDay() || 7
  const week = semesterWeek(date, semester)
  const entries = []
  if ((!semester?.startDate || key >= semester.startDate) && (!semester?.endDate || key <= semester.endDate) && (!semester?.weekCount || week <= semester.weekCount)) {
    for (const course of state.courses) {
      if (semester && course.semesterId && course.semesterId !== semester.id) continue
      for (const slot of slotsForDay(course, day)) {
        if (!listedWeek(slot, week)) continue
        const first = Number(slot.classSections?.[0] || slot.startSection || 1)
        const last = Number(slot.classSections?.at(-1) || slot.endSection || first)
        const location = slot.location || course.location || ''
        const times = sectionTimes(semester, date, location)
        entries.push({ ...course, slot, first, last, location, teacher: slot.teacher || course.teacher,
          startTime: times[first-1]?.start || `第${first}节`, endTime: times[last-1]?.end || '',
          kind: '课程', name: course.name || course.course, date:key })
      }
    }
  }
  if (all || state.preferences.scheduleShowExams) {
    for (const exam of state.exams) {
      if (exam.date !== key) continue
      // Earlier Android releases stored portal IDs on exams and local UUIDs on terms.
      const known = exam.semesterId && state.semesters.find(s => s.id === exam.semesterId || s.dataSemester === exam.semesterId)
      if (!semester || !known || known.id === semester.id) {
        entries.push({ ...exam, kind:'考试', name:exam.name || exam.course, color:'#db635e' })
      }
    }
  }
  if (all || state.preferences.mattersEnabled) {
    for (const event of state.events) if (eventOccursOn(event, date)) entries.push({ ...event, date:key, kind:'日程', name:event.title })
  }
  return entries.sort((a,b) => String(a.startTime).localeCompare(String(b.startTime)))
}
export function eventConflict(state, candidate) {
  const start = new Date(`${candidate.date}T00:00:00`)
  const count = candidate.weekly ? Math.min(60, Number(candidate.repeatWeeks)) : 1
  for (let w = 0; w < count; w++) {
    const date = shiftDate(start, 7*w)
    const semester = state.semesters.find(s => s.startDate <= dateKey(date) && s.endDate >= dateKey(date)) || selectedSemester(state)
    const found = entriesForDate(state, date, semester, true).find(row =>
      !(row.kind === '日程' && row.id === candidate.id) && row.startTime < candidate.endTime && row.endTime > candidate.startTime)
    if (found) return `${found.date} ${found.startTime} · ${found.name}`
  }
  return ''
}
export function courseConflict(state, candidate) {
  const semester = state.semesters.find(s => s.id === candidate.semesterId)
  const candidates = state.courses.filter(row => row.semesterId === candidate.semesterId && row.id !== candidate.id)
  const slots = candidate.timeSlots
  for (let i=0; i<slots.length; i++) {
    const slot = slots[i]
    const start = Number(slot.startSection || slot.classSections?.[0]), end = Number(slot.endSection || slot.classSections?.at(-1) || start)
    for (const row of [...candidates, { name: candidate.name, timeSlots: slots.slice(0,i) }]) {
      for (const other of slotsForDay(row, Number(slot.dayOfWeek))) {
        const from = Number(other.startSection || other.classSections?.[0]), to = Number(other.endSection || other.classSections?.at(-1) || from)
        if (from > end || to < start) continue
        for (let week=1; week <= Math.min(60, semester?.weekCount || 17); week++) {
          if (listedWeek(slot, week) && listedWeek(other, week)) return `${row.name} · 第 ${week} 周`
        }
      }
    }
  }
  return ''
}
