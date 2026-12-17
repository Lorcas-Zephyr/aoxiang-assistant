import test from 'node:test'
import assert from 'node:assert/strict'
import { mkdtempSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { registerHarmony } from '../scripts/register-harmony.js'
import { cardSnapshot } from '../src/services/cardSnapshot.js'
import { applySchedule, applyTranscript } from '../src/services/syncDiff.js'
import { pendingReminders, reconcileReminders } from '../src/services/reminders.js'
import { entriesForDate } from '../src/services/scheduleMath.js'

function state() {
  return {
    preferences:{mattersEnabled:true,scheduleNotices:true,gradeNotices:true,scheduleShowExams:true},
    profile:{gpa:3.7}, grades:[{course:'数学',credits:3,score:90,point:4}],
    electricity:{balance:15},networkFee:{balance:32},
    semesters:[{id:'term-local',dataSemester:'term-portal',name:'学期',startDate:'2026-01-05',endDate:'2026-12-31',weekCount:18,sectionCount:13,sectionTimes:[{start:'08:17',end:'09:02'}],customDates:true}],
    courses:[
      {id:'course-local',name:'自定义',semesterId:'term-local',source:'manual',timeSlots:[{dayOfWeek:1,classSections:[1],weekRange:'1-18'}]},
      {id:'portal-id',name:'数学',code:'M1',semesterId:'term-local',source:'portal',notes:'保留',timeSlots:[{dayOfWeek:1,classSections:[2],weekRange:'1-17',repeatRule:'ODD',location:'教西 1'}]},
    ],
    exams:[{id:'exam-old',name:'数学',date:'2026-03-02',startTime:'09:00',semesterId:'term-portal'}],
    events:[{id:'event-1',title:'讲座',date:'2026-03-02',startTime:'11:00',endTime:'12:00'}],
    checklists:[{id:'list-1',title:'待办',deadline:'2026-03-03T10:00',reminderMinutes:30,items:[{done:false}]}],
    bus:{reservations:[]},sync:{schedule:1,gradeBaselineReady:true},
  }
}

test('Harmony card registration preserves the existing native entry and merges idempotently',()=>{
  const root=mkdtempSync(join(tmpdir(),'ao-harmony-'))
  const main=join(root,'entry/src/main');mkdirSync(join(main,'resources/base/profile'),{recursive:true})
  writeFileSync(join(main,'module.json5'),`{ module:{ name:'entry', mainElement:'EntryAbility', requestPermissions:[{name:'ohos.permission.INTERNET'}], abilities:[{name:'EntryAbility',srcEntry:'./ets/entryability/EntryAbility.ets'}], extensionAbilities:[] } }`)
  writeFileSync(join(main,'app.json5'),`{ app:{ bundleName:'cn.nwpu.campus' } }`)
  registerHarmony(root);registerHarmony(root)
  const module=JSON.parse(readFileSync(join(main,'module.json5'),'utf8'))
  assert.equal(module.module.abilities[0].name,'EntryAbility')
  assert.equal(module.module.requestPermissions[0].name,'ohos.permission.INTERNET')
  assert.equal(module.module.extensionAbilities.filter(x=>x.name==='CampusFormAbility').length,1)
  const cards=JSON.parse(readFileSync(join(main,'resources/base/profile/ao_forms.json'),'utf8'))
  assert.equal(cards.forms.length,6)
  assert.equal(cards.forms[0].src,'./ets/aoforms/CampusCard.ets')
  assert.match(readFileSync(join(main,'ets/aoforms/CampusCard.ets'),'utf8'),/abilityName: "EntryAbility"/)
  assert.equal(readFileSync(join(main,'app.json5'),'utf8'),`{ app:{ bundleName:'cn.nwpu.campus' } }`)
})

test('schedule refresh matches portal semester aliases and protects manual data and custom timing',()=>{
  const model=state(), input={id:'term-portal',name:'学期',dataSemester:'term-portal',startDate:'2026-01-05',endDate:'2026-12-31',weekCount:18,sectionCount:13,sectionTimes:[]}
  const result={semesterId:'term-portal',semesters:[input],courses:[{id:'new-id',name:'数学',code:'M1',semesterId:'term-portal',timeSlots:[{dayOfWeek:1,classSections:[2],weekRange:'1,3,5,7,9,11,13,15,17',repeatRule:'ODD',location:'教西   1'}]}],exams:[{name:'数学',date:'2026-03-02',startTime:'09:00',semesterId:'term-portal'}]}
  const changed=applySchedule(model,result)
  assert.deepEqual(changed,[])
  assert.equal(model.courses.length,2)
  assert.equal(model.courses[0].source,'manual')
  assert.equal(model.courses[1].id,'portal-id')
  assert.equal(model.courses[1].notes,'保留')
  assert.equal(model.semesters[0].sectionTimes[0].start,'08:17')
  assert.equal(model.semesters[0].startDate,'2026-01-05')
  assert.equal(model.exams[0].semesterId,'term-local')
  assert.equal(entriesForDate(model,new Date('2026-03-02'),model.semesters[0]).some(x=>x.kind==='考试'),true)
  model.preferences.mattersEnabled=false
  assert.equal(entriesForDate(model,new Date('2026-03-02'),model.semesters[0]).some(x=>x.kind==='日程'),false)
})

test('turning off matters cancels pending reminders, while graduation baseline stays quiet',async()=>{
  const model=state(), booked={}, old=new Map(), storage={getStorageSync:key=>key==='aoxiang.scheduled.v1'?booked:old.get(key),setStorageSync:(key,value)=>{if(key==='aoxiang.scheduled.v1')Object.assign(booked,value);else old.set(key,value)}}
  model.checklists[0].deadline=new Date(Date.now()+86400000).toISOString().slice(0,16)
  const command=async(action,value)=>{if(action==='cancel')return '';const item=JSON.parse(value||'{}');if(action==='notify')return 'handle-'+item.id}
  await reconcileReminders(pendingReminders(model,Date.now()),Date.now(),storage,command,async()=>{})
  assert.equal(Object.keys(booked).length,1)
  model.preferences.mattersEnabled=false
  await reconcileReminders(pendingReminders(model,Date.now()),Date.now(),storage,command,async()=>{})
  assert.equal(Object.keys(booked).length,0)
  const changes=[]
  const transcript={grades:[],preferences:{gradeNotices:true},sync:{gradeBaselineReady:false}}
  assert.deepEqual(applyTranscript(transcript,{grades:[{course:'数学',score:90}]}),[])
  assert.deepEqual(applyTranscript(transcript,{grades:[{course:'数学',score:90}]}),[])
  assert.equal(changes.length,0)
})

test('Harmony card snapshot contains schedule and campus values without account identifiers',()=>{
  const model=state(), value=JSON.parse(cardSnapshot(model,new Date('2026-03-02T06:00:00')))
  assert.equal(value.gpa,'3.700')
  assert.equal(value.weighted,'90.000')
  assert.equal(value.electricity,'15')
  assert.equal(value.days[0].date,'2026-03-02')
  assert.ok(value.days[0].lines.some(row=>row.includes('讲座')))
  assert.equal('studentId' in value,false)
})
