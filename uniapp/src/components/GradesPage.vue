<template>
  <view class="page-stack">
    <PageHeading title="成绩"><view class="glass-pill" @tap="$emit('sync','grades')">更新　↻</view></PageHeading>
    <input v-model="search" class="grade-search" placeholder="搜索课程"/>
    <GlassCard accent><view class="grade-hero"><view class="halo halo-one"></view><view class="halo halo-two"></view><view class="grade-hero-copy"><text class="hero-caption">累计平均绩点</text><text class="gpa">{{ stats.gpa }}</text></view><view class="gpa-ring"><text>GPA</text><text class="ring-star">✦</text></view></view></GlassCard>
    <view class="stat-row"><GlassCard><view class="stat-box"><text class="stat-kicker">加权平均</text><text class="stat-value">{{ stats.weighted }}</text></view></GlassCard><GlassCard><view class="stat-box"><text class="stat-kicker">已修学分</text><text class="stat-value">{{ stats.credits }}</text></view></GlassCard></view>
    <view class="section-line"><text class="section-title">课程成绩</text><text class="section-note">{{ filteredGrades.length }} 门</text></view>
    <view class="grade-tools"><view class="sort-tabs"><text :class="{active:sortMode==='date'}" @tap="sortMode='date'">出分时间</text><text :class="{active:sortMode==='name'}" @tap="sortMode='name'">课程</text><text :class="{active:sortMode==='score'}" @tap="sortMode='score'">成绩</text><text :class="{active:sortMode==='credit'}" @tap="sortMode='credit'">学分</text></view></view>
    <GlassCard v-if="filteredGrades.length"><view class="grade-list"><view v-for="(grade, index) in filteredGrades" :key="grade.courseId || grade.id || `${grade.course}-${index}`" class="grade-row" @tap="showGrade(grade)"><view class="grade-symbol" :class="symbolClass(index)">{{ grade.course?.slice(0,1) || '课' }}</view><view class="grade-copy"><text class="grade-name">{{ grade.course || grade.name || '课程' }}</text><text class="grade-meta">{{ grade.category || '课程' }}　·　{{ Number(grade.credits || 0).toFixed(1) }} 学分{{ listRank(grade) ? `　·　${listRank(grade)}` : '' }}</text><text v-if="grade.detail" class="grade-detail">{{ stripHtml(grade.detail) }}</text></view><view class="grade-score"><text>{{ formatCoursePoint(grade.point) }}</text><text class="score-label">{{ grade.score == null ? '成绩' : `得分 ${grade.score}` }}</text></view></view></view></GlassCard>
    <GlassCard v-else><view class="empty-grade"><view class="empty-badge">A</view><text class="empty-title">{{ search ? '未找到课程' : '暂无成绩' }}</text><view v-if="!search" class="import-button" @tap="$emit('sync','grades')">同步成绩</view></view></GlassCard>
  </view>
</template>
<script setup>
import { showGlassModal } from '../services/dialogs.js'
import { formatCoursePoint, gradeRank, gradeStats } from '../services/syncDiff.js'
import { newestGradesFirst } from '../services/gradeTime.js'
import { computed, ref } from 'vue'
import GlassCard from './GlassCard.vue'
import PageHeading from './PageHeading.vue'
const props = defineProps({ state: { type: Object, required: true } })
defineEmits(['open','sync'])
const search=ref('')
const sortMode=ref('date')
const gradeRanks=computed(()=>props.state.gradeRanks||{})
function listRank(row) {
  // #ifdef APP-HARMONY
  return gradeRank(gradeRanks.value, row)
  // #endif
  // #ifndef APP-HARMONY
  return gradeRanks.value[row.courseId]
  // #endif
}
const filteredGrades = computed(() => {
  const query=search.value.trim().toLowerCase()
  const rows=props.state.grades.filter(row=>!query||String(row.course||row.name||'').toLowerCase().includes(query))
  if (sortMode.value === 'score') return rows.sort((a,b) => (Number(b.score)||0) - (Number(a.score)||0))
  if (sortMode.value === 'credit') return rows.sort((a,b) => (Number(b.credits)||0) - (Number(a.credits)||0))
  if (sortMode.value === 'name') return rows.sort((a,b) => String(a.course||'').localeCompare(String(b.course||''),'zh-CN'))
  return newestGradesFirst(rows)
})
function stripHtml(value){return String(value||'').replace(/<[^>]*>/g,' ').replace(/&nbsp;/g,' ').replace(/\s+/g,' ').trim()}
const stats=computed(()=>gradeStats(props.state))
function showGrade(row) {
  const rank=gradeRank(gradeRanks.value, row)
  const content=[`成绩 ${row.score??'—'}　绩点 ${formatCoursePoint(row.point)}　学分 ${row.credits??'—'}`,rank?`教学班排名 ${rank}`:'',stripHtml(row.detail)].filter(Boolean).join('\n')
  showGlassModal({title:row.course,content,showCancel:false})
}
function symbolClass(index) { return `tone-${index % 5}` }
</script>
<style scoped>

