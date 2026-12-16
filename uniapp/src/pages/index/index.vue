<template>
  <view class="app-frame" :class="{ 'theme-dark': state.preferences.darkMode }" :style="{ '--accent': state.preferences.themeColor || '#5f7fe8' }">
    <view class="ambient ambient-blue"></view><view class="ambient ambient-mint"></view>
    <GlassDialogHost />
    <!-- #ifdef APP-HARMONY -->
    <HarmonyPortalHost />
    <!-- #endif -->
    <view v-if="syncStatus" class="sync-status" @tap="cancelSync">{{ syncStatus }}　×</view>
    <scroll-view :scroll-top="scroll" @scroll="position=$event.detail.scrollTop" :key="activeTab" class="page-scroll" scroll-y :show-scrollbar="false" enable-back-to-top>
      <component
        :is="currentComponent"
        :key="activeTab"
        :state="state"
        @open="go"
        @preference="onPreference"
        @add="addItem"
        @native="sendNative"
        @allow-notifications="allowNotifications"
        @logout="logout"
        @export="exportData"
        @import="importData"
        @sync="syncData"
        @account="editAccount"
        @interval="chooseInterval"
        @check-update="checkForUpdates"
        @scan="scanImport"
        @semester-save="saveSemester"
        @semester-delete="removeSemester"
        @semester-select="selectSemester"
        @checklist-add="addChecklistGroup"
        @task-add="addTask"
        @task-toggle="toggleTask"
        @task-edit="editTask"
        @task-delete="removeTask"
        @checklist-delete="removeChecklist"
        @event-add="addEvent"
        @event-delete="removeEvent"
      />
      <view class="scroll-tail"></view>
    </scroll-view>
    <view class="bottom-shell safe-bottom"><view class="bottom-nav">
      <view v-for="tab in tabs" :key="tab.id" class="nav-item" :class="{ selected: activeTab === tab.id }" @tap="go(tab.id)">
        <view class="nav-icon-wrap"><LineIcon :name="tab.id" /><view v-if="tab.id === 'matters' && pendingCount" class="nav-dot"></view></view>
        <text class="nav-label">{{ tab.title }}</text>
      </view>
    </view></view>
  </view>
</template>

<script setup>
import { computed, ref, onUnmounted, nextTick, watch } from 'vue'
import { onHide, onShow } from '@dcloudio/uni-app'
import LineIcon from '../../components/LineIcon.vue'
import GlassDialogHost from '../../components/GlassDialogHost.vue'
import { showGlassModal, showGlassActionSheet } from '../../services/dialogs.js'
import BusPage from '../../components/BusPage.vue'
import HomeDashboard from '../../components/HomeDashboard.vue'
import SchedulePage from '../../components/SchedulePage.vue'
import GradesPage from '../../components/GradesPage.vue'
import MattersPage from '../../components/MattersPage.vue'
import ManagePage from '../../components/ManagePage.vue'
import SettingsPage from '../../components/SettingsPage.vue'
// #ifdef APP-HARMONY
import { cardSnapshot } from '../../services/cardSnapshot.js'
import { dateKey } from '../../services/scheduleMath.js'
import HarmonyPortalHost from '../../components/HarmonyPortalHost.vue'
// #endif
import {
  appState, saveChecklist, addChecklistItem, addManualEvent, addTaskToList, deleteChecklistItem, editChecklistItem,
  deleteSemester, upsertSemester,
  createExportSnapshot, deleteChecklist, deleteManualEvent, enabledTabs,
  importSnapshot, refreshNative, clearAccount, migrateLegacyAndroidData, parseBackupText, persistState, setPreference, toggleChecklistItem,
} from '../../store/index.js'
import { nativeShell, sendNative, androidTabs } from '../../services/androidShell.js'
import { startPortalCollection, hasActivePortalCollection, cancelPortalCollection } from '../../services/portalCollector.js'
import { harmonyCommand, openLink } from '../../services/platform.js'
import { pendingReminders, reconcileReminders, reservationKey, reservationStatus } from '../../services/reminders.js'
import { applyTranscript, applySchedule } from '../../services/syncDiff.js'
import { applySyncIntervalSelection, syncIntervalOptions } from '../../services/syncInterval.js'

