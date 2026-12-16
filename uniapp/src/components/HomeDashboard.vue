<template>
  <view class="page-stack">
    <PageHeading title="翱翔助手" :subtitle="dateLabel">
      <view class="glass-pill refresh" @tap="$emit('sync')"><LineIcon name="sync"/></view>
    </PageHeading>
    <GlassCard accent>
      <view class="flight" @tap="$emit('open','schedule')">
        <image class="flight-art" src="/static/flight.svg" mode="aspectFill" />
        <view class="flight-copy">
          <text class="term cut">{{ semester?.name || '今日课程' }}</text>
          <text class="big">{{ weekLabel }}</text>
          <view class="row"><text>{{ count }} 节课</text><text class="divider">/</text><text>{{ examLabel }}</text></view>
        </view>
        <view class="go-week">课表　›</view>
      </view>
    </GlassCard>
    <GlassCard><view class="metrics" @tap="$emit('open','grades')">
      <view v-for="item in metrics" :key="item[0]" class="metric stack"><text class="muted">{{ item[0] }}</text><text class="value">{{ item[1] }}</text></view>
    </view></GlassCard>
    <view class="between"><text class="section-title">今日安排</text><text v-if="state.preferences.mattersEnabled" class="control" @tap="$emit('open','matters')">待办 {{ pending }}　›</text></view>
    <GlassCard>
      <view v-if="!entries.length" class="between empty"><text class="muted">今天暂无安排</text><text class="control" @tap="$emit('open','manage')">添加课程　＋</text></view>
      <view v-for="(entry,index) in entries" :key="index" class="agenda row" @tap="$emit('open',entry.kind==='日程'?'matters':'schedule')">
        <view class="stack times"><text>{{ entry.startTime }}</text><text class="muted">{{ entry.endTime }}</text></view>
        <view class="bar" :style="{background:entry.color||'var(--accent)'}"></view>
        <view class="stack filler"><text class="cut name">{{ entry.name }}</text><text class="muted cut">{{ [entry.location,entry.teacher,entry.seat,entry.note].filter(Boolean).join(' · ') }}</text></view>
        <text class="muted">{{ entry.kind }}</text>
      </view>
    </GlassCard>
    <view class="between"><text class="section-title">校园服务</text><text v-if="nextTrip" class="muted cut" @tap="$emit('open','bus')">{{ nextTrip.departTime }}　{{ nextTrip.routeName }}</text></view>
    <view class="services">
      <GlassCard v-for="[id,label,value,unit] in services" :key="id">
        <view class="service stack" @tap="id==='bus'?$emit('open','bus'):$emit('sync',id)">
          <view class="row"><LineIcon :name="id"/><text class="muted">{{ label }}</text></view>
          <view class="cut"><text class="value">{{ value ?? '—' }}</text> <text class="unit">{{ unit }}</text></view>
          <text v-if="state[id].updatedAt" class="muted">{{ updateTime(state[id].updatedAt) }}</text>
        </view>
      </GlassCard>
    </view>
  </view>
</template>
<script setup>
import { ref, computed, onUnmounted } from 'vue'
import GlassCard from './GlassCard.vue'
import PageHeading from './PageHeading.vue'
import LineIcon from './LineIcon.vue'
import {dateKey, entriesForDate, selectedSemester, semesterWeek, pad} from '../services/scheduleMath.js'
import {gradeStats} from '../services/syncDiff.js'
const props = defineProps({state:Object})
defineEmits(['open','sync'])
const now=ref(new Date())
const timer=setInterval(()=>{now.value=new Date()},60000)
onUnmounted(()=>clearInterval(timer))
const key=computed(()=>dateKey(now.value))
const dateLabel=computed(()=>`${now.value.getMonth()+1}月${now.value.getDate()}日　星期${'日一二三四五六'[now.value.getDay()]}`)
const semester=computed(()=>selectedSemester(props.state,now.value))
const entries=computed(()=>entriesForDate(props.state,now.value,semester.value))
const count=computed(()=>entries.value.filter(x=>x.kind==='课程').reduce((n,x)=>n+x.last-x.first+1,0))
const weekLabel=computed(()=>{
  const term=semester.value
  if(!term?.startDate) return '我的课表'
  if(key.value < term.startDate) return '尚未开学'
  if(term.endDate && key.value>term.endDate) return '学期结束'
  return `第 ${semesterWeek(now.value,term)} 周`
})
const examLabel=computed(()=>{
  const next=props.state.exams.filter(x=>x.date>=key.value && !x.finished).map(x=>x.date).sort()[0]
  if(!next)return '暂无考试'
  return next===key.value?'今天有考试':`${+next.slice(5,7)}月${+next.slice(8)}日考试`
})
const metrics=computed(()=>{
  const {gpa,weighted,credits}=gradeStats(props.state)
  return [['平均绩点',gpa],['加权成绩',weighted],['已修学分',credits]]
})
const pending=computed(()=>props.state.checklists.reduce((n,l)=>n+l.items.filter(x=>!x.done).length,0))
const bookings=computed(()=>props.state.bus.reservations.filter(x=>!x.date||x.date>=key.value).filter(x=>!/取消|拒绝|失效|驳回/.test(x.status)))
const nextTrip=computed(()=>bookings.value.slice().sort((a,b)=>`${a.date}${a.departTime}`.localeCompare(`${b.date}${b.departTime}`))[0])
const services=computed(()=>[['electricity','电量',props.state.electricity.balance,'度'],['networkFee','网费',props.state.networkFee.balance,'元'],['bus','校车',bookings.value.length,'预约']])
function updateTime(value){const d=new Date(value);return dateKey(d)===key.value?`${pad(d.getHours())}:${pad(d.getMinutes())}`:`${d.getMonth()+1}月${d.getDate()}日`}
</script>
<style scoped>
.refresh{width:84rpx;height:84rpx;font-size:42rpx;padding:0}.flight{position:relative;display:flex;align-items:flex-end;justify-content:space-between;background:linear-gradient(130deg,var(--accent),#417ce8 62%,#4e9be0);color:white;min-height:295rpx;padding:38rpx;overflow:hidden}.flight-art{position:absolute;width:100%;height:100%;inset:0;pointer-events:none}.flight-copy{position:relative;display:flex;flex-direction:column;gap:12rpx;font-size:25rpx}.term{max-width:370rpx;font-weight:550}.big{font-size:58rpx;font-weight:790;letter-spacing:-2rpx;line-height:1.3}.divider{opacity:.5}.go-week{position:relative;border:1px solid #ffffff72;background:#eaf5ff35;padding:10rpx 22rpx;border-radius:50rpx;backdrop-filter:blur(16px);font-size:24rpx}
.metrics{display:flex;padding:30rpx 0}.metric{flex:1;text-align:center;border-right:1px solid var(--line)}.metric:last-child{border:0}.value{font-size:41rpx;line-height:1.2;font-weight:750;letter-spacing:-1rpx}.empty{padding:22rpx 28rpx}.agenda{margin:0 26rpx;padding:20rpx 0;border-bottom:1px solid var(--line)}.agenda:last-child{border:0}.name,.times{font-weight:650}.times{font-size:25rpx}.bar{width:7rpx;height:65rpx;border-radius:9rpx}.services{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:15rpx}.service{padding:26rpx 20rpx;gap:16rpx}.service .row{font-size:34rpx;gap:10rpx;color:var(--link)}.service .value{font-size:34rpx}.unit{font-size:21rpx;color:var(--muted)}
</style>
