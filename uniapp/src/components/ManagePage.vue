<template>
  <view class="page-stack">
    <PageHeading title="管理" />
    <view class="segmented"><text :class="{active:panel==='schedule'}" @tap="panel='schedule'">学期与课程</text><text :class="{active:panel==='data'}" @tap="panel='data'">数据</text></view>

    <template v-if="panel==='schedule'">
      <GlassCard>
        <view class="section-head"><text class="section-title">学期</text><view class="row-actions"><view v-if="semester" class="minor-action" @tap="editSemester">编辑</view><view class="add-button small" @tap="newSemester">＋</view></view></view>
        <GlassSelect v-if="state.semesters.length" :options="semesterNames" :value="semesterIndex" placeholder="选择学期" title="学期" @change="chooseSemester"/>
        <view v-else class="empty">暂无学期</view>
        <view v-if="semesterForm" class="form">
          <view class="field"><text class="field-label">学期名称</text><input v-model="semesterDraft.name" placeholder="例：2026-2027 学年第一学期" /></view>
          <view class="field"><text class="field-label">学期开始日期</text><picker mode="date" :value="semesterDraft.startDate" @change="semesterDraft.startDate=$event.detail.value"><view class="select-value">{{ semesterDraft.startDate || '选择日期' }}　⌄</view></picker></view>
          <view class="input-pair">
            <view class="field"><text class="field-label">学期周数</text><input v-model="semesterDraft.weekCount" type="number" placeholder="17"/></view>
            <view class="field"><text class="field-label">每日课节数</text><input v-model="semesterDraft.sectionCount" type="number" placeholder="13"/></view>
          </view>
          <view class="control" @tap="showTimes=!showTimes">节次时间　{{showTimes?'收起':'编辑'}}</view>
          <template v-if="showTimes"><view v-for="n in Math.min(24, +semesterDraft.sectionCount || 0)" :key="n" class="time-row">
            <text class="muted section-number">第 {{n}} 节</text>
            <view class="field"><text class="field-label">开始时间</text><picker mode="time" :value="semesterDraft.sectionTimes[n-1]?.start" @change="semesterDraft.sectionTimes[n-1].start=$event.detail.value"><view class="select-value">{{semesterDraft.sectionTimes[n-1]?.start || '选择时间'}}</view></picker></view>
            <view class="field"><text class="field-label">结束时间</text><picker mode="time" :value="semesterDraft.sectionTimes[n-1]?.end" @change="semesterDraft.sectionTimes[n-1].end=$event.detail.value"><view class="select-value">{{semesterDraft.sectionTimes[n-1]?.end || '选择时间'}}</view></picker></view>
          </view></template>
          <view class="form-actions"><view class="primary" @tap="saveSemester">保存</view><view class="secondary" @tap="semesterForm=false">取消</view><view v-if="semesterDraft.id" class="danger" @tap="confirmDeleteSemester">删除</view></view>
        </view>
      </GlassCard>

      <view class="section-head course-section-head"><text class="section-title">课程　{{ courses.length }}</text></view>
      <CourseCard v-for="course in courses" :key="course.id" :course="course" />
      <GlassCard v-if="!courses.length"><view class="empty">暂无课程</view></GlassCard>
    </template>

    <template v-else>
      <GlassCard accent><view class="manage-hero"><text class="hero-number">{{ totalCount }}</text><text class="hero-caption">{{counts.map(c=>c.title).join('　')}}</text></view></GlassCard>
      <view class="summary-grid"><GlassCard v-for="item in counts" :key="item.title"><view class="count-card"><text class="count-number">{{ item.value }}</text><text class="count-label">{{ item.title }}</text></view></GlassCard></view>
      <GlassCard>
        <view class="action-row" @tap="$emit('export')"><view class="action-icon export">↗</view><text class="action-title">导出备份</text><text class="chevron">›</text></view>
        <view class="action-row" @tap="showImport=!showImport"><view class="action-icon import">＋</view><text class="action-title">导入备份</text><text class="chevron">›</text></view>
        <view v-if="showImport" class="import-panel">
          <view class="import-actions"><view class="minor-action" @tap="chooseFile">选择文件</view><view class="minor-action" @tap="$emit('scan')">扫描二维码</view></view>
          <textarea v-model="jsonText" class="json-input" placeholder="粘贴备份 JSON" :maxlength="-1" />
          <view class="form-actions"><view class="primary" @tap="submitImport">导入</view></view>
        </view>
      </GlassCard>
    </template>
  </view>
