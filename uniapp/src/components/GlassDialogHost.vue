<template>
  <view v-if="dialog.current" class="dialog-mask" @tap.self="finishGlassDialog(false)">
    <view class="dialog-sheet" :class="{ 'action-sheet': dialog.current.kind==='actions' }">
      <view class="grabber"/>
      <text v-if="dialog.current.title" class="dialog-title">{{ dialog.current.title }}</text>
      <text v-if="dialog.current.content" class="dialog-content">{{ dialog.current.content }}</text>
      <input v-if="dialog.current.editable" v-model="dialog.value" class="dialog-input" :placeholder="dialog.current.placeholderText || ''" :password="dialog.current.password" />
      <view v-if="dialog.current.kind==='actions'" class="actions">
        <view v-for="(item,index) in dialog.current.itemList" :key="index" class="action-item" @tap="finishGlassDialog(true,index)">{{ item }}</view>
      </view>
      <view v-else class="dialog-buttons">
        <view v-if="dialog.current.showCancel!==false" class="button secondary" @tap="finishGlassDialog(false)">{{ dialog.current.cancelText || '取消' }}</view>
        <view class="button primary" @tap="finishGlassDialog(true)">{{ dialog.current.confirmText || '确定' }}</view>
      </view>
      <view v-if="dialog.current.kind==='actions'" class="button secondary cancel" @tap="finishGlassDialog(false)">取消</view>
    </view>
  </view>
</template>
<script setup>
import { dialogState, finishGlassDialog } from '../services/dialogs.js'
const dialog=dialogState
</script>
<style scoped>
.dialog-mask{position:fixed;inset:0;z-index:99;display:flex;align-items:flex-end;justify-content:center;padding:24rpx 20rpx calc(24rpx + env(safe-area-inset-bottom));background:rgba(13,25,45,.28);backdrop-filter:blur(9px);-webkit-backdrop-filter:blur(9px)}
.dialog-sheet{width:100%;max-width:720rpx;padding:12rpx 22rpx 22rpx;border:1px solid var(--rim);border-radius:34rpx;background:var(--glass);backdrop-filter:blur(34px) saturate(165%);-webkit-backdrop-filter:blur(34px) saturate(165%);box-shadow:0 22rpx 75rpx rgba(24,44,76,.22);color:var(--ink);animation:rise .2s cubic-bezier(.2,.8,.2,1)}
.grabber{width:66rpx;height:7rpx;margin:0 auto 20rpx;border-radius:8rpx;background:var(--muted);opacity:.3}.dialog-title{display:block;padding:0 6rpx 14rpx;font-size:31rpx;font-weight:750}.dialog-content{display:block;padding:0 6rpx 21rpx;color:var(--muted);font-size:26rpx;line-height:1.55;white-space:pre-wrap}.dialog-input{height:80rpx;margin:0 0 18rpx;padding:0 18rpx;border:1px solid var(--rim);border-radius:18rpx;background:var(--soft);color:var(--ink);font-size:27rpx}.dialog-buttons{display:flex;gap:12rpx}.button{min-height:76rpx;display:flex;align-items:center;justify-content:center;border-radius:20rpx;font-size:26rpx;font-weight:680}.button.primary{flex:1;background:linear-gradient(135deg,#7898f3,#5f7be8);color:white}.button.secondary{flex:1;background:var(--soft);color:var(--muted)}.actions{max-height:58vh;overflow-y:auto;margin:0 -4rpx 14rpx}.action-item{padding:20rpx 14rpx;border-bottom:1px solid var(--line);color:var(--ink);font-size:27rpx}.cancel{width:100%;box-sizing:border-box}.action-sheet .dialog-title{padding-bottom:10rpx}@keyframes rise{from{transform:translateY(38rpx);opacity:.65}to{transform:translateY(0);opacity:1}}
</style>
