// Synthetic H5 preview only, enabled by ?demo=1 outside the Android shell.
import { ALL, chinaDate, addDays, weekday, roomTimes } from './idleClassroom.js'

const campuses = ['友谊校区','长安校区']
const roomtype = ['多媒体教室','研讨室']
const seats = [{code:'1',name:'30 人以下'},{code:'2',name:'30–60 人'}]
const midnight = day => Date.parse(day+'T00:00:00+08:00')

export async function demoQuery({mode,params:p}) {
  if (mode==='campus') return campuses
  const building = p.campus===campuses[0] ? ['诚字楼','研究生西馆'] : ['教学西楼','教学东楼']
  const unit = roomTimes(chinaDate(Date.now()),p.campus).map((_,i)=>i+1)
  if (mode==='options') {
    const today = chinaDate(Date.now())
    const week = Array.from({length:23},(_,i)=>{
      const start = addDays(today,(i-10)*7+1-weekday(today))
      return {startDay:midnight(start),endDay:midnight(addDays(start,7))-1,weekOfSemester:i+1}
    })
    return {building,roomtype,unit,week,seats}
  }
  const countMap = {}, dateMap = {}
  for (let d=1;d<=7;d++) {
    dateMap[d] = midnight(addDays(p.startDateOfWeek,d-1))
    const rooms = building.flatMap((name,b) => Array.from({length:15},(_,i)=>{
      const type = i%3 ? 0 : 1
      const free = unit.filter(n=>i%7===0 || (n+i+b+d*p.weekOfSemester)%5>0)
      return {building:name, classroom:name+(201+i), roomType:roomtype[type], seat:type?20:56,
        seatCode:seats[1-type].code, unitList:free}
    })).filter(r => (p.building===ALL || p.building===r.building) &&
      (!p.roomType || p.roomType===ALL || p.roomType===r.roomType) &&
      (!p.seatCode || p.seatCode===ALL || p.seatCode===r.seatCode))
    if (mode==='detail' && d===p.weekday) {
      const available = rooms.filter(r=>unit.slice(p.startUnit-1,p.endUnit).every(n=>r.unitList.includes(n)))
      return {records:available.slice((p.current-1)*10,p.current*10),current:p.current,
        total:available.length,pages:Math.ceil(available.length/10)}
    }
    countMap[d] = mode==='table'
      ? unit.map(n=>({unit:n,num:rooms.filter(r=>r.unitList.includes(n)).length}))
      : rooms.map(r=>({classroomName:r.classroom,unitList:r.unitList}))
  }
  return {countMap,dateMap}
}
