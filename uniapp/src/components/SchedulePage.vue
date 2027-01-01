<template>
  <view class="page-stack">
    <PageHeading title="课表"><GlassSelect :options="state.semesters" label-key="name" :value="semesterIndex" placeholder="选择学期" title="学期" @change="selectTerm"/><text class="glass-pill" @tap="$emit('sync','schedule')">↻</text></PageHeading>
    <view class="segmented"><text v-for="[id,name] in modes" :key="id" :class="{active:mode===id || (id==='week' && mode==='month')}" @tap="$emit('preference','scheduleView',id)">{{ name }}</text></view>
    <template v-if="mode==='exam'">
      <GlassCard v-if="semester?.examSyncFailed">
        <view class="entry between" @tap="$emit('sync','schedule')">
          <text class="muted">{{ examGroups.length ? '考试同步未完成，以下为上次的安排' : '暂时无法获取考试安排' }}</text>
          <text class="control">重试　↻</text>
        </view>
      </GlassCard>
      <template v-for="group in examGroups" :key="group.title">
        <text class="section-title">{{ group.title }} · {{ group.rows.length }}</text>
        <GlassCard>
          <view v-for="exam in group.rows" :key="exam.id" class="entry row" @tap="detail(exam)">
            <view class="stack filler">
              <text class="name">{{ exam.name || exam.course }}</text>
              <text>{{ exam.date }}　{{ [exam.startTime,exam.endTime].filter(Boolean).join('–') }}</text>
              <text class="muted">{{ [exam.type,exam.location,exam.seat && '座位 '+exam.seat].filter(Boolean).join(' · ') }}</text>
            </view>
            <text class="control" v-if="exam.remaining">{{ exam.remaining }}</text><text class="muted">›</text>
          </view>
        </GlassCard>
      </template>
      <GlassCard v-if="!examGroups.length && !semester?.examSyncFailed"><view class="blank">本学期暂无考试安排</view></GlassCard>
    </template>
    <template v-else-if="mode!=='all'">
      <view class="between">
        <view class="row">
          <text class="glass-pill arrow" @tap="move(-1)">‹</text>
          <picker mode="date" :value="key" @change="chooseDate"><text class="section-title">{{ caption }}</text></picker>
          <text class="glass-pill arrow" @tap="move(1)">›</text>
        </view>
        <view class="row">
          <text class="control" @tap="$emit('preference','scheduleView',mode==='month'?'week':'month')">{{mode==='month'?'周视图':'月历'}}</text>
          <text class="control" @tap="today">今天</text>
        </view>
      </view>
      <GlassCard>
        <view class="board">
          <swiper v-if="mode==='week'" :key="weekPagerRevision" :data-pager-epoch="weekPagerRevision" class="week-pager" :style="{height:`${86+sectionCount*94}rpx`}" :current="weekSlideIndex" :duration="190" :circular="false" :indicator-dots="false" :autoplay="false" @animationfinish="onWeekChange">
            <swiper-item v-for="panel in weeklyPanels" :key="panel.offset">
              <view class="week">
                <view class="column rail">
                  <view class="head">{{ panel.days[0]?.date.getMonth()+1 }}月</view>
                  <view v-for="n in sectionCount" :key="n" class="tick"><text>{{n}}</text><text class="clock">{{ times[n-1]?.start }}</text><text class="clock">{{ times[n-1]?.end }}</text></view>
                </view>
                <view v-for="(day,i) in panel.days" :key="day.key" class="column">
                  <view class="head" :class="{current:day.key===todayKey}"><text>{{weekdays[i]}}</text><text>{{day.date.getDate()}}</text></view>
                  <view class="grid-body">
                    <view v-for="n in sectionCount" :key="n" class="tick" @longpress="findRoom(day.key,n)" @tap="chooseRoom(day.key,n)"/>
                    <view v-for="(item,j) in day.blocks" :key="j" class="block" :style="blockStyle(item)" @tap.stop="openBlock(item)">
                      <text class="block-name">{{item.name}}</text><text v-if="item.group.length>1" class="more">＋{{item.group.length-1}}</text><text v-else-if="item.location" class="place">{{item.location}}</text>
                    </view>
                  </view>
                </view>
              </view>
            </swiper-item>
          </swiper>
          <view v-else class="month">
            <text v-for="wd in weekdays" :key="wd" class="wd">{{wd}}</text>
            <view v-for="day in month" :key="day.key" class="date" :class="{outside:day.date.getMonth()!==selected.getMonth(),current:day.key===todayKey,active:key===day.key}" @tap="setSelectedDate(day.date)">
              <text>{{day.date.getDate()}}</text><view v-if="day.entries.length" class="dot"/>
            </view>
          </view>
        </view>
      </GlassCard>
      <template v-if="mode==='month'">
        <view class="between"><text class="section-title">{{selected.getMonth()+1}}月{{selected.getDate()}}日</text><text class="control" @tap="$emit('open','manage')">管理　›</text></view>
        <GlassCard>
          <view v-for="(item,i) in entries" :key="i" class="entry row" @tap="detail(item)">
            <view class="stack"><text>{{item.startTime}}</text><text class="muted">{{item.endTime}}</text></view>
            <view class="stack filler"><text class="name">{{item.name}}</text><text class="muted">{{[item.location,item.teacher,item.seat,item.note].filter(Boolean).join(' · ')}}</text></view><text class="muted">{{item.kind}}</text>
          </view>
          <view v-if="!entries.length" class="blank">暂无安排</view>
        </GlassCard>
      </template>
    </template>
    <template v-else>
      <view class="between"><text class="section-title">全部课程 · {{ courses.length }}</text><text class="control" @tap="$emit('open','manage')">管理　›</text></view>
      <CourseCard v-for="(course,i) in courses" :key="course.id||i" :course="course" @tap="detail(course)" />
      <GlassCard v-if="!courses.length"><view class="blank">暂无课程</view></GlassCard>
    </template>
  </view>