const scroll = ref(0)
let position = 0
function top() { scroll.value = position; nextTick(() => {scroll.value = 0}) }
uni.$on('top', top)
onUnmounted(()=>uni.$off('top', top))
const state = appState
const activeTab = ref('home')
const syncStatus = ref('')
const pages = { bus: BusPage, home: HomeDashboard, schedule: SchedulePage, grades: GradesPage, matters: MattersPage, manage: ManagePage, settings: SettingsPage }
const metadata = [
  { id: 'home', title: '首页', icon: '⌂' },
  { id: 'schedule', title: '课表', icon: '▦' },
  { id: 'grades', title: '成绩', icon: 'G' },
  { id: 'matters', title: '事项', icon: '✓' },
  { id: 'manage', title: '管理', icon: '◈' },
  { id: 'settings', title: '设置', icon: '⚙' },
]
const tabs = computed(() => metadata.filter((item) => enabledTabs().includes(item.id)))
const currentComponent = computed(() => pages[activeTab.value] || HomeDashboard)
const pendingCount = computed(() => state.checklists.reduce((sum, list) => sum + (list.items || []).filter((item) => !item.done).length, 0))
let automaticQueueRunning = false
let firstShow = true
let foregroundTimer = null
let foreground = false
// #ifdef APP-HARMONY
const cardDate = ref(dateKey(new Date()))
let cardWrites = Promise.resolve()
function updateCards(snapshot) {
  cardWrites = cardWrites.then(() => harmonyCommand('cards', snapshot))
    .catch(error => console.warn('卡片更新失败', error))
}
watch(() => cardSnapshot(state, new Date(`${cardDate.value}T00:00:00`)), updateCards, { immediate: true })
function finishSync() { harmonyCommand('finishSync').catch(() => {}) }
// #endif

if (nativeShell) {
  window.campusEvent = (event, value) => {
    if (event === 'tab') go(androidTabs[Number(value)])
    if (event === 'import') importData(value)
    if (event === 'refresh') refreshNative()
    if (event === 'status') syncStatus.value = value
  }
  onUnmounted(() => { delete window.campusEvent })
}
watch(() => state.preferences.mattersEnabled, enabled => {
  if (!enabled && activeTab.value === 'matters') go('home')
})
function cancelSync() {
  queueRevision++
  if (nativeShell) sendNative('cancel')
  else cancelPortalCollection()
}
onShow(() => {
  foreground = true
  // #ifdef APP-HARMONY
  cardDate.value = dateKey(new Date())
  finishSync()
  // #endif
  if (firstShow) {
    firstShow = false
    migrateLegacyAndroidData()
    sendNative('ready')
    if (pages[state.preferences.startupTab] && enabledTabs().includes(state.preferences.startupTab)) activeTab.value = state.preferences.startupTab
  }
  if (activeTab.value !== 'bus' && !enabledTabs().includes(activeTab.value)) activeTab.value = 'home'
  if (nativeShell) return
  checkReminders()
  runDueSyncs()
  if (foregroundTimer) clearInterval(foregroundTimer)
  foregroundTimer = setInterval(() => {
    // #ifdef APP-HARMONY
    cardDate.value = dateKey(new Date())
    // #endif
    checkReminders()
    runDueSyncs()
  }, 60 * 1000)
})
onHide(() => {
  foreground = false
  clearInterval(foregroundTimer)
  foregroundTimer = null
  // #ifdef APP-HARMONY
  if (hasActivePortalCollection()) harmonyCommand('delaySync').catch(() => {})
  // #endif
})