.grade-tools{display:flex;flex-direction:column;gap:10rpx}
.grade-search{height:77rpx;padding:0 17rpx;border-radius:18rpx;background:var(--soft);font-size:27rpx}
.sort-tabs{display:flex;gap:8rpx}
.sort-tabs text{padding:8rpx 15rpx;border-radius:14rpx;background:var(--soft);color:var(--muted);font-size:23rpx}
.sort-tabs text.active{color:var(--link);background:var(--tint)}
.grade-detail{margin-top:6rpx;color:var(--muted);font-size:22rpx;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.page-stack { display:flex; flex-direction:column; gap:22rpx; }
.grade-hero { position:relative; min-height:232rpx; display:flex; align-items:center; justify-content:space-between; padding:32rpx; overflow:hidden; border-radius:26rpx; color:#fff; background:linear-gradient(125deg,#263c77,#4769b7 55%,#62a9bb); }
.halo { position:absolute; width:280rpx; height:280rpx; border-radius:50%; border:1rpx solid rgba(255,255,255,.13); }
.halo-one { top:-150rpx; right:-45rpx; box-shadow:0 0 0 35rpx rgba(255,255,255,.04),0 0 0 70rpx rgba(255,255,255,.03); }
.halo-two { bottom:-235rpx; left:45rpx; width:340rpx; height:340rpx; }
.grade-hero-copy { position:relative; z-index:1; display:flex; flex-direction:column; gap:8rpx; }
.hero-caption { font-size:26rpx; opacity:.76; }
.gpa { margin-top:6rpx; font-size:73rpx; line-height:1; font-weight:800; letter-spacing:-2rpx; }
.gpa-ring { position:relative; z-index:1; width:118rpx; height:118rpx; display:flex; flex-direction:column; align-items:center; justify-content:center; gap:8rpx; border-radius:50%; border:1rpx solid rgba(255,255,255,.42); background:rgba(255,255,255,.12); box-shadow:inset 0 0 22rpx rgba(255,255,255,.14); backdrop-filter:blur(12px); font-size:25rpx; letter-spacing:2rpx; }
.ring-star { font-size:29rpx; color:#bff1e3; }

.stat-row { display:grid; grid-template-columns:1fr 1fr; gap:16rpx; }
.stat-box { display:flex; flex-direction:column; gap:8rpx; padding:22rpx; }
.stat-kicker { color:var(--muted); font-size:25rpx; }
.stat-value { color:var(--ink); font-size:39rpx; font-weight:790; }
.section-line { display:flex; justify-content:space-between; align-items:center; padding:0 4rpx; }
.section-title { color:var(--ink); font-size:32rpx; font-weight:750; }
.section-note { color:var(--muted); font-size:25rpx; }
.grade-list { padding:4rpx 20rpx; }
.grade-row { padding:20rpx 0;min-height:128rpx; display:flex; align-items:center; gap:15rpx; border-bottom:1rpx solid rgba(130,150,180,.15); }
.grade-row:last-child { border:0; }
.grade-symbol { width:56rpx; height:56rpx; flex-shrink:0; display:flex; align-items:center; justify-content:center; border-radius:19rpx; font-size:30rpx; font-weight:780; }
.tone-0 { color:#5c7ee5;background:var(--tint); }
.tone-1 { color:#55b29e;background:#e5f7f1; }
.tone-2 { color:#d99458;background:#fff2e4; }
.tone-3 { color:#9372d4;background:#f1ecff; }
.tone-4 { color:#d36d7c;background:#ffedf0; }
.grade-copy { min-width:0; flex:1; display:flex; flex-direction:column; gap:8rpx; }
.grade-name { color:var(--ink); font-size:29rpx; font-weight:700; overflow:hidden; white-space:nowrap; text-overflow:ellipsis; }
.grade-meta { color:var(--muted); font-size:24rpx; }
.grade-score { display:flex; flex:none; flex-direction:column; align-items:flex-end; white-space:nowrap; font-variant-numeric:tabular-nums; gap:6rpx; color:var(--ink); font-size:31rpx; font-weight:790; }
.score-label { color:var(--muted); font-size:23rpx; font-weight:400; }
.empty-grade { display:flex; flex-direction:column; align-items:center; padding:40rpx 34rpx; text-align:center; }
.empty-badge { width:92rpx;height:92rpx;display:flex;align-items:center;justify-content:center;border-radius:29rpx;color:#fff;font-size:42rpx;font-weight:800;background:linear-gradient(140deg,#8da8ff,#6479e9);box-shadow:0 14rpx 30rpx rgba(93,120,225,.22); }
.empty-title { margin-top:20rpx;font-size:32rpx;font-weight:750;color:var(--ink); }
.import-button { margin-top:21rpx;padding:14rpx 29rpx;border-radius:25rpx;background:var(--tint);color:var(--link);font-size:25rpx;font-weight:650; }
.privacy-row { display:flex;align-items:center;gap:12rpx;padding:20rpx;color:#8e9caf;font-size:24rpx; }
.privacy-row text:first-child { width:33rpx;height:33rpx;display:flex;align-items:center;justify-content:center;color:#609b8c;background:#e4f6ef;border-radius:11rpx; }

</style>