</template>
<script setup>
import { showGlassModal, showGlassActionSheet } from '../services/dialogs.js'
import { computed, ref, watch, onUnmounted } from 'vue'
import GlassCard from './GlassCard.vue'
import PageHeading from './PageHeading.vue'
import CourseCard from './CourseCard.vue'
import GlassSelect from './GlassSelect.vue'
import {dateKey,mondayOf,shiftDate,selectedSemester,semesterWeek,entriesForDate,slotLabel,sectionTimes} from '../services/scheduleMath.js'
import {WEEK_PAGER_CENTER,shiftPagerWeek,weekPagerSwipe} from '../services/weekPager.js'
const props=defineProps({state:Object})
const emit=defineEmits(['open','preference','sync'])
let lastRoomPress = 0
function findRoom(date,unit) {
  lastRoomPress = Date.now()
  emit('open','classroom',{date,unit})
}
function chooseRoom(date,unit) {
  if (Date.now()-lastRoomPress<800) return
  showGlassModal({title:'查询空闲教室',content:date+' · 第 '+unit+' 节',confirmText:'查询',
    success:({confirm})=>{if(confirm)findRoom(date,unit)}})
}
const clock = ref(new Date())
const timer = setInterval(() => { clock.value = new Date() }, 60000)
onUnmounted(() => clearInterval(timer))
const examGroups = computed(() => {
  const upcoming = [], past = []
  const today = Date.parse(dateKey(clock.value))
  for (const exam of props.state.exams) {
    const term = props.state.semesters.find(t => exam.semesterId && (t.id === exam.semesterId || t.dataSemester === exam.semesterId))
    if (term && semester.value && term.id !== semester.value.id) continue
    const days = (Date.parse(exam.date) - today) / 86400000
    const end = Date.parse(exam.date + 'T' + (exam.endTime || '23:59:59'))
    if (end <= +clock.value || exam.finished) past.push(exam)
    else upcoming.push({...exam, remaining: days > 0 ? '还有 ' + days + ' 天' : '今天'})
  }
  const compare = (a,b) => (a.date+a.startTime).localeCompare(b.date+b.startTime)
  return [{title:'未结束',rows:upcoming.sort(compare)}, {title:'已结束',rows:past.sort(compare).reverse()}].filter(group => group.rows.length)
})
const modes=[['week','周课表'],['exam','考试'],['all','全部课程']]
const weekdays=[...'一二三四五六日']
const mode=computed(()=>props.state.preferences.scheduleView || 'week')
const semester=computed(()=>selectedSemester(props.state))
const semesterIndex=computed(()=>Math.max(0,props.state.semesters.indexOf(semester.value)))
const courses=computed(()=>props.state.courses.filter(c=>!semester.value || !c.semesterId || c.semesterId===semester.value.id))
const todayKey=dateKey(new Date())
const selected=ref(new Date())
const weekSlideIndex=ref(WEEK_PAGER_CENTER)
const weekPagerRevision=ref(0)
const key=computed(()=>dateKey(selected.value))
const sectionCount=computed(()=>Math.max(1,Math.min(24,+semester.value?.sectionCount||13)))
const caption=computed(()=>{
  const s=semester.value
  if(mode.value==='month')return `${selected.value.getFullYear()}年${selected.value.getMonth()+1}月`
  if(!s?.startDate || key.value<s.startDate || (s.endDate && key.value>s.endDate))return `${selected.value.getMonth()+1}月${selected.value.getDate()}日`
  return `第 ${semesterWeek(selected.value,s)} 周`
})
function setSelectedDate(value){
  selected.value=new Date(value)
  weekSlideIndex.value=WEEK_PAGER_CENTER
  weekPagerRevision.value++
}
watch(()=>semester.value?.id,()=>{
  const s=semester.value
  setSelectedDate(s?.startDate && (s.startDate>todayKey || s.endDate<todayKey) ? new Date(s.startDate+'T00:00:00') : new Date())
},{immediate:true})
function selectTerm(e){const id=props.state.semesters[+e.detail.value]?.id;if(id)emit('preference','selectedSemesterId',id)}
function chooseDate(e){setSelectedDate(new Date(e.detail.value+'T00:00:00'))}
function today(){
  const current=new Date()
  setSelectedDate(current)
  const todayDate=dateKey(current)
  const term=props.state.semesters.find(s=>s.startDate<=todayDate&&s.endDate>=todayDate)
  if(term)emit('preference','selectedSemesterId',term.id)
}
function move(n){
  const current=selected.value
  setSelectedDate(mode.value==='month' ? new Date(current.getFullYear(),current.getMonth()+n,1) : shiftPagerWeek(current,n))
}
function onWeekChange(event){
  const eventEpoch=event?.currentTarget?.dataset?.pagerEpoch
  const transition=weekPagerSwipe(selected.value,event.detail.current,eventEpoch,weekPagerRevision.value)
  if(!transition.moved)return
  setSelectedDate(transition.date)
}
function dayData(date){return {date,key:dateKey(date),entries:entriesForDate(props.state,date,semester.value)}}
const month=computed(()=>{
  const start=mondayOf(new Date(selected.value.getFullYear(),selected.value.getMonth(),1))
  return Array.from({length:42},(_,i)=>dayData(shiftDate(start,i)))
})
const entries=computed(()=>dayData(selected.value).entries)
const week=computed(()=>Array.from({length:7},(_,i)=>dayData(shiftDate(mondayOf(selected.value),i))))
const times=computed(()=>{
  const rows=week.value.flatMap(d=>d.entries).filter(x=>x.kind==='课程')
  return sectionTimes(semester.value,selected.value,rows.length && rows.every(x=>x.location.includes('友谊'))?'友谊':'')
})
function layoutDays(source){return source.map(day=>{
  const blocks=day.entries.map(item=>{
    let first=item.first || times.value.findIndex(t=>t.end>item.startTime)+1 || sectionCount.value
    const after=times.value.findIndex(t=>t.start>=item.endTime)
    const last=item.last || (item.endTime ? Math.max(first,after===-1?sectionCount.value:after) : first)
    return {...item,first,last}
  })
  const groups=[]
  for (const item of blocks.sort((a,b)=>a.first-b.first)) {
    const previous=groups.at(-1)
    if (previous && previous.last>=item.first) {
      previous.last=Math.max(previous.last,item.last)
      previous.group.push(item)
    } else groups.push({...item,group:[item]})
  }
  return {...day,blocks:groups}
})}
const days=computed(()=>layoutDays(week.value))
const weeklyPanels=computed(()=>[-1,0,1].map(offset=>({offset,days:layoutDays(Array.from({length:7},(_,i)=>dayData(shiftDate(mondayOf(shiftDate(selected.value,offset*7)),i))))})))
function openBlock(block){
  if(block.group.length===1)return detail(block)
  showGlassActionSheet({itemList:block.group.map(row=>`${row.startTime}  ${row.name}`),success:r=>detail(block.group[r.tapIndex])})
}
const colors=['#4475dd','#0c927d','#a664ce','#b66e36','#5873a0','#b65480']
function blockStyle(item){
  const color=item.color||colors[Math.max(0,courses.value.findIndex(c=>c.id===item.id))%colors.length]
  const unit=100/sectionCount.value
  return {top:`${(item.first-1)*unit}%`,height:`${(item.last-item.first+1)*unit}%`,left:'0%',width:'100%','--course':color}
}
function detail(item){
  const content=[item.date, [item.startTime,item.endTime].filter(Boolean).join('–'),item.type,item.location,item.seat,item.teacher,item.code,item.credits!=null?`${item.credits} 学分`:'',item.assessmentMethod,item.note||item.notes,...(item.timeSlots||[]).map(s=>[slotLabel(s),s.teacher,s.location].filter(Boolean).join(' · '))].filter(Boolean).join('\n')
  showGlassModal({title:item.name,content,showCancel:false})
}
</script>
<style scoped>
.term{max-width:390rpx}.board{width:100%;overflow:hidden}.week-pager{width:100%}.week-pager swiper-item{overflow:hidden}.week{display:flex;align-items:stretch}.column{flex:1;min-width:0;border-left:1px solid var(--line)}.column.rail{flex:0 0 78rpx;border:none}.head,.tick{display:flex;flex-direction:column;justify-content:center;align-items:center;font-size:22rpx;font-weight:600;height:93rpx}.head{color:var(--muted);height:86rpx;gap:2rpx}.tick{border-top:1px solid var(--line);height:94rpx}.clock{font-size:18rpx;font-weight:450;color:var(--muted);line-height:1.2}.current{color:var(--link);font-weight:800}.grid-body{position:relative}.block{position:absolute;display:flex;flex-direction:column;gap:4rpx;overflow:hidden;padding:8rpx 5rpx;line-height:1.22;font-size:21rpx;word-break:break-all;border-radius:15rpx;background:var(--course);background:linear-gradient(150deg,color-mix(in srgb,var(--course) 28%,var(--soft)),color-mix(in srgb,var(--course) 15%,var(--soft)));border:1px solid var(--rim);color:var(--ink)}.block-name{font-weight:690}.more{color:var(--link);font-weight:700}.place{font-size:19rpx}.arrow{font-size:38rpx;width:64rpx;padding:0}.month{display:grid;grid-template-columns:repeat(7,1fr);gap:12rpx 4rpx;padding:16rpx}.wd,.date{text-align:center;position:relative;line-height:78rpx}.wd{font-size:23rpx;color:var(--muted)}.outside{opacity:.42}.date.active{border-radius:28rpx;background:var(--accent);color:white}.dot{position:absolute;bottom:7rpx;left:calc(50% - 4rpx);width:8rpx;height:8rpx;border-radius:50%;background:currentColor}.entry{padding:26rpx;line-height:1.6;border-bottom:1px solid var(--line)}.entry:last-child{border:0}.name{font-size:29rpx;font-weight:690}
</style>
