<template>
  <view class="page-stack">
    <PageHeading title="空闲教室" :subtitle="demo ? '演示数据 · 不代表实际空闲情况' : '西北工业大学 · 教室查询'">
      <text class="glass-pill" @tap="$emit('close')">返回</text>
    </PageHeading>
    <template v-if="supported">
      <view v-if="campuses.length" class="segmented">
        <text v-for="campus in campuses" :key="campus" :class="{active:campus===form.campus}" @tap="switchCampus(campus)">{{ campus }}</text>
      </view>
      <template v-if="options">
        <GlassCard>
          <view class="filters stack">
            <view class="between">
              <text class="step" @tap="setDate(addDays(form.date,-1))">‹</text>
              <picker mode="date" :value="form.date" @change="setDate($event.detail.value)">
                <view class="date">{{ dateLabel }}　周{{ weekdays[weekday(form.date)-1] }} ﹀</view>
              </picker>
              <text class="step" @tap="setDate(addDays(form.date,1))">›</text>
            </view>
            <view class="between">
              <text class="muted">{{ week ? '第 '+week.number+' 周 · '+week.start.slice(5)+' 至 '+week.end.slice(5) : '所选日期暂无教学周' }}</text>
              <text class="control" @tap="setDate(chinaDate(Date.now()))">今天</text>
            </view>
            <view class="segmented">
              <text v-for="[id,title] in modes" :key="id" :class="{active:id===mode}" @tap="switchMode(id)">{{title}}</text>
            </view>
            <view class="row">
              <GlassSelect class="filler" title="教学楼" :options="buildings" :value="Math.max(0,buildings.indexOf(form.building))" @change="selectFilter('building',buildings,$event)"/>
              <text v-if="mode!=='table'" class="control" @tap="expanded=!expanded">{{expanded?'收起':filtered?'已筛选':'更多筛选'}} {{ expanded ? '⌃' : '⌄' }}</text>
            </view>
            <view v-if="expanded && mode!=='table'" class="filter-pair">
              <GlassSelect title="教室类型" :options="types" :value="Math.max(0,types.indexOf(form.roomType))" @change="selectFilter('roomType',types,$event)"/>
              <GlassSelect title="座位数" :options="seats" label-key="name" :value="seatIndex" @change="change({seatCode:seats[$event.detail.value].code})"/>
            </view>
            <view v-if="mode==='detail'" class="row">
              <GlassSelect class="filler" title="开始节次" :options="starts" :value="form.first-1" @change="setFirst(+$event.detail.value+1)"/>
              <text class="muted">至</text>
              <GlassSelect class="filler" title="结束节次" :options="ends" :value="form.last-form.first" @change="change({last:form.first+Number($event.detail.value)})"/>
            </view>
            <view v-if="busy" class="query" @tap="cancel">{{busy}}　·　取消</view>
            <view v-else class="query" :class="{disabled:!week}" @tap="search(1,!!result)">{{result?'刷新结果':'查询空闲教室'}}</view>
          </view>
        </GlassCard>
        <text v-if="notice" class="muted">{{notice}}</text>
        <text v-if="mode==='table'" class="muted">周概览按教学楼统计，不区分教室类型和容量。</text>
      </template>
      <GlassCard v-else-if="busy">
        <view class="blank stack">
          <text>{{busy}}</text><text class="control" @tap="cancel">取消</text>
        </view>
      </GlassCard>
      <GlassCard v-if="error">
        <view class="blank stack"><text>{{ error }}</text><text class="control" @tap="retry">重新连接</text></view>
      </GlassCard>
      <template v-if="result">
        <view class="between">
          <text class="section-title">{{resultLabel}}</text>
          <text class="muted">{{stamp}} 更新{{error?' · 历史结果':''}}</text>
        </view>
        <template v-if="mode==='detail'">
          <GlassCard v-if="result.rooms.length">
            <view v-for="room in result.rooms" :key="room.key" class="room between" @tap="inspect(room)">
              <view class="stack filler">
                <text class="name">{{room.name}}</text>
                <text class="muted">{{[room.building,room.type,room.seat?room.seat+' 座':''].filter(Boolean).join(' · ')}}</text>
              </view>
              <text class="control">看全天 ›</text>
            </view>
          </GlassCard>
          <text v-if="result.current<result.pages && !busy" class="glass-pill" @tap="search(result.current+1)">加载更多 · 已显示 {{result.rooms.length}} 间</text>
        </template>
        <template v-else-if="mode==='classroom' && result.rooms.length">
          <view class="row muted"><view class="dot available"/>空闲<view class="dot"/>占用<text class="filler"/><text>数字为节次</text></view>
          <GlassCard>
            <view v-for="(room,i) in result.rooms" :key="i" class="room stack">
              <view class="between"><text class="name">{{room.name}}</text><text class="muted">{{room.free.length===options.units.length?'全天空闲':'空闲 '+room.free.length+' 节'}}</text></view>
              <view class="strip">
                <text v-for="unit in options.units" :key="unit" class="cell" :class="{available:room.free.includes(unit)}">{{unit}}</text>
              </view>
            </view>
          </GlassCard>
        </template>
        <GlassCard v-else-if="mode==='table'">
          <view class="matrix">
            <view class="grid-line">
              <text class="muted">节次</text>
              <view v-for="(day,i) in result.days" :key="day.date" class="stack" :class="{focus:day.date===form.date}">
                <text>{{weekdays[i]}}</text><text class="muted">{{+day.date.slice(-2)}}</text>
              </view>
            </view>
            <view v-for="(n,i) in options.units" :key="n" class="grid-line">
              <text class="muted">{{n}}</text>
              <text v-for="day in result.days" :key="day.date" class="heat" :style="heat(day.counts[i])" @tap="drill(day.date,n)">{{day.counts[i]}}</text>
            </view>
            <text class="muted">每格为该节空闲教室数，点数字查看名单。</text>
          </view>
        </GlassCard>
        <GlassCard v-if="result.rooms && !result.rooms.length"><view class="blank">没有符合条件的教室，试试其他时段或教学楼</view></GlassCard>
      </template>
      <text class="muted">空闲仅代表该节次未排课，教室是否开放请以现场为准。</text>
    </template>
    <GlassCard v-else><view class="blank">请在翱翔助手客户端查询，或打开学校官方页面。</view></GlassCard>
    <view class="glass-pill" @tap="openOfficialClassroom">打开学校官方页面 ↗</view>
  </view>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onBeforeUnmount } from 'vue'