</template>
<script setup>
import { showGlassModal, showGlassActionSheet } from '../services/dialogs.js'
import { harmonyCommand } from '../services/platform.js'
import { defaultTimes } from '../services/scheduleMath.js'
import { nativeShell, sendNative } from '../services/androidShell.js'
import { computed, reactive, ref } from 'vue'
import GlassCard from './GlassCard.vue'
import PageHeading from './PageHeading.vue'
import CourseCard from './CourseCard.vue'
import GlassSelect from './GlassSelect.vue'
const props=defineProps({state:{type:Object,required:true}})
const emit=defineEmits(['export','import','scan','semester-save','semester-delete','semester-select'])
const showTimes=ref(false)
const panel=ref('schedule'),showImport=ref(false),jsonText=ref(''),semesterForm=ref(false)
const semesterDraft=reactive({id:'',name:'',startDate:'',weekCount:17,sectionCount:13})
const semesters=computed(()=>props.state.semesters||[])
const semesterIndex=computed(()=>Math.max(0,semesters.value.findIndex(x=>x.id===props.state.preferences.selectedSemesterId)))
const semesterNames=computed(()=>semesters.value.map(x=>x.name||'学期'))
const selectedSemester=computed(()=>semesters.value[semesterIndex.value]||null)
const semester=computed(()=>selectedSemester.value)
const courses=computed(()=>props.state.courses.filter(x=>!semester.value||!x.semesterId||x.semesterId===semester.value.id).slice().sort((a,b)=>Number(a.startSection||a.timeSlots?.[0]?.classSections?.[0]||0)-Number(b.startSection||b.timeSlots?.[0]?.classSections?.[0]||0)))
const counts=computed(()=>[{title:'课程',value:props.state.courses.length},{title:'成绩',value:props.state.grades.length},{title:'考试',value:props.state.exams.length},{title:'待办',value:props.state.checklists.reduce((n,x)=>n+(x.items||[]).filter(i=>!i.done).length,0)}].filter(x=>x.title!=='待办'||props.state.preferences.mattersEnabled))
const totalCount=computed(()=>counts.value.reduce((n,x)=>n+Number(x.value),0))
function chooseSemester(e){semesterForm.value=false;emit('semester-select',semesters.value[Number(e.detail.value)]?.id||'')}
function clearDraft(target,source){Object.keys(target).forEach(k=>delete target[k]);Object.assign(target,source)}
function todayKey(){const d=new Date();return `${d.getFullYear()}-${String(d.getMonth()+1).padStart(2,'0')}-${String(d.getDate()).padStart(2,'0')}`}
function times(row={}){showTimes.value=false;return Array.from({length:24},(_,i)=>({... (row.sectionTimes?.[i]||defaultTimes[i]||{})}))}
function newSemester(){clearDraft(semesterDraft,{id:'',name:'',startDate:todayKey(),weekCount:17,sectionCount:13,sectionTimes:times()});semesterForm.value=true}
function editSemester(){if(!semester.value)return;clearDraft(semesterDraft,{...semester.value,sectionTimes:times(semester.value)});semesterForm.value=true}
function saveSemester(){emit('semester-save',{...semesterDraft,weekCount:Number(semesterDraft.weekCount),sectionCount:Number(semesterDraft.sectionCount)},()=>{semesterForm.value=false})}
function confirmDeleteSemester(){showGlassModal({title:'删除学期',content:'',success:r=>{if(r.confirm){emit('semester-delete',semesterDraft.id);semesterForm.value=false}}})}
function submitImport(){emit('import',jsonText.value,()=>{jsonText.value='';showImport.value=false})}
function chooseFile(){
  if(nativeShell) return sendNative('import')
  // #ifdef APP-HARMONY
  return harmonyCommand('read').then(text=>{if(text)emit('import',text)}).catch(()=>uni.showToast({title:'读取失败',icon:'none'}))
  // #endif
  if (typeof plus !== 'undefined' && plus.io) { browseBackupDirectory('_downloads/'); return }
  if(typeof uni.chooseFile==='function'){
    uni.chooseFile({count:1,extension:['.json','.txt'],success:({tempFiles=[],tempFilePaths=[]})=>{const file=tempFiles[0]||{};const path=tempFilePaths[0]||file.path||file.tempFilePath;if(typeof file.text==='function')file.text().then(value=>emit('import',value));else if(path)readText(path)}})
    return
  }
  uni.showToast({title:'无法选择文件',icon:'none'})
}
function browseBackupDirectory(url){
  try {
    plus.io.resolveLocalFileSystemURL(url, directory => {
      directory.createReader().readEntries(entries => {
        const files=entries.filter(entry=>entry.isFile&&/\.(json|txt)$/i.test(entry.name))
        if(!files.length){if(url==='_downloads/')browseBackupDirectory('_doc/');else uni.showToast({title:'没有备份文件',icon:'none'});return}
        showGlassActionSheet({itemList:files.map(file=>file.name),success:({tapIndex})=>files[tapIndex].file(file=>{const reader=new plus.io.FileReader();reader.onloadend=()=>emit('import',reader.result);reader.readAsText(file,'utf-8')})})
      },()=>uni.showToast({title:'读取失败',icon:'none'}))
    },()=>{if(url==='_downloads/')browseBackupDirectory('_doc/');else uni.showToast({title:'读取失败',icon:'none'})})
  } catch (_) { uni.showToast({title:'读取失败',icon:'none'}) }
}
function readText(path){
  if(typeof uni.getFileSystemManager==='function'){try{uni.getFileSystemManager().readFile({filePath:path,encoding:'utf8',success:r=>emit('import',r.data),fail:()=>readWithPlus(path)});return}catch(_){}}
  readWithPlus(path)
}
function readWithPlus(path){try{plus.io.resolveLocalFileSystemURL(path,entry=>entry.file(file=>{const reader=new plus.io.FileReader();reader.onloadend=()=>emit('import',reader.result);reader.readAsText(file,'utf-8')},()=>uni.showToast({title:'读取失败',icon:'none'})),()=>uni.showToast({title:'读取失败',icon:'none'}))}catch(_){uni.showToast({title:'读取失败',icon:'none'})}}
</script>
<style scoped>

