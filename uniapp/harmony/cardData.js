import { parsePortalSchedule } from '../../src/model/portal-schedule.ts'
import { parseExamRows } from '../../src/model/exams.ts'
import { parseGradeSync } from '../../src/model/grades.ts'
import { validBalance } from '../../src/model/campus-balances.ts'
import { gradeStats, bestGrades, applySchedule } from '../src/services/syncDiff.js'
import { dateKey } from '../src/services/scheduleMath.js'
import { cardSnapshot } from '../src/services/cardSnapshot.js'

// The build embeds the same page collectors as the interactive ArkWeb portal.
// Only fixed script, service name and today's date enter the Web component.
export function pollScript(target) {
  if (target === 'networkFee' || target === 'electricity') {
    return '(' + BALANCE_SOURCE + ')("' + (target === 'networkFee' ? 'network' : 'electricity') + '")'
  }
  // The grade collector needs a nonce for its owner digest. No student ID or
  // owner digest is kept in the card, so use a per-document random value.
  const call = target === 'grades'
    ? '(' + GRADES_SOURCE + ')(Array.from(crypto.getRandomValues(new Uint8Array(16)), n => n.toString(16).padStart(2,"0")).join(""))'
    : '(' + SCHEDULE_SOURCE + ')(null,"' + dateKey(new Date()) + '")'
  return `(() => {
    if (location.origin !== 'https://jwxt.nwpu.edu.cn' || document.readyState === 'loading' ||
        !location.pathname.startsWith('/student/for-std/')) return ''
    if (!window.__aoCardStarted) {
      window.__aoCardStarted = true
      window.__aoxiangPortalResult = ''
      void ${call}
    }
    return window.__aoxiangPortalResult || ''
  })()`
}

export function mergeCardResult(encoded, target, result, now) {
  const snapshot = JSON.parse(encoded)
  const job = snapshot.jobs?.find(item => item.target === target)
  const data = JSON.parse(result)
  if (!job || data?.ok !== true) throw new Error('No active card result')
  if (target === 'schedule') {
    const local = JSON.parse(snapshot.calendar)
    const { semester, courses, examRows } = parsePortalSchedule(data)
    const exams = parseExamRows(examRows, semester.id)
    const state = { ...local, profile:{}, sync:{}, grades:[], electricity:{}, networkFee:{} }
    applySchedule(state, { semesters:[semester], courses, exams })
    snapshot.days = JSON.parse(cardSnapshot(state, new Date(now))).days
  } else if (target === 'grades') {
    const book = parseGradeSync(data)
    if (!book.terms.length || book.terms.some(term => !term.grades)) throw new Error('Incomplete grades')
    const grades = bestGrades(book.terms.flatMap(term => term.grades))
    if (!grades.length) throw new Error('Empty grades')
    const stats = gradeStats({ grades, profile:{ gpa:book.portraitGpa } })
    snapshot.gpa = stats.gpa
    snapshot.weighted = stats.weighted
  } else {
    const electricity = target === 'electricity'
    if (!validBalance(electricity ? 'electricity' : 'network', data.value)) throw new Error('Invalid balance')
    snapshot[electricity ? 'electricity' : 'network'] = String(data.value)
  }
  job.fetched = now
  return JSON.stringify(snapshot)
}