import PageHeading from './PageHeading.vue'
import GlassCard from './GlassCard.vue'
import GlassSelect from './GlassSelect.vue'
import { ALL, chinaDate, weekday, addDays, roomTimes, defaultPeriod, names, dictionaries,
  queryFor, detailPage, roomDay, weeklyCounts } from '../services/idleClassroom.js'
import { classroomPortal, supportsClassrooms, openOfficialClassroom } from '../services/classroomPortal.js'

const props = defineProps({seed:Object})
defineEmits(['close'])
const portal = classroomPortal()
defineExpose({cancelLogin:portal.cancelLogin})
let demo = false
let request = portal.request
// #ifdef H5
import { demoQuery } from '../services/classroomDemo.js'
demo = !supportsClassrooms() && new URLSearchParams(location.search).get('demo') === '1'
if (demo) request = demoQuery
// #endif
const supported = supportsClassrooms() || demo
const modes = [['detail','找教室'],['classroom','全天分布'],['table','周概览']]
const weekdays = [...'一二三四五六日']
const mode = ref('detail')
const campuses = ref([]), options = ref(null), result = ref(null)
const expanded = ref(false), busy = ref(''), error = ref(''), notice = ref('')
const form = reactive({campus:'', building:ALL, roomType:ALL, seatCode:ALL, date:'', first:1, last:1})
const week = computed(() => options.value?.weeks.find(w => w.start<=form.date && w.end>=form.date))
const times = computed(() => roomTimes(form.date,form.campus))
const starts = computed(() => options.value.units.map(n => '第 '+n+' 节 · '+times.value[n-1].start))
const ends = computed(() => options.value.units.slice(form.first-1).map(n => '第 '+n+' 节 · '+times.value[n-1].end))
const dateLabel = computed(() => form.date.replace('-',' 年 ').replace('-',' 月 ')+' 日')
const buildings = computed(() => ['全部教学楼',...options.value.buildings])
const types = computed(() => ['全部类型',...options.value.types])
const seats = computed(() => [{name:'全部容量',code:ALL},...options.value.seats])
const seatIndex = computed(() => seats.value.findIndex(item=>item.code===form.seatCode))
const filtered = computed(() => form.roomType!==ALL || form.seatCode!==ALL)
const stamp = computed(() => new Date(result.value.at + 28800000).toISOString().slice(11,16))
const resultLabel = computed(() => {
  if (mode.value==='table') return '本周空闲数量'
  if (mode.value==='classroom') return (highlight.value || '全天分布')+' · '+result.value.rooms.length+' 间'
  const range = form.first===form.last ? form.first : form.first+'–'+form.last
  return '第 '+range+' 节空闲 · '+result.value.total+' 间'
})
const peak = computed(() => Math.max(1,...result.value.days.flatMap(day=>day.counts)))
const heat = n => n ? {background:'color-mix(in srgb,var(--accent) '+(12+Math.round(n/peak.value*42))+'%,transparent)'} : {}
const highlight = ref('')
const cache = new Map()
let revision = 0
const campusKey = 'aoxiang.classroom.campus'