.color{width:62rpx;height:48rpx;text-align:center;border-radius:20rpx;color:white;line-height:48rpx}


.page-stack{display:flex;flex-direction:column;gap:18rpx}
.section-head{display:flex;align-items:center;justify-content:space-between;padding:15rpx 18rpx 9rpx}
.section-title{color:var(--ink);font-size:30rpx;font-weight:740}
.row-actions{display:flex;align-items:center;gap:10rpx}
.minor-action{padding:9rpx 15rpx;border-radius:15rpx;color:var(--link);background:var(--tint);font-size:23rpx}
.add-button{display:flex;align-items:center;justify-content:center;border-radius:16rpx;background:linear-gradient(140deg,#7193f5,#657be9);color:white;font-weight:700}
.add-button.small{width:66rpx;height:62rpx;font-size:31rpx}
.select-value{margin:5rpx 18rpx 13rpx;padding:14rpx 15rpx;border-radius:15rpx;background:var(--soft);color:var(--ink);font-size:24rpx}
.empty{padding:20rpx;text-align:center;color:var(--muted)}
.form{display:flex;flex-direction:column;gap:18rpx;padding:6rpx 20rpx 18rpx}
.field{display:flex;flex:1;min-width:0;flex-direction:column;gap:7rpx}.field-label{padding-left:3rpx;color:var(--muted);font-size:22rpx;font-weight:600}.time-row{display:flex;align-items:flex-end;gap:8rpx}.section-number{width:90rpx;padding-bottom:21rpx;font-size:22rpx}.course-section-head{padding-top:7rpx}
.form input{height:77rpx;padding:0 15rpx;border-radius:15rpx;background:var(--soft);color:var(--ink);font-size:27rpx}
.input-pair{display:flex;gap:10rpx}
.input-pair>*{flex:1;min-width:0}
.input-pair picker{display:flex;align-items:center}
.input-pair .select-value{flex:1;margin:0;height:77rpx;box-sizing:border-box}
.form-actions{display:flex;align-items:center;gap:10rpx;margin-top:3rpx}
.primary,.secondary,.danger{padding:12rpx 19rpx;border-radius:17rpx;font-size:24rpx}
.primary{color:#fff;background:linear-gradient(130deg,#7193f5,#657be9)}
.secondary{color:var(--muted);background:var(--soft)}
.danger{color:#d57e7e;background:#fff0ee}
.slot-editor{display:flex;flex-direction:column;gap:13rpx;padding:18rpx;border:1rpx solid rgba(130,150,180,.16);border-radius:17rpx;background:var(--soft)}
.slot-heading{display:flex;align-items:center;justify-content:space-between;padding:2rpx 3rpx 7rpx;color:var(--muted);font-size:23rpx}
.delete-slot{color:#d48383;font-size:25rpx}
.add-slot{text-align:center}
.manage-hero{display:flex;align-items:baseline;gap:12rpx;padding:27rpx;color:white;border-radius:24rpx;background:linear-gradient(125deg,#3b558a,#647bd6 58%,#52a99b)}
.hero-number{font-size:39rpx;font-weight:800}
.hero-caption{font-size:23rpx;opacity:.8}
.summary-grid{display:grid;grid-template-columns:1fr 1fr;gap:12rpx}
.count-card{display:flex;flex-direction:column;padding:19rpx}
.count-number{color:var(--ink);font-size:29rpx;font-weight:800}
.count-label{margin-top:5rpx;color:var(--muted);font-size:23rpx}
.action-row{display:flex;align-items:center;gap:12rpx;min-height:98rpx;padding:0 24rpx;border-bottom:1rpx solid rgba(130,150,180,.13)}
.action-row:last-of-type{border:0}
.action-icon{width:52rpx;height:52rpx;display:flex;align-items:center;justify-content:center;border-radius:14rpx;font-size:30rpx}
.export{color:#5c83e9;background:var(--tint)}
.import{color:#42b194;background:#e4f7ef}
.action-title{flex:1;color:var(--ink);font-size:27rpx;font-weight:680}
.import-panel{padding:0 17rpx 17rpx}
.import-actions{display:flex;gap:9rpx;margin:5rpx 0 12rpx}
.json-input{width:100%;height:190rpx;box-sizing:border-box;padding:14rpx;border:1rpx solid rgba(130,150,180,.2);border-radius:16rpx;background:var(--soft);font-size:24rpx;line-height:1.5}

</style>
