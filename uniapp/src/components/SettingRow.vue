<template><view class="setting-row"><view class="setting-icon" :class="tone"><LineIcon v-if="icon==='power'" name="power"/><text v-else>{{ icon }}</text></view><text class="setting-title">{{ title }}</text><slot /></view></template>
<script setup>import LineIcon from './LineIcon.vue'; defineProps({ title:String, icon:String, tone:String })</script>
<style scoped>

.setting-row{display:flex;align-items:center;gap:12rpx;min-height:98rpx;padding:0 24rpx;border-bottom:1rpx solid rgba(130,150,180,.12)}
.setting-row:last-child{border-bottom:0}
.setting-icon{flex-shrink:0;width:52rpx;height:52rpx;display:flex;align-items:center;justify-content:center;border-radius:14rpx;font-size:25rpx;font-weight:750}
.setting-title{flex:1;min-width:0;color:var(--ink);font-size:27rpx;font-weight:650}
.mint{color:#45ae92;background:#e4f7f0}
.blue{color:var(--accent,#5c81e9);background:var(--tint)}
.violet{color:#8873d8;background:#f1edff}
.peach{color:#df946d;background:#fff2e7}

</style>
