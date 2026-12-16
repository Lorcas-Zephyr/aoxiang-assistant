<template>
  <view class="page-heading">
    <view class="heading-copy">
      <text class="title">{{ title }}</text>
      <text v-if="subtitle" class="subtitle">{{ subtitle }}</text>
    </view>
    <slot />
  </view>
</template>

<script setup>
defineProps({
  title: { type: String, required: true },
  subtitle: { type: String, default: '' },
})
</script>

<style scoped>
.page-heading { display: flex; align-items: center; justify-content: space-between; gap: 20rpx; padding: 10rpx 4rpx 8rpx; }
.heading-copy { display: flex; flex-direction: column; gap: 7rpx; }
.title { color: var(--ink); font-size: 52rpx; line-height: 1.14; font-weight: 800; letter-spacing: -1rpx; }
.subtitle { color: var(--muted); font-size: 25rpx; }
</style>
