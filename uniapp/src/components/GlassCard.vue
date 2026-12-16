<template>
  <view class="glass-card" :class="{ 'glass-card--accent': accent }"><slot /></view>
</template>

<script setup>
defineProps({ accent: { type: Boolean, default: false } })
</script>

<style scoped>
.glass-card{position:relative;min-width:0;overflow:hidden;border:1px solid var(--rim);border-radius:38rpx;background:var(--glass);box-shadow:var(--shadow);backdrop-filter:blur(22px) saturate(155%);-webkit-backdrop-filter:blur(22px) saturate(155%)}
.glass-card--accent{box-shadow:var(--shadow),0 14rpx 34rpx var(--tint)}
</style>
