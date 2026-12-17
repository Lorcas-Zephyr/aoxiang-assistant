import test from 'node:test'
import assert from 'node:assert/strict'
import { parsePortalResult } from '../src/services/portalParsers.js'

test('grade synchronization keeps highest retake and ranking fields', () => {
  const result = parsePortalResult('grades', {
    phase: 'grade_api_raw', complete: true,
    gradeResponses: [{ semesterId2studentGrades: { s1: [
      { course: { id: 'course-1', nameZh: '线性代数', credits: 3 }, gaGrade: '78', gp: '3.0', publishedAt:'2026-01-08T12:30:00' },
      { course: { id: 'course-2', nameZh: '线性代数', credits: 3 }, gaGrade: '92', gp: '4.2', publishedAt:'2026-01-08T12:30:00' },
    ] } }],
    gpaResponse: { stdGpaRankDto: { avGpa: 3.67 } },
    rankResponse: { courseItemMap: { 'course-2': { stdLessonRank: 12, stdCount: 80 } } },
  })
  assert.equal(result.grades.length, 1)
  assert.equal(result.gpa, 3.67)
  assert.equal(result.grades[0].score, 92)
  assert.equal(result.grades[0].publishedAt, '2026-01-08T12:30:00')
  assert.equal(result.gradeRanks['course-2'], '12/80')
})

test('schedule parse preserves date-specific course sections and exams', () => {
  const result = parsePortalResult('schedule', {
    phase: 'schedule_api_raw',
    semester: { id: 's1', nameZh: '2026春', startDate: '2026-02-23', endDate: '2026-06-28' },
    printData: { studentTableVm: { activities: [{ courseName: '物理', courseCode: 'P1', weekday: 2, startUnit: 3, endUnit: 4, weekIndexes: [1,3,5], teachers: [{nameZh:'李老师'}], building:'教学楼', room:'101', credits: 2 }] } },
    examRows: [{ name: '物理', date: '2026-06-20', startTime: '09:00', endTime: '11:00', location: '教学楼', type: '考试' }],
  })
  assert.equal(result.courses[0].timeSlots[0].weekRange, '1,3,5')
  assert.equal(result.courses[0].timeSlots[0].dayOfWeek, undefined)
  assert.equal(result.courses[0].timeSlots[0].weekday, 2)
  assert.equal(result.semesters[0].sectionTimes[0].start, '08:30')
  assert.equal(result.exams[0].name, '物理')
})

test('schedule parser reads a display name from the student table owner', () => {
  const result = parsePortalResult('schedule', {
    phase:'schedule_api_raw', semester:{id:'s1',nameZh:'2026秋'},
    printData:{studentTableVm:{id:'student-1',name:'测试同学',activities:[{courseName:'数值分析',weekday:1,startUnit:1,endUnit:2,weekIndexes:[1]}]}},
  })
  assert.equal(result.profileName,'测试同学')
  assert.equal(result.studentId,'student-1')
})

test('grade API retains the student ID for later bus identity injection', () => {
  const result = parsePortalResult('grades', {
    phase:'grade_api_raw', complete:true, studentId:'student_2026',
    gradeResponses:[{semesterId2studentGrades:{s1:[{course:{nameZh:'课程',credits:1},gaGrade:90,gp:4} ]}}],
    gpaResponse:{gpa:4},
  })
  assert.equal(result.studentId,'student_2026')
})

test('grade parser keeps grades available before teaching evaluation', () => {
  const result = parsePortalResult('grades', {
    phase: 'grade_api_raw', complete: true,
    gradeResponses: [{ semesterId2studentGrades: { s1: [
      { published: false, course: { nameZh: '数据结构', credits: 3 }, gp: 3.7, gaGrade: '86', gradeDetail: '未评教' },
    ] } }],
  })
  assert.equal(result.grades.length, 1)
  assert.equal(result.grades[0].course, '数据结构')
  assert.equal(result.grades[0].point, 3.7)
  assert.equal(result.grades[0].score, 86)
  assert.equal(result.grades[0].detail, '未评教')
})

