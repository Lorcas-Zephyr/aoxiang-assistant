<template>
  <view class="page-stack">
    <PageHeading :title="menus.find(item => item[0] === section)?.[1] || '设置'">
      <text v-if="section" class="glass-pill" @tap="onBack">‹ 返回</text>
    </PageHeading>
    <template v-if="!section">
      <GlassCard accent>
        <view class="profile-card">
          <view class="profile-avatar">{{ initial }}</view>
          <view class="profile-copy">
            <text class="profile-name">{{ profileLabel }}</text>
            <text v-if="signedIn && (maskedId || state.profile.name)" class="profile-sub">{{ maskedId || '已登录' }}</text>
          </view>
          <view class="small-action" @tap="$emit('account')">{{ signedIn ? '切换' : '登录' }}</view>
        </view>
        <view v-if="signedIn || sessionAction" class="account-actions">
          <view v-if="sessionAction" class="session-action" :class="{busy:state.android.longSessionBusy}" @tap="requestSession">{{ sessionAction }}</view>
          <text v-if="signedIn" class="logout-action" @tap="$emit('logout')">退出登录</text>
        </view>
      </GlassCard>

      <GlassCard>
        <view v-for="[key,label,icon,tone] in menus" :key="key" class="menu" @tap="key==='管理' ? $emit('open','manage') : section=key">
          <SettingRow :title="label" :icon="icon" :tone="tone"><text class="muted">›</text></SettingRow>
        </view>
      </GlassCard>
    </template>
    <template v-if="section==='页面'">
      <GlassCard>
        <SettingRow title="事项页面" icon="✓" tone="mint"><switch :checked="p.mattersEnabled" color="#5bbca7" @change="change('mattersEnabled',$event)" /></SettingRow>
        <SettingRow title="深色外观" icon="◐" tone="blue"><switch :checked="p.darkMode" color="#667fe8" @change="change('darkMode',$event)" /></SettingRow>
        <SettingRow title="课表显示考试" icon="▦" tone="peach"><switch :checked="p.scheduleShowExams" color="#e7a17b" @change="change('scheduleShowExams',$event)" /></SettingRow>
        <SettingRow title="打开时进入" icon="⌂" tone="violet"><GlassSelect :options="tabLabels" :value="tabIndex" title="打开时进入" @change="changeStartup"/></SettingRow>
        <view class="palette"><view v-for="color in colors" :key="color" class="swatch" :class="{ active: p.themeColor === color }" :style="{ background: color }" @tap="changeValue('themeColor',color)"></view></view>
      </GlassCard>
    </template>
    <template v-if="section==='自动同步'">
      <!-- #ifdef APP-HARMONY -->
      <text class="profile-sub">桌面卡片按下方开关和间隔联网刷新。每张卡片每天最多定时刷新 50 次，系统可能延迟。登录过期后请打开应用重新同步。</text>
      <!-- #endif -->
      <GlassCard>
        <SettingRow v-for="item in autoItems" :key="item.key" :title="item.title" icon="↻" tone="blue">
          <view class="row-actions"><text class="interval" @tap="$emit('interval',item.key)">{{ intervalLabel(item.key) }}　⌄</text><switch :checked="p[item.enabled]" color="#667fe8" @change="change(item.enabled,$event)" /></view>
        </SettingRow>
        <SettingRow v-if="state.android" title="开机自动同步" icon="power" tone="mint"><switch :checked="p.bootAutoStart" color="#5bbca7" @change="change('bootAutoStart',$event)" /></SettingRow>
        <SettingRow v-for="item in webItems" :key="item.key" :title="item.title" icon="◉" tone="peach"><switch :checked="p[item.key]" color="#e7a17b" @change="change(item.key,$event)" /></SettingRow>
      </GlassCard>
    </template>
    <template v-if="section==='系统权限' && state.android">
      <GlassCard>
        <SettingRow v-for="[id,title] in permissions" :key="id" :title="title" icon="↗" tone="blue"><text class="interval" @tap="$emit('native',id)">{{ state.android[id] ? '已允许' : '设置　›' }}</text></SettingRow>
      </GlassCard>
    </template>
    <template v-if="section==='通知'">
      <GlassCard>
        <!-- #ifdef APP-HARMONY -->
        <SettingRow title="系统通知" icon="↗" tone="blue"><text class="control" @tap="$emit('allow-notifications')">授权　›</text></SettingRow>
        <!-- #endif -->
        <template v-if="!state.android">
          <SettingRow title="上课提醒" icon="◷" tone="blue"><switch :checked="p.courseReminderEnabled" color="#667fe8" @change="toggleCourseReminder"/></SettingRow>
          <SettingRow v-if="p.courseReminderEnabled" title="提前时间" icon="◷" tone="mint">
            <GlassSelect :options="leadLabels" :value="courseLeadTimes.indexOf(p.courseReminderMinutes)" title="上课提醒" @change="changeValue('courseReminderMinutes', courseLeadTimes[$event.detail.value])"/>
          </SettingRow>
        </template>
        <SettingRow title="成绩变化" icon="G" tone="violet"><switch :checked="p.gradeNotices" color="#667fe8" @change="change('gradeNotices',$event)" /></SettingRow>
        <SettingRow title="课表变化" icon="▦" tone="peach"><switch :checked="p.scheduleNotices" color="#e7a17b" @change="change('scheduleNotices',$event)" /></SettingRow>
        <SettingRow title="低电量" icon="ϟ" tone="mint"><switch :checked="p.electricityNotices" color="#5bbca7" @change="change('electricityNotices',$event)" /></SettingRow>
        <SettingRow title="校车通知" icon="↗" tone="blue"><switch :checked="p.busNotices" color="#667fe8" @change="change('busNotices',$event)" /></SettingRow>
        <SettingRow v-if="p.busNotices" title="发车前 30 分钟" icon="◷" tone="peach"><switch :checked="p.busDepartureReminder" color="#e7a17b" @change="change('busDepartureReminder',$event)" /></SettingRow>
        <SettingRow v-if="p.busNotices" title="预约状态变化" icon="✓" tone="mint"><switch :checked="p.busStatusReminder" color="#5bbca7" @change="change('busStatusReminder',$event)" /></SettingRow>
        <SettingRow title="低电量阈值" icon="ϟ" tone="mint"><view class="threshold"><input type="digit" :value="String(p.electricityThreshold)" @blur="saveThreshold"/><text>度</text></view></SettingRow>
      </GlassCard>
    </template>
    <template v-if="section==='同步数据'">
      <GlassCard>
        <SettingRow title="成绩" icon="G" tone="violet"><text class="last-sync" @tap="$emit('sync','grades')">{{ updated('grades') }}　↻</text></SettingRow>
        <SettingRow title="课表与考试" icon="▦" tone="blue"><text class="last-sync" @tap="$emit('sync','schedule')">{{ updated('schedule') }}　↻</text></SettingRow>
        <SettingRow title="宿舍电费" icon="ϟ" tone="mint"><text class="last-sync" @tap="$emit('sync','electricity')">{{ updated('electricity') }}　↻</text></SettingRow>
        <SettingRow title="校园网费" icon="◉" tone="peach"><text class="last-sync" @tap="$emit('sync','networkFee')">{{ updated('networkFee') }}　↻</text></SettingRow>
        <SettingRow title="校车" icon="↗" tone="blue"><text class="last-sync" @tap="$emit('sync','bus')">{{ updated('bus') }}　↻</text></SettingRow>
        <view class="sync-all" @tap="$emit('sync')">全部更新</view>
      </GlassCard>
    </template>
    <template v-if="section==='关于'">
      <GlassCard>
        <SettingRow title="翱翔 · NPU" icon="翱" tone="blue"><text class="last-sync">v{{ versionName }}</text></SettingRow>
        <SettingRow title="项目仓库" icon="↗" tone="mint">
          <!-- #ifdef APP-HARMONY -->
          <text class="control" @tap="openProject('atomgit')">AtomGit</text>　<text class="control" @tap="openProject('github')">GitHub</text>
          <!-- #endif -->
          <!-- #ifndef APP-HARMONY -->
          <text class="control" @tap="openProject('github')">GitHub</text>　<text class="control" @tap="openProject('repository')">GitCode</text>
          <!-- #endif -->
        </SettingRow>
        <SettingRow title="用户群" icon="Q" tone="violet"><text class="control" @tap="copyGroup">450804497　复制</text></SettingRow>
        <SettingRow title="支持开发" icon="♡" tone="peach"><text class="control" @tap="support=!support">{{support?'收起':'赞赏码'}}</text></SettingRow>
        <image v-if="support" class="support" src="/static/support.png" mode="aspectFit"/>
        <view class="about-action" @tap="$emit('check-update')">检查更新　↗</view>
      </GlassCard>
    </template>
  </view>