function go(id) {
  if (id === 'matters' && !state.preferences.mattersEnabled) return
  if (pages[id]) { activeTab.value = id; sendNative('tab', id === 'bus' ? 6 : androidTabs.indexOf(id)) }
}
function onPreference(key, value) {
  setPreference(key, value)
  if (key === 'mattersEnabled' && !value) {
    if (activeTab.value === 'matters') activeTab.value = 'home'
    if (state.preferences.startupTab === 'matters') setPreference('startupTab', 'home')
  }
}
async function allowNotifications(){
  try { await harmonyCommand('allow');checkReminders();uni.showToast({title:'已允许',icon:'success'}) }
  catch { uni.showToast({title:'未开启通知',icon:'none'}) }
}
function addChecklistGroup(payload,done) { done(saveChecklist(payload)) }
function addItem(text) { addChecklistItem(text) }
function addTask(listId, text) { addTaskToList(listId, text) }
function toggleTask(listId, id) { toggleChecklistItem(id, listId) }
function editTask(listId,id,text) { editChecklistItem(listId,id,text) }
function removeTask(listId,id) { deleteChecklistItem(listId,id) }
function removeChecklist(id) { deleteChecklist(id) }
function addEvent(event,done) { done(addManualEvent(event)) }
function saveSemester(value,done) { if (upsertSemester(value)) done(); else uni.showToast({title:'学期时间冲突或信息无效',icon:'none'}) }
function removeSemester(id) { deleteSemester(id) }
function selectSemester(id) { setPreference('selectedSemesterId',id) }
function removeEvent(id) { deleteManualEvent(id) }

