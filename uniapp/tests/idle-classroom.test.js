import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { runInNewContext } from 'node:vm'
import { ALL, chinaDate, defaultPeriod, dictionaries, roomTimes, queryFor, roomDay,
  weeklyCounts, detailPage, addDays } from '../src/services/idleClassroom.js'
import { demoQuery } from '../src/services/classroomDemo.js'

const campus = '友谊校区'
const start = '2026-12-21'
const date = '2026-12-22'
const midnight = date => Date.parse(date+'T00:00:00+08:00')
const options = {building:['诚字楼'], roomtype:['实验室'], seats:[{code:-2,name:'全部'},{code:2,name:'30-60 人'}],
  unit:Array.from({length:13},(_,i)=>i+1),week:[{startDay:1797782400000,endDay:1798387199000,weekOfSemester:20}]}
const school = dictionaries(options,campus)
const week = school.weeks[0]
const form = {campus,building:'诚字楼',date,roomType:ALL,seatCode:ALL,first:1,last:12}

test('school calendar uses Beijing dates even on a device overseas',()=>{
  assert.deepEqual(week,{number:20,start,end:'2026-12-27'})
  assert.equal(chinaDate(Date.parse('2026-12-21T16:00:00Z')),date)
  assert.equal(addDays('2026-12-31',1),'2027-01-01')
  assert.equal(school.units.length,12)
  assert.equal(school.seats[0].code,'2')
  assert.equal(dictionaries(options,'长安校区').units.length,13)
})
test('Youyi summer, winter, in-break and after-hours defaults',()=>{
  assert.equal(roomTimes('2026-09-30',campus)[6].start,'14:30')
  assert.equal(roomTimes('2026-10-01',campus)[6].start,'14:00')
  assert.equal(defaultPeriod(campus,Date.parse(date+'T08:50:00+08:00')).unit,2)
  assert.deepEqual(defaultPeriod(campus,Date.parse(date+'T20:50:00+08:00')),{date:'2026-12-23',unit:1})
})
test('detail includes every required filter, while table stays scoped to the building and week',()=>{
  const q = queryFor('detail',form,week,2)
  assert.deepEqual(q.params,{campus,building:'诚字楼',weekOfSemester:20,startDateOfWeek:start,endDateOfWeek:week.end,
    roomType:'-2',seatCode:'-2',classroom:'-2',current:2,weekday:2,startUnit:1,endUnit:12})
  assert.equal(queryFor('detail',{...form,date:week.end},week).params.weekday,7)
  assert.equal(queryFor('table',form,week).params.roomType,undefined)
  assert.equal(queryFor('classroom',form,week).params.startUnit,undefined)
  assert.throws(()=>queryFor('detail',{...form,last:13},week))
  assert.throws(()=>queryFor('detail',{...form,date:'2026-12-28'},week))
})
test('daily availability ignores isIdle, de-duplicates units and rejects another date',()=>{
  const data = {dateMap:{2:midnight(date)},countMap:{2:Array.from({length:36},(_,i)=>({
    classroomName:'教室'+i,isIdle:i>=23,unitList:options.unit.filter(n=>i<23||n!==5).map(String).concat('13','1')
  }))}}
  const rooms=roomDay(data,date,school.units)
  assert.equal(rooms.length,36)
  assert.equal(rooms.filter(room=>room.free.length===12).length,23)
  assert.ok(!rooms.at(-1).free.includes(5))
  assert.throws(()=>roomDay(data,'2026-12-29',school.units))
})
test('pagination de-duplicates stable room keys, not names, and checks the page',()=>{
  const row={building:'甲',classroom:'101',seat:'30',roomType:'研讨室'}
  const page={total:2,pages:2,current:1,records:[row]}
  const first=detailPage(page,1)
  const next=detailPage({...page,current:2,records:[row,{...row,building:'乙'}]},2,first.rooms)
  assert.equal(next.rooms.length,2)
  assert.throws(()=>detailPage(page,2))
  assert.throws(()=>detailPage({...page,records:null},1))
})
test('week counts follow the selected day and period, and missing counts are not zero',async()=>{
  const query=queryFor('table',{...form,building:ALL},week)
  const data=await demoQuery(query)
  const days=weeklyCounts(data,start,school.units)
  const detail=await demoQuery(queryFor('detail',{...form,building:ALL,last:1},week))
  assert.equal(days[1].counts[0],detail.total)
  const continuous=await demoQuery(queryFor('detail',{...form,building:ALL},week))
  assert.ok(continuous.total < detail.total)
  data.countMap[2].shift()
  assert.throws(()=>weeklyCounts(data,start,school.units))
})

const source=readFileSync(new URL('../src/static/idleQuery.js',import.meta.url),'utf8')
const client=get=>({uni:{$u:{http:{interceptor:{request:true,response:true},get}}}})
const origin='https://idle-classroom.nwpu.edu.cn'
const run=(window,request,host=origin)=>JSON.parse(runInNewContext(source+'('+JSON.stringify(request)+')',
  {window,location:{origin:host,pathname:'/h5/'}}))
const settle=()=>new Promise(resolve=>setImmediate(resolve))
test('only call the official client on the school page and poll each request once',async()=>{
  const calls=[]
  const window=client(async(url,params)=>{calls.push({url,params});return {records:[]}})
  const request={id:1,...queryFor('detail',form,week)}
  assert.equal(run(window,request,'https://uis.nwpu.edu.cn').phase,'login')
  assert.equal(calls.length,0)
  assert.equal(run(window,request).phase,'waiting')
  await settle()
  assert.equal(run(window,request).phase,'rooms')
  assert.equal(calls.length,1)
  assert.equal(calls[0].url,origin+'/api/idleclassroom/detail')
  assert.equal(calls[0].params.weekday,2)
})
test('a late result cannot replace a newer request and authentication errors expose no response body',async()=>{
  let done
  const window=client(url=>url.endsWith('/campus') ? new Promise(resolve=>{done=resolve}) :
    Promise.reject({statusCode:401,data:'private error'}))
  run(window,{id:2,mode:'campus'})
  const next={id:3,mode:'table',params:{}}
  run(window,next)
  done([campus])
  await settle()
  assert.deepEqual(run(window,next),{id:3,phase:'expired'})
})