</template>

<script setup>
import { openLink } from '../services/platform.js'
import { versionName } from '../manifest.json'
// #ifdef APP-HARMONY
import { projectUrls } from '../services/projectReleases.js'
// #endif
import { longSessionAction } from '../services/androidShell.js'
import { computed, ref } from 'vue'
import GlassCard from './GlassCard.vue'
import PageHeading from './PageHeading.vue'
import SettingRow from './SettingRow.vue'
import GlassSelect from './GlassSelect.vue'
const props = defineProps({ state: { type: Object, required: true } })
const emit = defineEmits(['open','preference', 'account', 'sync', 'interval', 'check-update', 'native', 'logout','allow-notifications'])
import { courseLeadTimes } from '../services/reminders.js'
const section = ref('')
const menus = computed(() => [
  ['管理','管理','◈','mint'], ['同步数据','同步数据','▦','mint'], ['自动同步','自动同步','↻','blue'],
  ['页面','外观与页面','◐','blue'], ['通知','通知提醒','◷','peach'],
  ...(props.state.android ? [['系统权限','系统权限','↗','violet']] : []), ['关于','关于','翱','violet']
])
function onBack() {
  if (!section.value) return false
  section.value = ''
  return true
}
defineExpose({onBack})
const support=ref(false)
function openProject(id){
  // #ifdef APP-HARMONY
  openLink(projectUrls[id])
  // #endif
  // #ifndef APP-HARMONY
  if(props.state.android)return emit('native',id)
  openLink(id==='github'?'https://github.com/Lorcas-Zephyr/aoxiang-assistant':'https://gitcode.com/lorcas/aoxiang-assistant')
  // #endif
}
function copyGroup(){uni.setClipboardData({data:'450804497'})}
const p = computed(() => props.state.preferences)
const signedIn = computed(() => !!props.state.profile.signedIn)
const sessionAction = computed(() => longSessionAction(props.state.android))
function requestSession() {
  if (sessionAction.value && !props.state.android.longSessionBusy) emit('native', 'session')
}
const permissions = [['notifications','系统通知'], ['alarm','精确闹钟'], ['battery','电池优化'], ['startup','自启动'], ['power','后台运行']]
const profileLabel = computed(() => signedIn.value ? props.state.profile.name || '已登录' : '未登录')
const initial = computed(() => signedIn.value ? Array.from(props.state.profile.name || '✓')[0] : 'N')
const maskedId = computed(() => { if(!signedIn.value)return '';const value=String(props.state.profile.studentId||''); return value.length>4?`${value.slice(0,2)}••••${value.slice(-2)}`:value })
const colors = ['#5f7fe8','#e53935','#1e88e5','#43a047','#fb8c00','#8e24aa','#00acc1','#3949ab']
const allTabs = [['home','首页'],['schedule','课表'],['grades','成绩'],['matters','事项'],['manage','管理'],['settings','设置']]
const startupTabs = computed(() => allTabs.filter(([id]) => id !== 'matters' || p.value.mattersEnabled))
const tabLabels = computed(() => startupTabs.value.map((row) => row[1]))
const tabIndex = computed(() => Math.max(0,startupTabs.value.findIndex(([id])=>id===p.value.startupTab)))
const autoItems = [
  { key:'grades', enabled:'autoGrade', title:'成绩' },
  { key:'schedule', enabled:'autoSchedule', title:'课表' },
  { key:'electricity', enabled:'autoElectricity', title:'电费' },
  { key:'networkFee', enabled:'autoNetworkFee', title:'网费' },
  { key:'bus', enabled:'autoBus', title:'校车' },
]
const webItems = computed(() => [
  {key:'showGradeCollectionWeb',title:'成绩采集时显示网页'},
  {key:'showScheduleCollectionWeb',title:'课表采集时显示网页'},
  {key:'showElectricityCollectionWeb',title:'电费采集时显示网页'},
  {key:'showNetworkFeeCollectionWeb',title:'网费采集时显示网页'},
  {key:'showBusCollectionWeb',title:'校车采集时显示网页'},
].filter(item => !props.state.android || item.key !== 'showNetworkFeeCollectionWeb'))
const leadLabels = courseLeadTimes.map(minutes => '提前 ' + minutes + ' 分钟')
function toggleCourseReminder(event) {
  change('courseReminderEnabled', event)
  // #ifdef APP-HARMONY
  if (event.detail.value) emit('allow-notifications')
  // #endif
}
function change(key,event){emit('preference',key,Boolean(event.detail.value))}
function changeValue(key,value){emit('preference',key,value)}
function changeStartup(event){const index=Number(event.detail.value);emit('preference','startupTab',startupTabs.value[index]?.[0]||'home')}
function saveThreshold(event){const value=Number(event.detail.value);if(Number.isFinite(value)&&value>=0)emit('preference','electricityThreshold',value)}
function intervalLabel(key){if(key==='grades')key='grade';const value=p.value[`${key}IntervalValue`]||10;const unit=p.value[`${key}IntervalUnit`]||'分钟';return `${value}${unit}`}
function updated(key){const value=props.state.sync[key];if(!value)return '未同步';const date=new Date(value);return Number.isNaN(date.getTime())?'未同步':`${date.getMonth()+1}/${date.getDate()} ${date.toLocaleTimeString('zh-CN',{hour:'2-digit',minute:'2-digit'})}`}
</script>

