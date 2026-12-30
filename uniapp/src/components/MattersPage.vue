<template>
  <view class="page-stack">
    <PageHeading title="事项" :subtitle="`${pending} 件待办`"><view v-if="tab!=='考试'" class="glass-pill" @tap="edit()">＋ 新建{{tab}}</view></PageHeading>
    <view class="segmented"><text v-for="name in ['清单','日程','考试']" :key="name" :class="{active:tab===name}" @tap="tab=name;draft=null">{{name}}</text></view>
    <GlassCard v-if="draft">
      <view class="editor">
        <input v-model="draft.title" :placeholder="tab+'名称'" maxlength="90" />
        <template v-if="tab==='日程'">
          <picker mode="date" :value="draft.date" @change="draft.date=$event.detail.value">{{draft.date}}</picker>
          <view class="row"><picker mode="time" :value="draft.startTime" @change="draft.startTime=$event.detail.value">开始　{{draft.startTime}}</picker><picker mode="time" :value="draft.endTime" @change="draft.endTime=$event.detail.value">结束　{{draft.endTime}}</picker></view>
          <input v-model="draft.note" placeholder="备注"/>
          <view class="between">每周重复<switch :checked="draft.weekly" @change="draft.weekly=$event.detail.value" :color="state.preferences.themeColor" /></view>
          <view v-if="draft.weekly" class="row"><input v-model="draft.repeatWeeks" type="number" placeholder="周数"/>周</view>
        </template>
        <template v-else>
          <view class="between">截止时间<switch :checked="draft.hasDeadline" @change="draft.hasDeadline=$event.detail.value" :color="state.preferences.themeColor"/></view>
          <template v-if="draft.hasDeadline">
            <view class="row"><picker mode="date" :value="draft.date" @change="draft.date=$event.detail.value">{{draft.date}}</picker><picker mode="time" :value="draft.time" @change="draft.time=$event.detail.value">{{draft.time}}</picker></view>
            <GlassSelect :options="reminders.map(reminderLabel)" :value="reminders.indexOf(draft.reminderMinutes)" title="提醒" @change="draft.reminderMinutes=reminders[$event.detail.value]"/>
          </template>
        </template>
        <view class="row"><view v-for="color in colors" :key="color" class="color" :style="{background:color}" @tap="draft.color=color">{{color===draft.color?'✓':''}}</view></view>
        <view class="between"><text class="danger-text" v-if="draft.id" @tap="remove">删除</text><text class="control" @tap="draft=null">取消</text><text class="glass-pill" @tap="save">保存</text></view>
      </view>
    </GlassCard>
    <template v-if="tab==='清单'">
      <GlassCard v-for="list in state.checklists" :key="list.id">
        <view class="list">
          <view class="between"><view class="stack filler"><text class="name">{{list.title}}</text><text v-if="list.deadline" class="muted">{{list.deadline.replace('T',' ')}} · {{reminderLabel(list.reminderMinutes)}}</text></view><text class="control" @tap="edit(list)">编辑</text></view>
          <view class="between progress"><text>{{finished(list)}} / {{list.items.length}}</text><text v-if="list.deadline">{{countdown(list)}}</text></view>
          <view class="track"><view class="fill" :style="{width:`${finished(list)*100/(list.items.length||1)}%`,background:list.color||'var(--accent)'}"/></view>
          <view v-for="item in list.items" :key="item.id" class="task row">
            <view class="checkbox" :class="{checked:item.done}" @tap="$emit('task-toggle',list.id,item.id)">{{item.done?'✓':''}}</view>
            <text class="filler" :class="{done:item.done}" @tap="editTask(list,item)">{{item.text}}</text>
            <text class="delete" @tap="$emit('task-delete',list.id,item.id)">×</text>
          </view>
          <view class="row new-task"><input class="filler" v-model="tasks[list.id]" confirm-type="done" placeholder="添加待办" @confirm="add(list.id)"/><text class="control" @tap="add(list.id)">添加</text></view>
        </view>
      </GlassCard>
    </template>
    <template v-else>
      <GlassCard v-for="(row,i) in rows" :key="row.id||i">
        <view class="row list"><view class="calendar stack" :style="{color:row.color||'var(--link)'}"><text>{{+row.date?.slice(5,7)}}月</text><text class="name">{{row.date?.slice(8,10)}}</text></view>
          <view class="stack filler"><text class="name">{{row.title||row.name||row.course}}</text><text>{{row.startTime}}–{{row.endTime}}</text>
          <text class="muted" v-if="row.weekly">每周 · {{row.repeatWeeks}} 周</text>
          <text class="muted" v-if="row.note||row.location||row.type">{{[row.note,row.location,row.seat,row.type].filter(Boolean).join(' · ')}}</text></view>
          <text class="control" v-if="tab==='日程'" @tap="edit(row)">编辑</text>
        </view>
      </GlassCard>
    </template>
    <GlassCard v-if="!rows.length&&!draft"><view class="blank">暂无{{tab}}</view></GlassCard>
  </view>
