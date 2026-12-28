import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync, writeFileSync, mkdirSync, mkdtempSync } from 'node:fs'
import { join } from 'node:path'
import { tmpdir } from 'node:os'
import { transformSync } from 'esbuild'
import { webcrypto } from 'node:crypto'
import { registerHarmony } from '../scripts/register-harmony.js'
import { cardPayload } from '../src/services/cardSnapshot.js'

const root = mkdtempSync(join(tmpdir(), 'ao-card-test-'))
const main = join(root, 'entry/src/main')
mkdirSync(main, {recursive:true})
writeFileSync(join(main,'module.json5'), "{module:{mainElement:'Main',abilities:[{name:'Main'}]}}")
registerHarmony(root)
const source = name => readFileSync(join(main,'ets/aoforms', name),'utf8')
// Exercise the actual registered scripts and extension callbacks with in-memory
// OS services. The device's Web component is replaced by a controlled adapter.
function load(name, modules = {}) {
  const {code} = transformSync(source(name), {loader:'ts', format:'cjs'})
  const module = {exports:{}}
  new Function('require','module','exports',code)(key => modules[key],module,module.exports)
  return module.exports
}
const data = load('cardData.js')
const time = Date.parse('2026-03-02T09:00:00+08:00')
function model() {
  return {
    preferences:{ autoSchedule:true, scheduleIntervalValue:2, scheduleIntervalUnit:'小时',
      autoGrade:true, gradeIntervalValue:1, gradeIntervalUnit:'天', autoElectricity:true,
      electricityIntervalValue:10, autoNetworkFee:true, networkFeeIntervalValue:15, mattersEnabled:true },
    profile:{ signedIn:true, studentId:'PRIVATE_ID', password:'SECRET' }, sync:{ electricity:time },
    semesters:[], courses:[], exams:[], grades:[], events:[{title:'讲座',date:'2026-03-02',startTime:'10:00',note:'SECRET'}],
    electricity:{balance:23}, networkFee:{balance:50},
  }
}
function runtime(portal = async () => '') {
  let disk = cardPayload(model(), new Date(time))
  const plans = [], updates = []
  const formProvider = {
    async setFormNextRefreshTime(id, minutes) { plans.push([id,minutes]) },
    async getPublishedRunningFormInfoById(id) { return { formName:id, dimension:1 } },
    async updateForm(id, values) { updates.push([id,values]) },
  }
  const modules = {
    '@kit.CoreFileKit':{fileIo:{OpenMode:{}, readTextSync:()=>disk, openSync:()=>({fd:1,async lock(){}}),
      writeSync:(_,value)=>{disk=value}, closeSync(){}, renameSync(){} }},
    '@kit.FormKit':{ FormExtensionAbility:class {}, formProvider, formBindingData:{createFormBindingData:x=>x},
      formInfo:{FormDimension:{Dimension_1_2:1}} },
    '@kit.PerformanceAnalysisKit':{hilog:{warn(){}}}, './CardPortal':{readPortalCard:portal}, './cardData':data,
  }
  const cards = load('cards.ets', modules)
  const Ability = load('CampusFormAbility.ets',{...modules,'./cards':cards}).default
  const ability = new Ability()
  ability.context = {filesDir:'private'}
  return { cards, plans, updates, read:()=>JSON.parse(disk), write:state=>{disk=cardPayload(state,new Date(time))},
    update:id=>ability.update(id) }
}

test('registered background collector uses campus pages and no UI or credentials', () => {
  const manifest = JSON.parse(readFileSync(join(main,'module.json5'),'utf8'))
  assert.ok(manifest.module.requestPermissions.some(p=>p.name==='ohos.permission.INTERNET'))
  const snapshot = cardPayload(model(), new Date(time))
  assert.doesNotMatch(snapshot,/SECRET|PRIVATE_ID/)
  for (const target of ['grades','schedule','electricity','networkFee']) {
    const script = data.pollScript(target)
    const poll = new Function('location','document','window','return '+script)
    assert.equal(poll({origin:'https://other.example'}, {}, {}), '')
  }
  const electricity = new Function('location','document','return '+data.pollScript('electricity'))
  const result = electricity({origin:'https://yktapp.nwpu.edu.cn',pathname:'/jfdt/charge/'},
    {querySelector:()=>null,body:{innerText:'当前剩余电量：18.5度'}})
  assert.deepEqual(JSON.parse(result), {ok:true,value:18.5})
})

test('generated ArkWeb scripts read simulated academic and network responses without opening the app', async () => {
  const semester = {id:'1',name:'春',startDate:'2026-03-02',endDate:'2026-07-01'}
  const grade = {course:{nameZh:'数学',credits:2},gaGrade:'95',gp:4}
  const activity = {courseName:'数学',weekday:1,startUnit:1,endUnit:2,weekIndexes:[1]}
  const fetch = async (path, opts) => {
    assert.equal(opts.credentials, 'same-origin')
    const body = path.includes('print-data') ? {activities:[activity]}
      : path.includes('semester/get') ? semester
      : path.includes('getMyGpa') ? {gpa:3.7}
      : path.includes('sheet/info') ? {semesterId2studentGrades:{1:[grade]}} : {}
    return {ok:true, status:200, json:async()=>body, text:async()=>''}
  }
  for (const target of ['schedule','grades']) {
    const location = { origin:'https://jwxt.nwpu.edu.cn',pathname:'/student/for-std/' +
      (target === 'grades' ? 'grade/sheet/' : 'course-table') }
    const win = { semesters:[semester],studentId:'test' }
    const doc = {readyState:'complete',documentElement:{outerHTML:'<html/>'},querySelector:()=>null}
    const poll = new Function('location','document','window','fetch','crypto','return '+data.pollScript(target))
    assert.equal(poll(location,doc,win,fetch,webcrypto),'')
    for (let i=0; i<50 && !win.__aoxiangPortalResult; i++) await new Promise(resolve=>setTimeout(resolve,5))
    const result = JSON.parse(poll(location,doc,win,fetch,webcrypto))
    assert.equal(result.ok,true)
    if (target === 'grades') assert.equal(result.terms[0].grades[0].score,95)
    else assert.equal(result.activities[0].courseName,'数学')
  }
  const poll = new Function('location','document','return '+data.pollScript('networkFee'))
  const raw = poll({origin:'https://zizhu.nwpu.edu.cn:8900',pathname:'/home'},
    {querySelectorAll:()=>[],querySelector:()=>null,body:{innerText:'账户余额：25.20元'}})
  assert.equal(JSON.parse(raw).value,25.2)
})