<style scoped>
.menu + .menu{border-top:1px solid var(--line)}
.support{display:block;width:100%;height:580rpx}

.account-actions{display:flex;align-items:center;gap:20rpx;padding:0 20rpx 20rpx;color:var(--link);font-size:25rpx}
.session-action,.logout-action{flex:1;text-align:center;padding:17rpx 0;border-radius:20rpx;font-weight:650}
.session-action{background:var(--tint);border:1px solid var(--rim)}
.session-action.busy{opacity:.6}
.logout-action{color:var(--muted);background:var(--soft)}

.page-stack{display:flex;flex-direction:column;gap:20rpx}
.section-line{padding:0 4rpx}
.section-title{color:var(--ink);font-size:31rpx;font-weight:750}
.profile-card{display:flex;align-items:center;gap:15rpx;padding:20rpx}
.profile-avatar{width:70rpx;height:70rpx;display:flex;align-items:center;justify-content:center;border-radius:23rpx;background:linear-gradient(145deg,#80a2f8,#6579e8);color:#fff;font-size:30rpx;font-weight:800}
.profile-copy{flex:1;display:flex;flex-direction:column;gap:6rpx}
.profile-name{color:var(--ink);font-size:30rpx;font-weight:760}
.profile-sub{color:var(--muted);font-size:24rpx}
.small-action,.sync-all{padding:12rpx 18rpx;border-radius:18rpx;background:var(--tint);color:var(--link);font-size:24rpx;font-weight:650}
.palette{display:flex;justify-content:space-between;padding:20rpx 24rpx 28rpx}
.swatch{width:48rpx;height:48rpx;border:4rpx solid rgba(255,255,255,.92);border-radius:50%;box-shadow:0 2rpx 8rpx rgba(50,60,90,.18)}
.swatch.active{outline:3rpx solid #9eafd9}
.picker-value{padding:10rpx 12rpx;border-radius:14rpx;background:var(--soft);color:var(--link);font-size:24rpx}
.row-actions{display:flex;align-items:center;gap:6rpx}
.interval,.last-sync{color:var(--link);font-size:23rpx;white-space:nowrap}
.threshold{display:flex;align-items:center;gap:7rpx;color:var(--muted);font-size:24rpx}
.threshold input{width:90rpx;height:54rpx;padding:0 12rpx;border-radius:14rpx;background:var(--soft);text-align:right;color:var(--ink)}
.sync-all{margin:10rpx 18rpx 18rpx;text-align:center}
.about-action{padding:16rpx 19rpx;color:var(--link);font-size:24rpx}

</style>
