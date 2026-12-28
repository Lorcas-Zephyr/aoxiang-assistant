import { publicationValue } from './gradeTime.js'
import { defaultTimes, dateKey, mondayOf, pad } from './scheduleMath.js'
import { bestGrades } from './syncDiff.js'
const text = (value) => String(value ?? '').trim()
const cleanStudentName = (value) => {
  const name = typeof value === 'string' ? value.trim() : ''
  return name.length <= 40 && /^\p{L}[\p{L}\p{M}·.'’ –-]*$/u.test(name)
    && !['null','undefined','未登录','已登录'].includes(name.toLowerCase()) ? name : ''
}
const cleanStudentId = (value) => {
  const id = text(value)
  return /^[A-Za-z0-9_-]{3,40}$/.test(id) ? id : ''
}
const number = (value) => {
  const parsed = Number.parseFloat(String(value ?? '').replace(/[^0-9.\-]/g, ''))
  return Number.isFinite(parsed) ? parsed : null
}


function findProfileName(value, depth=0, studentContext=false, seen=new Set()) {
  if (!value || typeof value !== 'object' || depth > 5 || seen.has(value)) return ''
  seen.add(value)
  const nameKeys = studentContext
    ? ['realName','studentName','stdName','nameZh','name','displayName']
    : ['studentName','stdName','realName']
  for (const key of nameKeys) {
    const candidate = cleanStudentName(value[key])
    if (candidate) return candidate
  }
  for (const key of ['student','studentInfo','studentProfile','profile','userInfo','data','result','user','stdInfo','studentDto']) {
    const inProfile = studentContext || !['data','result'].includes(key)
    const found=findProfileName(value[key],depth+1,inProfile,seen)
    if(found)return found
  }
  if (Array.isArray(value)) {
    for (const child of value) {
      const found=findProfileName(child,depth+1,studentContext,seen)
      if(found)return found
    }
  }
  return ''
}

function gradeScore(value, harmony) {
  if (!harmony) return number(value)
  const raw = text(value)
  return raw && Number.isFinite(Number(raw)) ? Number(raw) : raw || null
}

function gradeRows(responses = [], harmony = false) {
  const rows = []
  for (const response of responses || []) {
    const semesters = response?.semesterId2studentGrades || {}
    for (const [termId, grades] of Object.entries(semesters)) {
      for (const grade of Array.isArray(grades) ? grades : []) {
        if (!grade) continue
        const point = number(grade.gp)
        const score = gradeScore(grade.gaGrade, harmony)
        if (grade.published === false && point == null && (score == null || typeof score === 'string')) continue
        const course = grade.course || {}
        const name = text(course.nameZh || grade.lessonNameZh)
        if (!name) continue
        rows.push({
          course: name,
          ...(harmony ? { semesterId:termId } : {}),
          credits: number(course.credits) || 0,
          point,
          score,
          category: '课程',
          detail: text(grade.gradeDetail).replace(/&nbsp;/gi, ' ').replace(/<[^>]*>/g, ' ').replace(/\s+/g, ' ').trim(),
          courseId: text(course.id),
          publishedAt: publicationValue(grade),
          semesterStart: text(grade.semester?.startDate || response.id2semesters?.[termId]?.startDate),
          gradeId: text(grade.id),
        })
      }
    }
  }
  return bestGrades(rows)
}

function findGpa(value, depth = 0) {
  if (!value || depth > 6 || typeof value !== 'object') return null
  const keys = Object.keys(value)
  const match = keys.find((key) => ['gpa','avgpa','avggpa','averagegpa','studentgpa','cumulativegpa','平均绩点','平均学分绩点'].includes(key.replace(/[\s_-]/g, '').toLowerCase()))
  if (match) {
    const candidate = value[match]
    const parsed = number(candidate && typeof candidate === 'object' ? candidate.value ?? candidate.data ?? candidate.text : candidate)
    if (parsed != null && parsed >= 0 && parsed <= 5) return parsed
  }
  for (const child of Object.values(value)) {
    const result = findGpa(child, depth + 1)
    if (result != null) return result
  }
  return null
}

function classRanks(response) {
  const source = response?.courseItemMap
  if (!source || typeof source !== 'object') return null
  const out = {}
  for (const [id, item] of Object.entries(source)) {
    const rank = Number(item?.stdLessonRank)
    const count = Number(item?.stdCount)
    if (id && rank > 0 && count > 0) out[id] = `${rank}/${count}`
  }
  return out
}

function compressWeeks(weeks) {
  const sorted = [...new Set((weeks || []).map(Number).filter((n) => n > 0))].sort((a, b) => a - b)
  const parts = []
  for (let i = 0; i < sorted.length;) {
    let end = i
    while (end + 1 < sorted.length && sorted[end + 1] === sorted[end] + 1) end++
    parts.push(end === i ? `${sorted[i]}` : `${sorted[i]}-${sorted[end]}`)
    i = end + 1
  }
  return parts.join(',')
}

function courseScheduleText(slot) {
  const weeks = compressWeeks(slot.weekIndexes)
  const odd = slot.weekRule === 'ODD' ? '单' : slot.weekRule === 'EVEN' ? '双' : ''
  const end = Number(slot.endUnit || slot.startUnit)
  return `${weeks}${odd ? `(${odd})` : ''}周 星期${'一二三四五六日'[Number(slot.weekday) - 1]} 第${slot.startUnit}${end !== Number(slot.startUnit) ? `-${end}` : ''}节`
}

function scheduleFromPage(data) {
  const term = data.semesters?.[0] || {}
  const id = text(term.id || term.dataSemester || data.courses?.[0]?.dataSemester || 'current')
  const activities = []
  for (const course of data.courses || []) {
    if (course.dataSemester && String(course.dataSemester) !== id) continue
    for (const segment of text(course.scheduleText).split(/[;；]/)) {
      const match = segment.match(/(?:星期|周)([一二三四五六日天])\s*第?\s*(\d+)(?:\s*[-~至–]\s*(\d+))?\s*节/)
      if (!match) continue
      const prefix = segment.slice(0,match.index)
      const weekIndexes = []
      for (const range of prefix.matchAll(/(\d+)(?:\s*[-~至–]\s*(\d+))?/g)) {
        for (let n=+range[1]; n<=Math.min(60,Number(range[2] || range[1])); n++) {
          if (n>0 && (!segment.includes('单') || n%2) && (!segment.includes('双') || !(n%2))) weekIndexes.push(n)
        }
      }
      activities.push({ courseName:course.name, courseCode:course.code, teachers:[course.teacher || ''],
        credits:course.credits, room:course.location, weekday:'一二三四五六日'.indexOf(match[1].replace('天','日'))+1,
        startUnit:match[2], endUnit:match[3] || match[2], weekIndexes })
    }
  }
  if (!activities.length) throw new Error('未读取到课程时段')
  return parseSchedule({semester:{...term,id},studentId:data.studentId,printData:{activities},examRows:data.exams})
}

function parseSchedule(raw, harmony = false) {
  const semester = raw?.semester || {}
  const printData = raw?.printData || {}
  const studentTable = printData?.studentTableVm
  const activities = studentTable?.activities || printData?.activities || []
  const semesterId = text(semester.id || semester.code || 'current')
  const semesterName = text(semester.nameZh || semester.name || semester.code || '当前学期')
  const courseMap = new Map()
  const seen = new Set()
  for (const activity of activities) {
    const name = text(activity.courseName)
    const weekday = Number(activity.weekday)
    const start = Number(activity.startUnit)
    const end = Number(harmony ? activity.endUnit : activity.endUnit || start)
    if (!name || ![weekday,start,end].every(Number.isInteger) || weekday < 1 || weekday > 7 || start < 1 || end < start || end > 24) {
      if (harmony) throw new Error('课表时段无效，已保留原课表')
      continue
    }
    if (harmony && activity.weekIndexes != null && (!Array.isArray(activity.weekIndexes) ||
      activity.weekIndexes.some(week => !Number.isInteger(+week) || +week < 1 || +week > 53))) {
      throw new Error('课表周次无效，已保留原课表')
    }
    const location = [activity.campus, activity.building, activity.room].map(text).filter((item, i, all) => item && all.indexOf(item) === i).join(' ')
    if (/网课|线上|在线/.test(`${name} ${location}`)) continue
    const teachers = (activity.teachers || []).map((item) => text(typeof item === 'object' ? item.nameZh || item.name || item.teacherName : item)).filter(Boolean)
    const teacher = [...new Set(teachers)].join('、')
    const slot = {
      weekday,
      startUnit: start,
      endUnit: end,
      classSections: Array.from({ length: end - start + 1 }, (_, i) => start + i),
      weekIndexes: Array.isArray(activity.weekIndexes) ? activity.weekIndexes.map(Number).filter((x) => x > 0) : [],
      weekRange: compressWeeks(activity.weekIndexes),
      repeatRule: '',
      teacher,
      location,
    }
    const code = text(activity.courseCode)
    const dedupeKey = `${name}|${code}|${courseScheduleText(slot)}|${location}|${teacher}`
    if (seen.has(dedupeKey)) continue
    seen.add(dedupeKey)
    const id = `${semesterId}:${code}:${name}`
    const key = `${code}|${name}`
    let course = courseMap.get(key)
    if (!course) {
      course = { id, name, course: name, code, semesterId, teacher, location, credits: number(activity.credits), timeSlots: [] }
      courseMap.set(key, course)
    }
    course.timeSlots.push(slot)
    if (!course.teacher) course.teacher = teacher
    if (!course.location) course.location = location
  }
  const courses = [...courseMap.values()].map((course) => ({
    ...course,
    dayOfWeek: course.timeSlots[0]?.weekday,
    startSection: Math.min(...course.timeSlots.flatMap((slot) => slot.classSections)),
  }))
  const start = mondayOf(`${text(semester.startDate)}T00:00:00`)
  const startDate = Number.isFinite(+start) ? dateKey(start) : ''
  const endDate = text(semester.endDate)
  const semesters = [{
    id: semesterId,
    name: semesterName,
    dataSemester: semesterId,
    startDate,
    endDate,
    weekCount: startDate && endDate ? Math.max(1, Math.floor((new Date(endDate) - new Date(startDate)) / 604800000)+1) : 18,
    sectionCount: 13,
    sectionTimes: defaultTimes,
  }]
  const exams = Array.isArray(raw?.examRows)
    ? raw.examRows.map((exam, index) => ({ ...exam, id: `${semesterId}-exam-${index}`, semesterId }))
    : null
  return {
    courses,
    semesters,
    exams,
    semesterId,
    profileName: cleanStudentName(studentTable?.name),
    studentId: cleanStudentId(studentTable?.id || raw?.studentId),
  }
}

function electricityBalance(response) {
  const showData = response?.map?.showData || {}
  for (const key of ['当前剩余电量','剩余电量','电费余额','剩余电费']) {
    const value = number(showData[key])
    if (value != null && value >= 0 && value < 100000) return value
  }
  return null
}

function parseBus(raw) {
  const routes = (raw.routes?.data?.filteredBusRoutes || []).map(r => ({
    objId:text(r.Objid || r.objId || r.ObjId), name:text(r.Name || r.name), type:text(r.Type || r.type),
    startStation:text(r.StartStation || r.startStation), endStation:text(r.EndStation || r.endStation),
    studentCharge:text(r.StudentCharge ?? r.studentCharge), staffCharge:text(r.TeacherStaffCharge ?? r.teacherStaffCharge),
  }))
  const clock = value => {
    const m = text(value).match(/(\d{1,2}):(\d{2})/)
    return m ? `${pad(m[1])}:${m[2]}` : ''
  }
  const reservations = (raw.reservations?.data?.list || raw.reservations?.data?.List || []).map(r => {
    const date = text(r.ccrq || r.CCRQ || r.yyrq || r.YYRQ || r.date || r.Date).match(/(\d{4})[-/](\d{1,2})[-/](\d{1,2})/)
    return {
      orderNo:text(r.yydh || r.YYDH || r.orderNo || r.OrderNo || r.yybh),
      status:text(r.yyzt || r.YYZT || r.status || r.Status), reviewer:text(r.shr || r.SHR || r.reviewer),
      routeName:text(r.xlmc || r.XLMC || r.routeName || r.lineName || r.Name || r.name),
      date:date ? `${date[1]}-${pad(date[2])}-${pad(date[3])}` : '',
      departTime:clock(r.fcsj || r.FCSJ || r.sjd || r.SJD || r.departTime || r.time || r.Time),
      fee:text(r.fy ?? r.FY ?? r.fee), driverPhone:text(r.yktyfddh || r.YKTYFDDH || r.driverPhone),
    }
  })
  const trips = []
  for (const group of raw?.tripGroups || []) {
    for (const trip of group.items || []) {
      const capacity = number(trip.kyyrs)
      const booked = number(trip.yyrs) || 0
      trips.push({
        date: group.date,
        routeId: group.routeId,
        routeName: group.routeName,
        objId: text(trip.objId || trip.Objid),
        departTime: clock(trip.fcsj || trip.FCSJ),
        deadline:text(trip.yyjzxx || trip.YYJZXX), hint:text(trip.tsxx || trip.TSXX), note:text(trip.bcms || trip.BCMS),
        capacity: capacity ?? 0,
        booked,
        remaining: capacity > 0 ? Math.max(0,capacity-booked) : -1,
        open: [true,1,'1','true'].includes(trip.sfkyy),
      })
    }
  }
  return { no: text(raw.no), routes, reservations, trips, routesComplete: Boolean(raw.routesComplete), reservationsComplete: Boolean(raw.reservationsComplete), tripsComplete: Boolean(raw.tripsComplete), reservationError: text(raw.reservationError) }
}

const phaseTargets = {
  grade_api_raw: 'grades', data: 'grades', schedule_api_raw: 'schedule', schedule_data: 'schedule',
  electricity_api_raw: 'electricity', electricity_data: 'electricity', bus_api_raw: 'bus', network_fee_data: 'networkFee',
}
export function parsePortalResult(target, payload, harmony = false) {
  const expected = phaseTargets[payload?.phase]
  if (expected && target !== expected) return null
  switch (payload?.phase) {
    case 'grade_api_raw': {
      if (payload.complete === false || payload.failedSemesterCount > 0) throw new Error('成绩数据暂不完整')
      const grades = gradeRows(payload.gradeResponses, harmony)
      if (!grades.length) throw new Error('未读取到成绩')
      return {
        target,
        grades,
        ...(harmony ? { harmony:true } : {}),
        gpa: findGpa(payload.gpaResponse?.stdGpaRankDto) ?? findGpa(payload.gpaResponse),
        gradeRanks: classRanks(payload.rankResponse),
        profileName: findProfileName(payload.studentProfile,0,true) || findProfileName(payload.gradeResponses) || findProfileName(payload.gpaResponse),
        studentId: cleanStudentId(payload.studentId),
      }
    }
    case 'data': {
      const grades = (payload.rows || []).map((row) => Array.isArray(row) ? ({ course: text(row[0]), credits: number(row[1]) || 0, point: number(row[2]), score: gradeScore(row[3], harmony), category: '课程', detail: text(row[4]), courseId: text(row[5]), publishedAt: publicationValue({ publishedAt: row[6] }) }) : row)
      return { target, grades: bestGrades(grades), profileName: cleanStudentName(payload.profileName), pageOnly: true, ...(harmony ? { harmony:true } : {}) }
    }
    case 'schedule_api_raw': {
      const result = parseSchedule(payload, harmony)
      return { target, ...result }
    }
    case 'schedule_data': {
      const data = payload.payload || {}
      const result = scheduleFromPage(data)
      return { target, ...result, profileName: cleanStudentName(data.profileName), studentId: cleanStudentId(data.studentId), pageOnly:true }
    }
    case 'electricity_api_raw': {
      const balance = electricityBalance(payload.response)
      if (balance == null) throw new Error('未读取到电量')
      return { target, balance }
    }
    case 'electricity_data': {
      const balance = number(payload.balance)
      if (balance == null || balance < 0) throw new Error('未读取到电量')
      return { target, balance }
    }
    case 'bus_api_raw': {
      if (!payload.reservationsComplete && !payload.tripsComplete) throw new Error(payload.reservationError || '校车数据暂不可用')
      return { target, bus: parseBus(payload) }
    }
    case 'network_fee_data': {
      const balance = number(payload.balance)
      if (balance == null) throw new Error('未读取到网费余额')
      return { target, balance }
    }
    case 'account_locked': throw new Error(payload.message || '账号已锁定')
    case 'target_error': throw new Error(payload.message || '数据读取失败')
    default: return null
  }
}

export function parseNetworkFeeText(value) {
  const body = String(value || '').replace(/\s+/g, ' ')
  const match = body.match(/(?:账户总余额|账户余额|可用余额|总余额)\s*[：:]?\s*(?:¥|￥)?\s*(-?\d+(?:\.\d{1,2})?)/)
  if (!match) return null
  const balance = Number(match[1])
  return Number.isFinite(balance) ? balance : null
}
