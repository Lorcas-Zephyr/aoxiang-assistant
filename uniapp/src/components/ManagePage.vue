<template>
  <view class="page-stack">
    <PageHeading title="管理" />
    <view class="segmented"><text :class="{active:panel==='schedule'}" @tap="panel='schedule'">学期与课程</text><text :class="{active:panel==='data'}" @tap="panel='data'">数据</text></view>

    <template v-if="panel==='schedule'">
      <GlassCard>
        <view class="section-head"><text class="section-title">学期</text></view>
        <GlassSelect v-if="state.semesters.length" :options="semesterNames" :value="semesterIndex" placeholder="选择学期" title="学期" @change="chooseSemester"/>
        <view v-else class="empty">暂无学期</view>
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
import { showGlassActionSheet } from '../services/dialogs.js'
import { harmonyCommand } from '../services/platform.js'
import { nativeShell, sendNative } from '../services/androidShell.js'
import { computed, ref } from 'vue'
import GlassCard from './GlassCard.vue'
import PageHeading from './PageHeading.vue'
import CourseCard from './CourseCard.vue'
import GlassSelect from './GlassSelect.vue'
const props=defineProps({state:{type:Object,required:true}})
const emit=defineEmits(['export','import','scan','semester-select'])
const panel=ref('schedule'),showImport=ref(false),jsonText=ref('')
const semesters=computed(()=>props.state.semesters||[])
const semesterIndex=computed(()=>Math.max(0,semesters.value.findIndex(x=>x.id===props.state.preferences.selectedSemesterId)))
const semesterNames=computed(()=>semesters.value.map(x=>x.name||'学期'))
const selectedSemester=computed(()=>semesters.value[semesterIndex.value]||null)
const semester=computed(()=>selectedSemester.value)
const courses=computed(()=>props.state.courses.filter(x=>!semester.value||!x.semesterId||x.semesterId===semester.value.id).slice().sort((a,b)=>Number(a.startSection||a.timeSlots?.[0]?.classSections?.[0]||0)-Number(b.startSection||b.timeSlots?.[0]?.classSections?.[0]||0)))
const counts=computed(()=>[{title:'课程',value:props.state.courses.length},{title:'成绩',value:props.state.grades.length},{title:'考试',value:props.state.exams.length},{title:'待办',value:props.state.checklists.reduce((n,x)=>n+(x.items||[]).filter(i=>!i.done).length,0)}].filter(x=>x.title!=='待办'||props.state.preferences.mattersEnabled))
const totalCount=computed(()=>counts.value.reduce((n,x)=>n+Number(x.value),0))
function chooseSemester(e){emit('semester-select',semesters.value[Number(e.detail.value)]?.id||'')}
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

.page-stack{display:flex;flex-direction:column;gap:18rpx}
.section-head{display:flex;align-items:center;justify-content:space-between;padding:15rpx 18rpx 9rpx}
.section-title{color:var(--ink);font-size:30rpx;font-weight:740}
.minor-action{padding:9rpx 15rpx;border-radius:15rpx;color:var(--link);background:var(--tint);font-size:23rpx}
.empty{padding:20rpx;text-align:center;color:var(--muted)}
.course-section-head{padding-top:7rpx}
.form-actions{display:flex;align-items:center;gap:10rpx;margin-top:3rpx}
.primary{padding:12rpx 19rpx;border-radius:17rpx;color:#fff;background:linear-gradient(130deg,#7193f5,#657be9);font-size:24rpx}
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