test('intervals, visible targets, settlement, switches and logout gate requests', () => {
  const r = runtime()
  const snapshot = r.read()
  assert.deepEqual(snapshot.jobs.map(j=>j.minutes), [1440,120,10,15])
  assert.deepEqual(r.cards.dueTargets(snapshot,'Electricity',time + 599999), [])
  assert.deepEqual(r.cards.dueTargets(snapshot,'Electricity',time + 600000), ['electricity'])
  assert.deepEqual(r.cards.dueTargets(snapshot,'Combined',time + 600000), ['grades','electricity'])
  assert.deepEqual(r.cards.dueTargets(snapshot,'TwoDays',time), ['schedule'])
  assert.deepEqual(r.cards.dueTargets(snapshot,'Overview',time), ['grades','schedule','networkFee'])
  assert.deepEqual(r.cards.dueTargets(snapshot,'Electricity',Date.parse('2026-03-03T00:15+08:00')), [])
  const state = model()
  state.preferences.autoSchedule = false
  r.write(state)
  assert.equal(r.read().calendar, undefined)
  assert.deepEqual(r.cards.dueTargets(r.read(),'Schedule',time), [])
  state.profile.signedIn = false
  r.write(state)
  assert.deepEqual(r.read().jobs, [])
})

test('two callbacks share a request, rearm the timer and keep a newer balance until foreground sync', async () => {
  const calls = []
  const r = runtime(async (_,target)=>{calls.push(target);return '{"ok":true,"value":0}'})
  const realNow = Date.now
  Date.now = () => time + 600000
  try {
    await Promise.all([r.update('Electricity'),r.update('Electricity')])
    await r.update('Electricity')
    assert.deepEqual(calls,['electricity'])
    assert.deepEqual(r.plans.at(-1),['Electricity',10])
    assert.equal(r.updates.at(-1)[1].electricity,'0')
    assert.equal(r.updates.at(-1)[1].calendar,undefined)
    const next = JSON.parse(cardPayload(model(),new Date(time)))
    r.cards.preserveFresh(r.read(),next)
    assert.equal(next.electricity,'0')
    const newer = model()
    newer.sync.electricity = time + 700000
    const manual = JSON.parse(cardPayload(newer,new Date(time)))
    r.cards.preserveFresh(r.read(),manual)
    assert.equal(manual.electricity,'23')
  } finally { Date.now = realNow }
})

test('failed session and late responses after logout cannot overwrite cached or cleared data', async (t) => {
  // Keep the simulated request outside the midnight electricity maintenance window.
  t.mock.method(Date, 'now', () => time)
  const failure = runtime(async ()=>'{"ok":false,"stage":"session"}')
  await failure.update('Gpa')
  assert.equal(failure.read().jobs[0].fetched,0)
  assert.ok(failure.plans.length)
  const signedOut = model()
  signedOut.profile.signedIn = false
  signedOut.electricity = {}
  const r = runtime(async ()=>{r.write(signedOut);return '{"ok":true,"value":33}'})
  signedOut.sync.electricity = 0
  const initial = model()
  initial.sync.electricity = 0
  r.write(initial)
  await r.update('Electricity')
  assert.equal(r.read().electricity,'—')
  assert.deepEqual(r.read().jobs,[])
})

test('background parsers retain local events, reject partial results and merge independent metrics', () => {
  const now = +new Date('2026-03-02T09:00')
  let snapshot = cardPayload(model(),new Date(now))
  const merge = (target, payload) => {
    snapshot = data.mergeCardResult(snapshot,target,JSON.stringify({ok:true,...payload}),now)
  }
  merge('networkFee',{value:-2.1})
  assert.throws(()=>merge('electricity',{value:-1}))
  const grades = {owner:'a'.repeat(64),terms:[{id:'1',name:'春',grades:null}]}
  assert.throws(()=>merge('grades',grades))
  grades.terms[0].grades = [{id:'g',semesterId:'1',course:'数学',score:95,credits:3,point:4}]
  merge('grades',grades)
  const semester = {id:'1',name:'春',startDate:'2026-03-02'}
  assert.throws(()=>merge('schedule',{semester,activities:[{}]}))
  merge('schedule',{semester,activities:[{courseName:'数学',weekday:1,startUnit:1,endUnit:2,weekIndexes:[1]}]})
  const result = JSON.parse(snapshot)
  assert.equal(result.network,'-2.1')
  assert.equal(result.gpa,'4.000')
  assert.equal(result.weighted,'95.000')
  assert.deepEqual(result.days[0].lines,['08:30  数学','10:00  讲座'])
})
