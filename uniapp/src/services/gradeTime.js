// The grade API's `published` is a boolean. Only explicit date fields belong here.
const publicationKeys = [
  'publishedAt', 'publishTime', 'publishDate', 'publishedTime', 'publishedDate',
  'publishDateTime', 'publishedDateTime', 'gradePublishTime', 'gradePublishDate',
  'releaseTime', 'releasedAt', 'announcementTime', 'announceTime', '成绩发布时间',
  '公布时间', '发布时间', '出分时间', 'gradeDate', 'resultTime', 'scoreTime', 'scoreDate',
]

function timestamp(value) {
  if (typeof value !== 'string' && typeof value !== 'number') return null
  const raw = String(value).trim()
  if (/^(?:\d{10}|\d{13})$/.test(raw)) return Number(raw) * (raw.length === 10 ? 1000 : 1) || null
  const match = raw.match(/^(\d{4})[-./年](\d{1,2})[-./月](\d{1,2})日?(?:[T ](\d{1,2}):(\d{2})(?::(\d{2})(?:\.(\d+))?)?(Z|[+-]\d{2}:?\d{2})?)?$/)
  if (!match) return null
  const [, year, month, day, hour = '0', minute = '00', second = '00', fraction = '', offset = '+08:00'] = match
  if (+month < 1 || +month > 12 || +day < 1 || +day > new Date(Date.UTC(+year, +month, 0)).getUTCDate() || +hour > 23) return null
  // A date without an offset is campus time even if the device is in another zone.
  const local = `${year}-${month.padStart(2, '0')}-${day.padStart(2, '0')}T${hour.padStart(2, '0')}:${minute}:${second}`
  const time = Date.parse(`${local}.${fraction.slice(0, 3).padEnd(3, '0')}${offset.replace(/^([+-]\d\d)(\d\d)$/, '$1:$2')}`)
  return Number.isFinite(time) ? time : null
}

export function publicationValue(row) {
  for (const key of publicationKeys) {
    if (timestamp(row?.[key]) != null) return String(row[key]).trim()
  }
  return ''
}

export function gradePublishedAt(row) {
  return timestamp(publicationValue(row))
}

export function mergeGradeChronology(previous, next, now) {
  const key = row => String(row.course || row.name || '').trim().replace(/\s+/g, ' ').toLowerCase()
  const saved = new Map(previous.map(row => [key(row), row]))
  return next.map(row => {
    const old = saved.get(key(row))
    const same = old && !(row.gradeId && old.gradeId && String(row.gradeId) !== String(old.gradeId))
    return {
      ...row,
      publishedAt: publicationValue(row) || (same ? publicationValue(old) : ''),
      firstSeenAt: same ? old.firstSeenAt || 0 : saved.size ? now : 0,
      semesterStart: row.semesterStart || (same && old.semesterStart) || '',
      gradeId: row.gradeId || (same && old.gradeId) || '',
    }
  })
}

export function newestGradesFirst(rows) {
  return rows.map((row, index) => ({
    row, index,
    time: gradePublishedAt(row) ?? timestamp(row.firstSeenAt) ?? 0,
    term: timestamp(row.semesterStart || row.semester?.startDate) ?? 0,
    id: /^\d+$/.test(row.gradeId) ? Number(row.gradeId) : 0,
  })).sort((a, b) => b.time - a.time || b.term - a.term || b.id - a.id || a.index - b.index)
    .map(item => item.row)
}
