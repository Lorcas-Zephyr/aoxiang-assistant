import { sectionTimes } from './scheduleMath.js'

export const classroomUrl = 'https://idle-classroom.nwpu.edu.cn/h5/'
export const ALL = '-2'
const DAY = 86400000
const offset = 8 * 3600000
const invalid = () => { throw new Error('学校返回的教室数据不完整，请刷新或查看官方页面') }

export function chinaDate(ms) {
  if (!Number.isFinite(ms) || !Number.isFinite(new Date(ms + offset).getTime())) invalid()
  return new Date(ms + offset).toISOString().slice(0, 10)
}
export function addDays(date, n) {
  return chinaDate(Date.parse(date + 'T00:00:00+08:00') + n * DAY)
}
export const weekday = date => new Date(date + 'T00:00:00Z').getUTCDay() || 7

export function roomTimes(date, campus) {
  const times = sectionTimes(null, new Date(date + 'T12:00:00'), campus)
  // The school service includes unit 13 even on the 12-period Youyi timetable.
  return campus.includes('友谊') ? times.slice(0, 12) : times
}

export function defaultPeriod(campus, now = Date.now()) {
  const date = chinaDate(now)
  const time = new Date(now + offset).toISOString().slice(11, 16)
  const unit = roomTimes(date, campus).findIndex(item => item.end > time) + 1
  return unit ? {date, unit} : {date: addDays(date, 1), unit: 1}
}

function list(rows) {
  if (!Array.isArray(rows)) invalid()
  return rows
}
function label(value) {
  if (typeof value !== 'string' || !value.trim()) invalid()
  return value.trim()
}
export function names(rows) {
  return [...new Set(list(rows).map(label).filter(item => item !== ALL && item !== '全部'))]
}

export function dictionaries(data, campus) {
  const weeks = list(data.week).map(row => {
    const start = chinaDate(Number(row.startDay)), end = chinaDate(Number(row.endDay))
    const number = Number(row.weekOfSemester)
    if (weekday(start) !== 1 || end !== addDays(start, 6) || !Number.isInteger(number) || number < 1) invalid()
    return {start, end, number}
  }).sort((a,b) => a.start.localeCompare(b.start))
  const limit = roomTimes(weeks[0]?.start || chinaDate(Date.now()), campus).length
  const units = [...new Set(list(data.unit).map(Number))].sort((a,b) => a-b)
    .filter(n => n <= limit)
  if (!units.length || units.some((n,i) => n !== i+1)) invalid()
  const seats = list(data.seats).filter(row => String(row.code) !== ALL)
    .map(row => ({name: label(row.name), code: String(row.code)}))
  return {weeks, units, buildings: names(data.building), types: names(data.roomtype), seats}
}

export function queryFor(mode, form, week, current = 1) {
  if (!week || form.date < week.start || form.date > week.end) throw new Error('所选日期暂无教学周，请选择其他日期')
  const {campus, building, roomType, seatCode, first, last} = form
  const params = {campus, building, weekOfSemester: week.number, startDateOfWeek: week.start, endDateOfWeek: week.end}
  if (mode !== 'table') Object.assign(params, {roomType, seatCode})
  if (mode === 'detail') {
    if (!(first >= 1 && first <= last && last <= roomTimes(form.date, campus).length)) throw new Error('请重新选择节次')
    Object.assign(params, {classroom: ALL, current, weekday: weekday(form.date), startUnit: first, endUnit: last})
  }
  return {mode, params}
}

export function detailPage(data, current, previous = []) {
  if (data?.total == null || data.pages == null) invalid()
  const total = Number(data.total), pages = Number(data.pages)
  if (Number(data.current) !== current || !Number.isInteger(total) || total < 0 ||
      !Number.isInteger(pages) || pages < 0 || (total && !pages)) invalid()
  const seen = new Map(previous.map(item => [item.key, item]))
  if (total && current <= pages && !list(data.records).length) invalid()
  for (const row of list(data.records)) {
    const building = label(row.building), name = label(row.classroom)
    const key = row.roomKey || [row.campus, building, name].join('|')
    seen.set(key, {key, building, name, type:String(row.roomType || ''), seat: String(row.seat || '')})
  }
  return {rooms: [...seen.values()], current, total, pages}
}

function rowsFor(data, date) {
  const day = weekday(date)
  if (chinaDate(Number(data.dateMap?.[day])) !== date) invalid()
  return list(data.countMap?.[day])
}

export function roomDay(data, date, units) {
  return rowsFor(data, date).map(row => {
    const free = list(row.unitList).map(Number).filter(n => units.includes(n))
    return { name: label(row.classroomName), free: [...new Set(free)] }
  }).sort((a,b) => b.free.length - a.free.length)
}

export function weeklyCounts(data, start, units) {
  return Array.from({length:7}, (_,i) => {
    const date = addDays(start, i)
    const rows = rowsFor(data, date)
    const counts = units.map(unit => {
      const value = rows.find(row => Number(row.unit) === unit)?.num
      if (value == null || !Number.isInteger(+value) || +value < 0) invalid()
      return +value
    })
    return {date, counts}
  })
}
