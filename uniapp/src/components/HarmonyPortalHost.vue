<template>
  <view v-if="session" class="portal-host" :class="{ visible: session.visible }">
    <view v-if="session.visible" class="portal-topbar safe-top">
      <view class="portal-close" @tap="closeByUser">‹</view>
      <text class="portal-title">校园认证</text>
      <view class="portal-reload" @tap="context?.reload?.()">↻</view>
    </view>
    <web-view
      :key="session.id"
      id="aoxiang-portal-webview"
      class="portal-webview"
      :src="source"
      :fullscreen="false"
      :update-title="false"
      :style="webviewStyle"
      @load="onLoaded"
      @message="onMessage"
      @error="onError"
    />
  </view>
</template>

<script setup>
import { computed, getCurrentInstance, nextTick, onMounted, ref } from 'vue'
import { registerHarmonyPortalHost } from '../services/portalCollector.js'

const session = ref(null)
const source = ref('about:blank')
const context = ref(null)
const instance = getCurrentInstance()
const webviewStyle = computed(() => session.value?.visible
  ? { position: 'absolute', top: 'calc(env(safe-area-inset-top) + 92rpx)', left: '0', width: '100%', height: 'calc(100% - env(safe-area-inset-top) - 92rpx)' }
  : { position: 'absolute', top: '0', left: '0', width: '2px', height: '2px' })

onMounted(() => {
  registerHarmonyPortalHost({
    start,
    evalJS: (script) => context.value?.evalJS?.(script),
    loadURL,
    show,
    hide: () => { if (session.value) session.value.visible = false },
    close,
  })
})

function start(options) {
  session.value = options
  source.value = options.url
  context.value = null
  // The HarmonyOS embedded WebView does not reliably dispatch load.
  // Start polling once mounted; the runtime queues evalJS until the controller attaches.
  nextTick(() => {
    if (session.value?.id === options.id) onLoaded()
  })
}
function loadURL(url) {
  source.value = url
}
function show() {
  if (session.value) session.value.visible = true
}
function close() {
  session.value = null
  context.value = null
}
function onLoaded() {
  if (!context.value && typeof uni.createWebviewContext === 'function') {
    context.value = uni.createWebviewContext('aoxiang-portal-webview', instance?.proxy)
  }
  if (!context.value?.evalJS) {
    session.value?.onError?.()
    return
  }
  session.value?.onLoaded?.()
}
function onMessage(event) {
  session.value?.onMessage?.(event?.detail?.data ?? event?.data ?? event?.detail ?? event)
}
function onError() {
  session.value?.onError?.()
}
function closeByUser() {
  const current = session.value
  session.value = null
  context.value = null
  current?.onClose?.()
}
</script>

<style scoped>
.portal-host{position:fixed;z-index:0;bottom:0;left:0;width:2px;height:2px;pointer-events:none}.portal-host.visible{z-index:30;inset:0;width:100%;height:100%;background:#f6f8fc;pointer-events:auto}.portal-webview{z-index:1}.portal-topbar{position:absolute;z-index:4;top:0;left:0;right:0;height:calc(env(safe-area-inset-top) + 92rpx);padding-top:env(safe-area-inset-top);box-sizing:border-box;display:flex;align-items:center;justify-content:space-between;padding-left:24rpx;padding-right:24rpx;background:rgba(248,250,255,.96);border-bottom:1rpx solid rgba(110,130,170,.14)}.portal-close,.portal-reload{width:58rpx;height:58rpx;display:flex;align-items:center;justify-content:center;border-radius:20rpx;background:rgba(231,237,249,.9);color:#5c77d3;font-size:35rpx}.portal-title{color:#293851;font-size:20rpx;font-weight:700}
</style>