</template>
<script setup>
import GlassSelect from './GlassSelect.vue'
import { showGlassModal, showGlassActionSheet } from '../services/dialogs.js'
import {ref, computed, reactive, onUnmounted} from 'vue'
import GlassCard from './GlassCard.vue'
import PageHeading from './PageHeading.vue'
import {dateKey,eventConflict,examsForList,pad} from '../services/scheduleMath.js'
const props=defineProps({state:Object})
const emit=defineEmits(['task-add','task-toggle','task-edit','task-delete','checklist-add','checklist-delete','event-add','event-delete'])
const tab=ref('清单'), draft=ref(null), tasks=reactive({}), now=ref(Date.now())
const ticker=setInterval(()=>{now.value=Date.now()},1000)
onUnmounted(()=>clearInterval(ticker))
const reminders=[-1,0,5,10,15,30,60,120,1440,2880,10080]
const colors=['#477cdc','#149885','#e07839','#9b65de','#dc5775','#437897']
const examMinute = computed(() => Math.floor(now.value / 60000) * 60000)
const rows=computed(()=>{
  if(tab.value==='清单')return props.state.checklists
  if(tab.value==='考试')return examsForList(props.state.exams, new Date(examMinute.value))
  return [...props.state.events].sort((a,b)=>`${a.date} ${a.startTime}`.localeCompare(`${b.date} ${b.startTime}`))
})
const finished=list=>list.items.filter(x=>x.done).length
const pending=computed(()=>props.state.checklists.reduce((n,l)=>n+l.items.length-finished(l),0))
function countdown(list){
  if(list.items.length && finished(list)===list.items.length)return '已完成'
  const diff=Math.floor((Date.parse(list.deadline.replace(' ','T'))-now.value)/1000)
  if(!Number.isFinite(diff))return ''
  if(diff<=0)return '已截止'
  const days=Math.floor(diff/86400)
  return `${days?days+' 天 ':''}${pad(Math.floor(diff/3600)%24)}:${pad(Math.floor(diff/60)%60)}:${pad(diff%60)}`
}
function reminderLabel(value){if(value==null||value<0)return '不提醒';if(!value)return '截止时提醒';if(value%1440===0)return `提前 ${value/1440} 天`;if(value%60===0)return `提前 ${value/60} 小时`;return `提前 ${value} 分钟`}
function edit(row={}){
  const [date,time]=(row.deadline||'').split(/[ T]/)
  draft.value={title:'',date:date||dateKey(new Date()),time:time?.slice(0,5)||'23:59',hasDeadline:!!date,reminderMinutes:30,weekly:false,repeatWeeks:2,startTime:'08:00',endTime:'09:00',color:colors[0],...row}
  emitScroll()
}
function emitScroll(){uni.$emit('top')}
function save(){
  const v={...draft.value}
  const error=title=>uni.showToast({title,icon:'none'})
  if(!v.title.trim())return error('请输入名称')
  const submit=()=>{
    const done=ok=>{if(ok)draft.value=null;else error('时间或名称无效')}
    if(tab.value==='日程')emit('event-add',v,done)
    else emit('checklist-add',{...v,deadline:v.hasDeadline?`${v.date}T${v.time}`:''},done)
  }
  if(tab.value==='日程'){
    if(v.startTime>=v.endTime)return error('结束时间过早')
    if(v.weekly&&(!Number.isInteger(+v.repeatWeeks)||v.repeatWeeks<1||v.repeatWeeks>60))return error('周数为 1–60')
    const conflict=eventConflict(props.state,v)
    if(conflict)return showGlassModal({title:'时间冲突',content:conflict,confirmText:'仍保存',success:r=>{if(r.confirm)submit()}})
  }
  submit()
}
function remove(){showGlassModal({title:`删除${tab.value}？`,content:draft.value.title,success:r=>{if(r.confirm){emit(tab.value==='日程'?'event-delete':'checklist-delete',draft.value.id);draft.value=null}}})}
function add(id){const text=tasks[id]?.trim();if(text){emit('task-add',id,text);tasks[id]=''}}
function editTask(list,item){showGlassModal({title:'编辑待办',editable:true,content:item.text,success:r=>{if(r.confirm&&r.content?.trim())emit('task-edit',list.id,item.id,r.content)}})}
</script>
<style scoped>
.list{padding:28rpx}.name{font-size:31rpx;font-weight:700;word-break:break-word}.calendar{align-items:center;justify-content:center;border-radius:23rpx;background:var(--tint);width:100rpx;height:110rpx;font-size:22rpx;gap:0}.task,.new-task{min-height:78rpx;border-bottom:1px solid var(--line);word-break:break-word}.new-task{border:0;margin-top:12rpx}.new-task input{font-size:27rpx;background:transparent;color:var(--ink)}.progress{font-size:23rpx;color:var(--muted);margin-top:19rpx}.track,.fill{height:11rpx;border-radius:12rpx}.track{background:var(--line);margin:10rpx 0 17rpx}.fill{transition:width .25s}.checkbox{width:42rpx;height:42rpx;border:1px solid var(--muted);border-radius:50%;text-align:center}.checkbox.checked{background:var(--accent);border-color:transparent;color:white}.done{text-decoration:line-through;color:var(--muted)}.delete{font-size:36rpx;color:var(--muted);padding:6rpx 8rpx}.color{height:48rpx;text-align:center;border-radius:20rpx;color:white;line-height:48rpx}
</style>