function exportData() {
  const content = JSON.stringify(createExportSnapshot(), null, 2)
  showGlassActionSheet({ itemList: ['复制 JSON', '保存文件'], success: ({ tapIndex }) => {
    if (tapIndex === 0) uni.setClipboardData({ data: content, success: () => uni.showToast({ title: '已复制', icon: 'success' }) })
    else saveBackupFile(content)
  } })
}
function saveBackupFile(content) {
  if (nativeShell) return sendNative('export', content)
  // #ifdef APP-HARMONY
  return harmonyCommand('write',content).then(result=>{
    if(result)uni.showToast({title:'已保存',icon:'success'})
  }).catch(()=>uni.showToast({title:'保存失败',icon:'none'}))
  // #endif
  // #ifdef H5
  const link = document.createElement('a')
  link.download = '翱翔助手.json'
  link.href = URL.createObjectURL(new Blob([content], {type: 'application/json'}))
  link.click()
  setTimeout(() => URL.revokeObjectURL(link.href), 1000)
  return
  // #endif
  try {
    const d=new Date(); const fileName = `翱翔备份_${d.getFullYear()}-${String(d.getMonth()+1).padStart(2,'0')}-${String(d.getDate()).padStart(2,'0')}.json`
    const save = (directory) => directory.getFile(fileName, { create: true }, entry => entry.createWriter(writer => {
      writer.onwrite = () => uni.showToast({ title: '已保存', icon: 'success' })
      writer.onerror = () => uni.showToast({ title: '保存失败', icon: 'none' })
      writer.write(content)
    }, () => uni.showToast({ title: '保存失败', icon: 'none' })), () => uni.showToast({ title: '保存失败', icon: 'none' }))
    plus.io.resolveLocalFileSystemURL('_downloads/', save, () => plus.io.resolveLocalFileSystemURL('_doc/', save))
  } catch (_) { uni.setClipboardData({ data: content, success: () => uni.showToast({ title: '已复制', icon: 'success' }) }) }
}
function scanImport() {
  if (nativeShell) return sendNative('scan')
  uni.scanCode({ onlyFromCamera: false, scanType: ['qrCode'], success: result => importData(result.result) })
}
function checkForUpdates() {
  if (nativeShell) return sendNative('updates')
  uni.request({ url:'https://api.github.com/repos/Lorcas-Zephyr/aoxiang-assistant/releases/latest', header:{'Accept':'application/vnd.github+json'}, timeout:8000, success: response => {
    const release=response.data
    if(response.statusCode!==200||!release?.tag_name){uni.showToast({title:'检查失败',icon:'none'});return}
    const latest=String(release.tag_name).replace(/^v/i,'')
    const current='3.0.1'
    const latestParts=latest.split('.').map(Number), currentParts=current.split('.').map(Number); let greater=false; for(let i=0;i<Math.max(latestParts.length,currentParts.length);i++){const a=latestParts[i]||0,b=currentParts[i]||0;if(a!==b){greater=a>b;break}}
    if(greater)showGlassModal({title:`发现新版本 ${release.tag_name}`,content:String(release.body||'').slice(0,800),success:r=>{if(r.confirm){openLink(release.html_url)}}})
    else uni.showToast({title:'已是最新版本',icon:'success'})
  }, fail:()=>uni.showToast({title:'检查失败',icon:'none'}) })
}
function importData(text, done) {
  try {
    const parsed = parseBackupText(text)
    importSnapshot(parsed)
    done?.()
    uni.showToast({ title: '导入完成', icon: 'success' })
  } catch (error) {
    showGlassModal({ title: '导入失败', content: error.message || 'JSON 格式无效', showCancel: false })
  }
}
function chooseInterval(target) {
  showGlassActionSheet({
    title:'自动同步间隔',
    itemList: syncIntervalOptions.map(option => option.label),
    success: ({ tapIndex }) => applySyncIntervalSelection(target, tapIndex, setPreference),
  })
}
function logout(switching = false) {
  showGlassModal({ title: switching ? '切换账号？' : '退出登录？', content: '清除本机校园数据', success: async ({confirm}) => {
    if (!confirm) return
    if (nativeShell) return sendNative(switching ? 'switch' : 'logout')
    cancelSync()
    // #ifdef APP-HARMONY
    try { await harmonyCommand('clear') } catch {
      uni.showToast({title:'校园登录未清除',icon:'none'})
      return
    }
    // #endif
    // #ifdef APP-PLUS
    plus.navigator.removeAllCookie()
    // #endif
    clearAccount()
    if (switching) editAccount()
  } })
}
function editAccount() {
  if (nativeShell) return state.profile.signedIn ? logout(true) : sendNative('login')
  if(state.profile.signedIn)return logout(true)
  showGlassModal({
    title: '校园账号', editable: true, placeholderText: '学号',
    value: state.profile.studentId || '', confirmText: '登录',
    success: ({ confirm, content }) => {
      if (!confirm) return
      const studentId = String(content || '').trim()
      if (studentId) syncData(null, studentId)
    },
  })
}
let queueRevision = 0
async function syncData(target, studentId = '') {
  if (nativeShell) return sendNative('sync', target || 'all')
  if (automaticQueueRunning || hasActivePortalCollection()) return
  const revision = ++queueRevision
  const academic = state.profile.name ? ['grades', 'schedule'] : ['schedule', 'grades']
  const targets = target ? [target] : [...academic, 'electricity', 'networkFee', 'bus']
  let completed = 0
  let failure = ''
  for (const id of targets) {
    if (revision !== queueRevision) return
    if (!foreground) break
    try { await collect(id, false, studentId); completed++ }
    catch (error) {
      failure = error.message
      if (/锁定|取消|关闭|不支持|认证|超时/.test(failure)) break
    }
  }
  if (revision !== queueRevision) return
  const success = completed === targets.length
  const name=({grades:'成绩',schedule:'课表',electricity:'电费',networkFee:'网费',bus:'校车'})[target]
  uni.showToast({title:success?(name?`${name}更新成功`:'同步完成'):completed?`已更新 ${completed} 项`:failure||'同步失败',icon:success?'success':'none'})
}
function collect(target, automatic, studentId = '') {
  const revision = queueRevision
  if (target === 'electricity' && new Date().getHours() === 0) return Promise.reject(new Error('电费结算中'))
  syncStatus.value=`正在更新${({grades:'成绩',schedule:'课表',electricity:'电费',networkFee:'网费',bus:'校车'})[target]||'数据'}`
  return new Promise((resolve,reject)=>{
    startPortalCollection({
      target,state,automatic,studentId,onStatus:value=>{syncStatus.value=value==='正在同步'?`正在更新${({grades:'成绩',schedule:'课表',electricity:'电费',networkFee:'网费',bus:'校车'})[target]||'数据'}`:value},
      onResult:(error,result)=>error?reject(error):resolve(result),
    })
  }).then(result=>{
    if (revision !== queueRevision || result?.target !== target) throw new Error('已取消')
    applySyncResult(result)
    if (studentId) state.profile.studentId = studentId
    state.profile.signedIn = true
    state.sync[target]=Date.now()
    delete state.sync[`${target}RetryAt`]
    persistState()
  }).finally(() => {
    syncStatus.value = ''
    // #ifdef APP-HARMONY
    finishSync()
    // #endif
  })
}
function applySyncResult(result) {
  if (!result) return
  const { target } = result
  const now = new Date().toISOString()
  if (target === 'grades') {
    const changed = applyTranscript(state, result)
    if (changed.length) notify('成绩更新', `${changed.slice(0, 2).join('、')}${changed.length > 2 ? '等' : ''} · ${changed.length} 门`)
  } else if (target === 'schedule') {
    const changed = applySchedule(state, result)
    if (changed.length) notify('课表更新', `${changed.slice(0, 2).join('、')}${changed.length > 2 ? '等' : ''} · ${changed.length} 门`)
  } else if (target === 'electricity') {
    const previous = Number(state.electricity.balance)
    state.electricity = { balance: result.balance, updatedAt: now }
    if (state.preferences.electricityNotices && Number.isFinite(previous) && previous >= state.preferences.electricityThreshold && result.balance < state.preferences.electricityThreshold) {
      notify('电量不足', `剩余 ${result.balance} 度`)
    }
  } else if (target === 'networkFee') {
    state.networkFee = { balance: result.balance, updatedAt: now }
  } else if (target === 'bus') {
    const oldStatuses = new Map((state.bus.reservations || []).map((row) => [reservationKey(row), reservationStatus(row)]))
    const incoming = result.bus || {}
    state.bus = {
      ...state.bus,
      no: incoming.no || state.bus.no,
      routes: incoming.routesComplete ? incoming.routes : state.bus.routes,
      reservations: incoming.reservationsComplete ? incoming.reservations : state.bus.reservations,
      trips: incoming.tripsComplete ? incoming.trips : state.bus.trips,
      updatedAt: now,
    }
    if (state.preferences.busNotices && state.preferences.busStatusReminder && incoming.reservationsComplete) {
      for (const row of state.bus.reservations) {
        const previous = oldStatuses.get(reservationKey(row))
        const current = reservationStatus(row)
        if (previous && previous !== current) notify('校车预约更新', current || '预约状态已更新')
      }
    }
  }
  state.importedAt = now
}
function notify(title, content) {
  const fallback = () => uni.showToast({ title:content,icon:'none' })
  // #ifdef APP-HARMONY
  return harmonyCommand('notify',JSON.stringify({title,content,id:Date.now()%1000000000,at:0})).catch(fallback)
  // #endif
  // #ifdef APP-PLUS
  try { plus.push.createMessage(content,'',{title,cover:false,sound:'system'});return } catch {}
  // #endif
  fallback()
}
function intervalMs(target) {
  const p = state.preferences
  const prefix = target === 'grades' ? 'grade' : target
  const unit = p[`${prefix}IntervalUnit`] || '分钟'
  const amount = Math.max(1, Number(p[`${prefix}IntervalValue`]) || 10)
  return amount * (unit === '天' ? 86400000 : unit === '小时' ? 3600000 : 60000)
}
async function runDueSyncs() {
  if (automaticQueueRunning || hasActivePortalCollection() || !state.profile.signedIn || !foreground) return
  const enabled = [
    ['grades', state.preferences.autoGrade], ['schedule', state.preferences.autoSchedule],
    ['electricity', state.preferences.autoElectricity], ['networkFee', state.preferences.autoNetworkFee],
    ['bus', state.preferences.autoBus],
  ].filter(([, value]) => value).map(([id]) => id)
  const due = enabled.filter((id) => {
    const retryAt = Number(state.sync[`${id}RetryAt`] || 0)
    if (retryAt && Date.now() - retryAt < 5 * 60 * 1000) return false
    return Date.now() - Number(state.sync[id] || 0) >= intervalMs(id)
  })
  if (!due.length) return
  automaticQueueRunning = true
  try {
    const revision=queueRevision
    for (const target of due) {
      if (revision!==queueRevision || hasActivePortalCollection() || !state.profile.signedIn || !foreground) break
      try { await collect(target,true) }
      catch (error) {
        if (revision!==queueRevision || !foreground) break
        state.sync[`${target}RetryAt`]=Date.now()
        persistState()
        if (/认证|锁定|取消|不支持/.test(error.message)) break
      }
    }
  } finally { automaticQueueRunning=false }
}
let remindersQueue=Promise.resolve()
function checkReminders(){
  if(nativeShell)return
  let command=null
  // #ifdef APP-HARMONY
  command=harmonyCommand
  // #endif
  remindersQueue=remindersQueue.then(()=>{
    const now=Date.now()
    return reconcileReminders(pendingReminders(state,now),now,uni,command,notify)
  }).catch(error=>console.warn('提醒更新失败',error))
}
watch(()=>[state.checklists,state.bus.reservations,state.preferences.mattersEnabled,state.preferences.busNotices,state.preferences.busDepartureReminder],checkReminders,{deep:true})
onUnmounted(()=>{clearInterval(foregroundTimer);cancelPortalCollection()})
</script>

