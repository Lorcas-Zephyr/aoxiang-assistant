import { dateKey, entriesForDate, selectedSemester, shiftDate } from './scheduleMath.js'
import { gradeStats } from './syncDiff.js'

// Only display values are bound to a form. The extension also receives a
// private refresh plan so it can work independently of the uni-app runtime.
export function cardPayload(state, today) {
  const p = state.preferences
  const jobs = []
  if (state.profile.signedIn) {
    for (const [target, prefix, enabled] of [
      ['grades', 'grade', p.autoGrade], ['schedule', 'schedule', p.autoSchedule],
      ['electricity', 'electricity', p.autoElectricity], ['networkFee', 'networkFee', p.autoNetworkFee],
    ]) {
      if (!enabled) continue
      const unit = p[prefix + 'IntervalUnit']
      const minutes = (Number(p[prefix + 'IntervalValue']) || 10) * (unit === '天' ? 1440 : unit === '小时' ? 60 : 1)
      jobs.push({ target, minutes:Math.max(5, Math.ceil(minutes)), synced:Number(state.sync[target]) || 0, fetched:0 })
    }
  }
  const snapshot = JSON.parse(cardSnapshot(state, today))
  snapshot.jobs = jobs
  if (jobs.some(job => job.target === 'schedule')) {
    // Keep local scheduling overrides, never the account, notes or backup.
    snapshot.calendar = JSON.stringify({
      preferences:{ selectedSemesterId:p.selectedSemesterId, mattersEnabled:p.mattersEnabled, scheduleShowExams:p.scheduleShowExams },
      semesters:state.semesters.map(({id,dataSemester,name,startDate,endDate,weekCount,customDates,sectionTimes,sectionCount}) =>
        ({id,dataSemester,name,startDate,endDate,weekCount,customDates,sectionTimes,sectionCount})),
      courses:state.courses.map(({id,semesterId,source,name,code,location,timeSlots,dayOfWeek,weekday,startSection,weekRange}) =>
        ({id,semesterId,source,name,code,location,dayOfWeek,weekday,startSection,weekRange,
          timeSlots:timeSlots?.map(({dayOfWeek,weekday,classSections,startSection,endSection,weekRange,weekIndexes,repeatRule,location}) =>
            ({dayOfWeek,weekday,classSections,startSection,endSection,weekRange,weekIndexes,repeatRule,location}))})),
      events:p.mattersEnabled ? state.events.map(({title,date,startTime,weekly,repeatWeeks,location}) =>
        ({title,date,startTime,weekly,repeatWeeks,location})) : [],
      exams:p.scheduleShowExams ? state.exams.map(({semesterId,name,date,startTime,location}) =>
        ({semesterId,name,date,startTime,location})) : [],
    })
  }
  return JSON.stringify(snapshot)
}

export function cardSnapshot(state, today = new Date()) {
  const { gpa, weighted } = gradeStats(state)
  const days = []
  for (let i = 0; i < 8; i++) {
    const date = shiftDate(today, i)
    const rows = entriesForDate(state, date, selectedSemester(state, date))
    days.push({ date: dateKey(date), lines: rows.slice(0, 3).map(row =>
      [row.startTime, row.name, row.location].filter(Boolean).join('  ').slice(0, 32)) })
  }
  return JSON.stringify({ gpa, weighted, electricity: String(state.electricity.balance ?? '—'),
    network: String(state.networkFee.balance ?? '—'), days })
}
