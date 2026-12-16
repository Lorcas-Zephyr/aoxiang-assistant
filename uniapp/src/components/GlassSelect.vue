<template>
  <view class="glass-select" :class="{ disabled }" @tap="choose">
    <text class="value cut">{{ label }}</text><text class="chevron">⌄</text>
  </view>
</template>
<script setup>
import { computed } from 'vue'
import { showGlassActionSheet } from '../services/dialogs.js'
const props=defineProps({options:{type:Array,default:()=>[]},value:{type:Number,default:0},labelKey:{type:String,default:''},placeholder:{type:String,default:'请选择'},disabled:{type:Boolean,default:false},title:{type:String,default:''}})
const emit=defineEmits(['change'])
const labels=computed(()=>props.options.map(row=>props.labelKey&&row&&typeof row==='object'?String(row[props.labelKey]||''):String(row??'')))
const label=computed(()=>labels.value[props.value]||props.placeholder)
function choose(){
  if(props.disabled||!labels.value.length)return
  showGlassActionSheet({title:props.title||props.placeholder,itemList:labels.value,success:({tapIndex})=>emit('change',{detail:{value:tapIndex}})})
}
</script>
<style scoped>
.glass-select{min-width:80rpx;min-height:66rpx;display:flex;align-items:center;gap:12rpx;padding:0 15rpx;border:1rpx solid var(--rim);border-radius:17rpx;background:var(--glass);backdrop-filter:blur(18px) saturate(150%);-webkit-backdrop-filter:blur(18px) saturate(150%);color:var(--ink);font-size:24rpx}.value{flex:1;min-width:0}.chevron{color:var(--muted);font-size:23rpx}.disabled{opacity:.5}
</style>