function reset() {
  revision++
  result.value = null
  error.value = notice.value = busy.value = highlight.value = ''
}
function change(fields) {
  if (busy.value) portal.close()
  reset()
  Object.assign(form,fields)
}
function selectFilter(key, labels, event) {
  const i = +event.detail.value
  change({[key]:i ? labels[i] : ALL})
}
function setFirst(n) { change({first:n, last:Math.max(n,form.last)}) }
function setDate(date) { change({date}) }
function cancel() {
  revision++
  portal.close()
  busy.value = ''
  error.value = '已取消查询'
}
async function load(query, force = false) {
  const key = JSON.stringify(query)
  const cached = cache.get(key)
  if (!force && cached && Date.now()-cached.at < 300000) return cached
  const item = {data:await request(query), at:Date.now()}
  if (cache.size >= 24) cache.delete(cache.keys().next().value)
  cache.set(key,item)
  return item
}
async function switchCampus(campus) {
  if (busy.value) return
  reset()
  const ticket = revision
  const period = defaultPeriod(campus)
  const unit = form.date ? form.first : props.seed.unit || period.unit
  Object.assign(form,{campus,building:ALL,roomType:ALL,seatCode:ALL,date:form.date||props.seed.date||period.date})
  options.value = null
  busy.value = '正在读取教学楼和校历'
  try {
    const {data} = await load({mode:'options',params:{campus}})
    if (revision!==ticket) return
    const next = dictionaries(data,campus)
    if (!next.units.includes(unit)) {
      notice.value = '该校区没有第 '+unit+' 节，请重新选择节次'
      form.first = form.last = 1
    } else {
      form.first = form.last = unit
    }
    options.value = next
    uni.setStorageSync(campusKey,campus)
    if (week.value && !notice.value) await search()
  } catch (e) {
    if (revision===ticket) error.value = e.message
  } finally {
    if (revision===ticket) busy.value = ''
  }
}
async function start() {
  const ticket = ++revision
  busy.value = '正在连接学校教室服务'
  try {
    const {data} = await load({mode:'campus'})
    if (ticket!==revision) return
    campuses.value = names(data)
    if (!campuses.value.length) throw new Error('学校暂未提供校区信息')
    const preferred = form.campus || uni.getStorageSync(campusKey)
    busy.value = ''
    await switchCampus(campuses.value.includes(preferred) ? preferred : campuses.value[0])
  } catch (e) {
    if (revision===ticket) {error.value = e.message; busy.value = ''}
  }
}
function retry() {
  portal.close()
  cache.clear()
  error.value = ''
  if (options.value) search(1,true)
  else start()
}
function switchMode(id) {
  if (busy.value || (id===mode.value && !highlight.value)) return
  change({})
  mode.value = id
  if (week.value) search()
}
function drill(date,n) {
  change({date, first:n, last:n, roomType:ALL, seatCode:ALL})
  mode.value = 'detail'
  search()
}
function inspect(room) {
  change({building:room.building})
  mode.value = 'classroom'
  highlight.value = room.name
  search()
}
async function search(page = 1, force = false) {
  if (!week.value) return
  const ticket = ++revision
  busy.value = '正在查询'
  error.value = ''
  try {
    const query = queryFor(mode.value,form,week.value,page)
    if (force) cache.clear()
    const {data,at} = await load(query,force)
    if (ticket!==revision) return
    if (mode.value==='detail') {
      result.value = {...detailPage(data,page,page>1?result.value.rooms:[]),at}
    } else if (mode.value==='classroom') {
      let rooms = roomDay(data,form.date,options.value.units)
      if (highlight.value) rooms = rooms.filter(room=>room.name===highlight.value)
      result.value = {rooms,at}
    } else {
      result.value = {days:weeklyCounts(data,week.value.start,options.value.units),at}
    }
    notice.value = ''
  } catch (e) {
    if (ticket===revision) error.value = e.message
  } finally {
    if (ticket===revision) busy.value = ''
  }
}
onMounted(() => { if (supported) start() })
onBeforeUnmount(() => { revision++; portal.close(); cache.clear() })
</script>

<style scoped>
.filters,.matrix{padding:24rpx;gap:18rpx}.date,.name{font-weight:700;font-size:28rpx}
.step{display:flex;align-items:center;justify-content:center;width:65rpx;height:65rpx;border-radius:50%;background:var(--tint);color:var(--link);font-size:40rpx}
.filter-pair{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:14rpx}
.query{background:var(--accent);color:white;border-radius:22rpx;line-height:80rpx;text-align:center;font-weight:650}.disabled{opacity:.45}
.room{padding:24rpx 0;margin:0 26rpx;border-bottom:1px solid var(--line);gap:12rpx}.room:last-child{border:0}
.strip{display:flex;gap:5rpx}.cell,.heat,.dot{background:var(--line);border-radius:9rpx;text-align:center}
.cell{flex:1;line-height:51rpx;font-size:21rpx;color:var(--muted)}.dot{width:22rpx;height:22rpx}
.available{background:var(--tint);color:var(--link);font-weight:700;border:1px solid var(--accent)}
.grid-line{display:grid;grid-template-columns:repeat(8,1fr);gap:6rpx;align-items:center;text-align:center;font-size:23rpx;margin-bottom:9rpx}
.heat{line-height:53rpx}.focus{font-weight:750;color:var(--link)}
</style>
