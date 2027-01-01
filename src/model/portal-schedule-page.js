/* Executed inside the authenticated JWXT WebView. The app supplies a one-use reply URL. */
async function collectTimetable(replyUrl, today, reportProgress) {
  if (location.origin !== 'https://jwxt.nwpu.edu.cn' || !location.pathname.startsWith('/student/')) return
  const coursePath = '/student/for-std/course-table'
  const onCoursePage = location.pathname.replace(/\/$/, '') === coursePath
  let stage = 'course-page'

  function deliver(result) {
    const json = JSON.stringify(result)
    const bytes = new TextEncoder().encode(json)
    if (bytes.length > 1200000) return deliver({ ok: false, stage: 'size' })
    if (replyUrl === null) {
      window.__aoxiangPortalResult = json
      return
    }
    const data = btoa(Array.from(bytes, byte => String.fromCharCode(byte)).join(''))
      .replace(/\+/g, '-').replace(/\//g, '_')
    const size = 1000
    const count = Math.ceil(data.length / size)
    if (count > 2000) return deliver({ ok: false, stage: 'size' })
    window.__aoxiangReadChunk = index => {
      if (Number.isInteger(index) && index >= 0 && index < count) {
        location.href = `${replyUrl}/${index}/${count}/${data.slice(index * size, (index + 1) * size)}`
      }
    }
    window.__aoxiangReadChunk(0)
  }

  async function request(path, json = false) {
    const controller = new AbortController()
    const timeout = setTimeout(() => controller.abort(), 10000)
    try {
      const response = await fetch(path, { mode: 'same-origin', credentials: 'same-origin', cache: 'no-store',
        headers: json ? { Accept: 'application/json' } : undefined, signal: controller.signal })
      if (response.status === 401 || response.status === 403 || /\/student\/(?:sso-login|login)(?:[/?#]|$)/.test(response.url ?? '')) {
        stage = 'session'
        throw new Error('JWXT requires sign-in')
      }
      if (!response.ok) throw new Error('JWXT request failed')
      return json ? await response.json() : await response.text()
    } finally {
      clearTimeout(timeout)
    }
  }

  function parseSemesters(html) {
    const live = window.semesters
    if (onCoursePage && Array.isArray(live) && live.length) return live
    const embedded = html.match(/(?:var|const|let)\s+semesters\s*=\s*JSON\.parse\(\s*(['"])((?:\\[\s\S]|(?!\1)[^\\])*)\1\s*\)/)
    if (embedded) {
      const literal = embedded[1] === '"' ? `"${embedded[2]}"`
        : `"${embedded[2].replace(/\\'|\\.|"/g, token => token === "\\'" ? "'" : token === '"' ? '\\"' : token)}"`
      return JSON.parse(JSON.parse(literal))
    }
    const array = html.match(/(?:var|const|let)\s+semesters\s*=\s*(\[[\s\S]*?\])\s*;/)
    return array ? JSON.parse(array[1]) : []
  }

  function studentFromPage() {
    const input = document.querySelector('#studentId')
    const current = input?.value || window.studentId
    if (current) return current
    for (const item of (globalThis.performance?.getEntriesByType('resource') ?? []).slice().reverse()) {
      const id = item.name.match(/^https:\/\/jwxt\.nwpu\.edu\.cn\/student\/for-std\/course-table\/semester\/[^/?#]+\/print-data\/([^/?#]+)/)?.[1]
      if (id) return decodeURIComponent(id)
    }
    return ''
  }

  async function waitForStudent() {
    const deadline = Date.now() + 4000
    do {
      const student = studentFromPage()
      if (student) return student
      await new Promise(resolve => setTimeout(resolve, 200))
    } while (Date.now() < deadline)
    return ''
  }

  function renderedActivities(semester) {
    if (!onCoursePage) return null
    const control = document.querySelector('#allSemesters')
    const selected = control?.selectize?.items?.[0] || control?.value
    if (String(selected) !== String(semester.id)) return null
    const rows = []
    for (const cell of document.querySelectorAll('table.courseTable td.td-content')) {
      const weekday = Number([...cell.classList].find(value => /^[1-7]$/.test(value)))
      if (!weekday) continue
      const containers = [...cell.querySelectorAll(':scope > .tdHtml')]
      for (const container of containers.length ? containers : [cell]) {
        let name = ''
        let content = ''
        const add = () => {
          if (!name || /网课|线上|在线/.test(`${name} ${content}`)) return true
          const records = [...content.matchAll(/[（(]\s*([\d,，、~～\-—\s]+)周?\s*([单双])?周?\s*[)）]\s*[（(]\s*(\d+)(?:\s*[-~～—]\s*(\d+))?\s*节\s*[)）]\s*([^（(]*)/g)]
          if (!records.length) return false
          for (const [, ranges, parity, first, last, detail] of records) {
            const weeks = new Set()
            for (const range of ranges.trim().split(/[,，、]/)) {
              const match = range.trim().match(/^(\d+)(?:\s*[-~～—]\s*(\d+))?$/)
              if (!match) return false
              const start = Number(match[1])
              const end = Number(match[2] ?? start)
              if (start < 1 || end < start || end > 53) return false
              for (let week = start; week <= end; week++) {
                if (!parity || (week % 2 === 1) === (parity === '单')) weeks.add(week)
              }
            }
            if (!weeks.size) return false
            const locationMatch = detail.match(/(?:长安|友谊|太仓)校区\s+[^\s()（）]+/)
            const teacher = detail.match(/(?:授课教师|任课教师|教师)[：:]\s*([^\d()（）]+?)(?:\s+(?:长安|友谊|太仓)校区|$)/)?.[1]?.trim()
            const code = content.match(/\b[A-Za-z][A-Za-z0-9]*\d[A-Za-z0-9]*\.\d+\b/)?.[0]
            rows.push({ courseName: name, courseCode: code, weekday, startUnit: Number(first), endUnit: Number(last ?? first),
              weekIndexes: [...weeks], room: locationMatch?.[0], teachers: teacher ? [teacher] : [] })
          }
          return true
        }
        for (const node of container.childNodes) {
          if (node.classList?.contains('course-name')) {
            if (!add()) return null
            const heading = node.cloneNode(true)
            heading.querySelectorAll('.tag-info, .label, .badge').forEach(tag => tag.remove())
            name = heading.textContent.trim()
            content = ''
          } else if (name) {
            content += ` ${node.innerText ?? node.textContent ?? ''}`
          }
        }
        if (!add()) return null
      }
    }
    return rows.length ? rows : null
  }

  function datesFor(semester, activities) {
    if (!/^\d{4}-\d{2}-\d{2}$/.test(semester.startDate ?? '')) throw new Error('Missing semester start date')
    if (/^\d{4}-\d{2}-\d{2}$/.test(semester.endDate ?? '')) return semester.endDate
    const start = Date.parse(semester.startDate)
    let offset = 13
    for (const activity of activities) {
      const weekday = Number(activity?.weekday)
      if (!(weekday >= 1 && weekday <= 7) || !Array.isArray(activity.weekIndexes)) continue
      for (const week of activity.weekIndexes) {
        if (week >= 1 && week <= 53) offset = Math.max(offset, (Number(week) - 1) * 7 + weekday - 1)
      }
    }
    return new Date(start + offset * 86400000).toISOString().slice(0, 10)
  }


  try {
    const html = onCoursePage && document.documentElement?.outerHTML
      ? document.documentElement.outerHTML : await request(coursePath)
    stage = 'semester'
    reportProgress?.(stage)
    const semesters = parseSemesters(html)
      .filter(value => value?.id && /^\d{4}-\d{2}-\d{2}$/.test(value.startDate ?? ''))
      .sort((a, b) => a.startDate.localeCompare(b.startDate))
    if (!semesters.length) throw new Error('Empty semester list')
    let chosen = semesters.findIndex(value => value.startDate <= today && (!value.endDate || today <= value.endDate))
    if (chosen < 0) chosen = semesters.findIndex(value => value.startDate > today)
    if (chosen < 0) chosen = semesters.length - 1

    stage = 'student'
    reportProgress?.(stage)
    const hidden = html.match(/id=["']studentId["'][^>]*value=["']([^"']+)["']/i)
      || html.match(/value=["']([^"']+)["'][^>]*id=["']studentId["']/i)
    const variable = html.match(/(?:var|const|let)\s+studentId\s*=\s*["']?([^;"'\s]+)["']?\s*;/)
    let student = hidden?.[1] || variable?.[1] || studentFromPage()
    if (!student && onCoursePage) student = await waitForStudent()
    if (!student) {
      try {
        student = (await request('/student/for-std/student-portrait/getStdInfo', true))?.student?.id
      } catch {
        if (stage === 'session') throw new Error('JWXT requires sign-in')
      }
    }

    let semester
    let rows
    reportProgress?.('timetable')
    for (;;) {
      stage = 'timetable'
      if (chosen >= semesters.length) throw new Error('No semester')
      semester = semesters[chosen]
      const id = encodeURIComponent(semester.id)
      try {
        const details = await request(`/student/ws/semester/get/${id}`, true)
        if (String(details?.id) === String(semester.id)) {
          const calendarDay = value => typeof value === 'string' && /^\d{4}-\d{2}-\d{2}$/.test(value)
          semester = { ...semester, ...details, startDate: calendarDay(details.startDate) ? details.startDate : semester.startDate,
            endDate: calendarDay(details.endDate) ? details.endDate : semester.endDate }
        }
      } catch { /* The same-term entry in the semester list is the fallback. */ }
      stage = student ? 'timetable' : 'student'
      try {
        if (!student) throw new Error('No authenticated student')
        const table = await request(`/student/for-std/course-table/semester/${id}/print-data/${encodeURIComponent(student)}`, true)
        rows = table?.studentTableVm?.activities ?? table?.activities
        if (!Array.isArray(rows)) throw new Error('Invalid timetable response')
      } catch (error) {
        rows = stage === 'session' ? null : renderedActivities(semester)
        if (!rows) throw error
      }
      if (today <= datesFor(semester, rows) || chosen === semesters.length - 1) break
      chosen++
    }

    const { id, code, nameZh, name, startDate, endDate } = semester
    const activities = rows.map(row => row && ({
      courseName: row.courseName, courseCode: row.courseCode, weekday: row.weekday,
      startUnit: row.startUnit, endUnit: row.endUnit, weekIndexes: row.weekIndexes,
      campus: row.campus, building: row.building, room: row.room, credits: row.credits,
      teachers: Array.isArray(row.teachers) ? row.teachers.map(teacher => typeof teacher === 'object' && teacher
        ? { nameZh: teacher.nameZh, name: teacher.name, teacherName: teacher.teacherName } : teacher) : [],
    }))
    let examRows = null
    if (student) {
      reportProgress?.('exams')
      try {
        examRows = await (__collectCampusExams__)(student, request)
      } catch { /* A failed exam request leaves the previous exam cache in place. */ }
    }
    deliver({ ok: true, semester: { id, code, nameZh, name, startDate, endDate }, activities, examRows })
  } catch {
    deliver({ ok: false, stage })
  }
}