<style scoped>
.app-frame{position:relative;z-index:0;display:flex;flex-direction:column;width:100%;height:100vh;height:100dvh;overflow:hidden;padding-top:var(--status-bar-height,env(safe-area-inset-top));background:linear-gradient(155deg,#f5f9ff,#e1ebff 53%,#eff8fc)}
.ambient{position:absolute;z-index:-1;pointer-events:none;border-radius:50%;width:1050rpx;height:1050rpx}
.ambient-blue{top:-340rpx;right:-420rpx;background:radial-gradient(circle,#b2ceff,transparent 69%)}.ambient-mint{left:-595rpx;bottom:-95rpx;background:radial-gradient(circle,#a6ede3,transparent 67%)}
.theme-dark{background:linear-gradient(154deg,#0d1729,#18253b 60%,#101b2b)}.theme-dark .ambient{opacity:.17}
.sync-status{position:absolute;z-index:10;top:calc(var(--status-bar-height,0px) + 22rpx);left:50%;transform:translateX(-50%);padding:16rpx 26rpx;border-radius:44rpx;color:var(--link);background:var(--glass);backdrop-filter:blur(24px);font-size:24rpx;box-shadow:var(--shadow);white-space:nowrap}
.page-scroll{position:relative;z-index:1;flex:1;height:0;width:100%;min-width:0;box-sizing:border-box;padding:26rpx 28rpx 0}
.scroll-tail{height:calc(176rpx + env(safe-area-inset-bottom))}
.bottom-shell{position:absolute;bottom:0;left:0;right:0;z-index:5;padding:14rpx 20rpx env(safe-area-inset-bottom);pointer-events:none}
.bottom-nav{pointer-events:auto;display:flex;align-items:center;min-height:122rpx;padding:7rpx;border:1px solid var(--rim);border-radius:56rpx;background:var(--glass);backdrop-filter:blur(26px) saturate(170%);-webkit-backdrop-filter:blur(26px) saturate(170%);box-shadow:var(--shadow),0 0 20rpx rgba(38,58,107,.08)}
.nav-item{flex:1;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:4rpx;min-width:0;height:103rpx;border-radius:46rpx;color:var(--muted);transition:background .18s}
.nav-item.selected{color:var(--link);background:var(--tint);box-shadow:inset 0 1px 1px var(--rim)}
.nav-icon-wrap{position:relative;display:flex;align-items:center;justify-content:center;transform:translateY(2rpx);font-size:42rpx}.nav-label{font-size:22rpx;font-weight:600;white-space:nowrap}.nav-dot{position:absolute;top:-2rpx;right:-8rpx;width:13rpx;height:13rpx;border:2rpx solid var(--rim);border-radius:50%;background:#ff7969}
</style>