test('grade parser ignores empty placeholders but keeps a zero result', () => {
  const result = parsePortalResult('grades', {
    phase: 'grade_api_raw', complete: true,
    gradeResponses: [{ semesterId2studentGrades: { s1: [
      null,
      { published: false, lessonNameZh: '未出分', gaGrade: '--' },
      { published: false, lessonNameZh: '实验', gp: '', gaGrade: 0 },
    ] } }],
  })
  assert.deepEqual(result.grades.map(row => [row.course, row.point, row.score]), [['实验', null, 0]])
})

test('partial grade responses cannot silently turn into an empty transcript',()=>{
  for (const data of [{complete:false},{failedSemesterCount:1}, {gradeResponses:[]}]) {
    assert.throws(()=>parsePortalResult('grades',{phase:'grade_api_raw',...data}),/成绩/)
  }
})

test('page fallback converts plural slots and retains student identity without replacing missing exams',()=>{
  const data=parsePortalResult('schedule',{phase:'schedule_data',payload:{studentId:'student-2026',semesters:[{dataSemester:42,name:'秋',startDate:'2026-09-01'}],courses:[{name:'数学',scheduleText:'1-5周(单) 星期三 第3-4节；3,7周 周五 1-2节'}]}})
  assert.equal(data.semesterId,'42')
  assert.equal(data.studentId,'student-2026')
  assert.equal(data.semesters[0].startDate,'2026-08-31')
  assert.deepEqual(data.courses[0].timeSlots.map(x=>x.weekIndexes),[[1,3,5],[3,7]])
  assert.equal(data.exams,null)
})

test('normalizes bus reservation, route and trip formats before storage',()=>{
  const {bus}=parsePortalResult('bus',{phase:'bus_api_raw',routesComplete:true,reservationsComplete:true,tripsComplete:true,
    routes:{data:{filteredBusRoutes:[{Objid:'r1',Name:'长安'}]}},
    reservations:{data:{list:[{yyzt:'待核验',xlmc:'长安',ccrq:'2026/3/5',fcsj:'7:30',yydh:'A1'}]}},
    tripGroups:[{date:'2026-03-05',items:[{fcsj:'7:30',sfkyy:'false',yyrs:11,kyyrs:10}]}]})
  assert.equal(bus.reservations[0].date,'2026-03-05')
  assert.equal(bus.reservations[0].departTime,'07:30')
  assert.equal(bus.routes[0].name,'长安')
  assert.equal(bus.trips[0].remaining,0)
  assert.equal(bus.trips[0].open,false)
})


test('grade parser carries the official transcript release date and profile name',()=>{
  const result=parsePortalResult('grades',{phase:'grade_api_raw',complete:true,
    gradeResponses:[{studentInfo:{studentName:'林同学'},semesterId2studentGrades:{s1:[{course:{nameZh:'数值分析',credits:2},gaGrade:'91',gp:4.1,publishTime:'2026-06-13 09:00:00'}]}}],
    gpaResponse:{avGpa:3.7}})
  assert.equal(result.profileName,'林同学')
  assert.equal(result.grades[0].publishedAt,'2026-06-13 09:00:00')
})


test('student display name comes only from an explicit student profile object', () => {
  const result = parsePortalResult('grades', {
    phase:'grade_api_raw', complete:true,
    studentProfile:{student:{id:'00000000',name:'测试学生'}},
    gradeResponses:[{semesterId2studentGrades:{s1:[{course:{nameZh:'课程名称',credits:1},gp:4,publishTime:'2026-01-01'}]}}],
    gpaResponse:{gpa:4},
  })
  assert.equal(result.profileName,'测试学生')
})


test('student profile name survives common response wrappers without matching unrelated names', () => {
  const result = parsePortalResult('grades', {
    phase:'grade_api_raw', complete:true,
    studentProfile:{data:{student:{name:'包装学生'}}},
    gradeResponses:[{semesterId2studentGrades:{s1:[{course:{nameZh:'课程名称',credits:1},gp:4,publishTime:'2026-01-01'}]}}],
    gpaResponse:{gpa:4},
  })
  assert.equal(result.profileName,'包装学生')
})
