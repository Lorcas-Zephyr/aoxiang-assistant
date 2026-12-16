<template>
  <GlassCard>
    <view class="course-card" @tap="$emit('tap')">
      <view class="course-head"><text class="course-name">{{ course.name || course.course || '课程' }}</text><text class="credit">{{ course.credits ?? '—' }} 学分</text></view>
      <view v-for="(slot,index) in course.timeSlots || []" :key="index" class="slot-line">
        <text class="slot-time">{{ slotLabel(slot) }}</text>
        <text class="slot-place">{{ [slot.location || course.location,slot.teacher || course.teacher].filter(Boolean).join(' · ') }}</text>
      </view>
      <view v-if="!(course.timeSlots || []).length" class="slot-line slot-place">{{ [course.teacher,course.location].filter(Boolean).join(' · ') || '—' }}</view>
    </view>
  </GlassCard>
</template>
<script setup>
import GlassCard from './GlassCard.vue'
import { slotLabel } from '../services/scheduleMath.js'
defineProps({ course:{type:Object,required:true} })
defineEmits(['tap'])
</script>
<style scoped>
.course-card{padding:22rpx 24rpx}.course-head{display:flex;align-items:flex-start;justify-content:space-between;gap:12rpx;margin-bottom:12rpx}.course-name{min-width:0;color:var(--ink);font-size:29rpx;font-weight:720}.credit{flex-shrink:0;color:var(--link);font-size:23rpx;font-weight:650}.slot-line{display:flex;flex-wrap:wrap;gap:4rpx 12rpx;padding:7rpx 0;border-top:1rpx solid var(--line);font-size:23rpx}.slot-time{color:var(--ink);font-weight:620}.slot-place{color:var(--muted)}
</style>
