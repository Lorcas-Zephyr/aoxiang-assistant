<template><view class="line-icon" :style="{maskImage: mask, WebkitMaskImage:mask}" /></template>
<script setup>
import { computed } from 'vue'
const props = defineProps({name: String})
const paths = {
  home: 'M3 10 12 2.7 21 10v9a2 2 0 0 1-2 2h-5v-7h-4v7H5a2 2 0 0 1-2-2Z',
  schedule: 'M5 5h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2M7 3v4m10-4v4M3 10h18M7 14h2m3 0h1m3 0h1M7 17h2m3 0h1',
  grades:'M4 20V9m8 11V4m8 16v-7', matters:'M19 11v7a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3V7a3 3 0 0 1 3-3h8M8 11l4 4 9-11',
  manage:'M5 3h3a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2M16 3h3a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2h-3a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2M5 14h3a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-3a2 2 0 0 1 2-2m9 3.5h7M17.5 14v7',
  settings:'M14.7 3.5 18 5.4l2.2.5 1.5 3-1.4 2v2.3l1.4 2-1.5 3-2.2.5-3.3 1.9-.9 1.5h-3.6l-1-1.5L6 18.7l-2.2-.5-1.5-3 1.4-2v-2.3l-1.4-2 1.5-3L6 5.4l3.2-1.9 1-1.5h3.6Zm1.1 8.5a3.8 3.8 0 1 0-7.6 0 3.8 3.8 0 0 0 7.6 0',
  electricity:'M14 2 4 14h7l-1 8 10-12h-7Z', networkFee:'M2 8q10-8 20 0M5 12q7-6 14 0M8.5 16q3.5-3 7 0M12 19v1',
  bus:'M5 19V6q0-3 7-3t7 3v13ZM5 13h14M8 16h.5m7 0h.5M7 19v2m10-2v2M5 7h14',
  classroom:'M3 21h18M5 21V4a1 1 0 0 1 1-1h12a1 1 0 0 1 1 1v17M9 21V7h6v14M12 14h.5',
  sync:'M20 11a8 8 0 1 0-2.3 6.7M20.5 5v6h-6',
  power:'M12 2v10m6.4-6.4a8.5 8.5 0 1 1-12.8 0',
}
const mask = computed(() => `url("data:image/svg+xml,${encodeURIComponent(`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24"><path d="${paths[props.name]}" stroke="black" fill="none" stroke-width="1.85" stroke-linecap="round" stroke-linejoin="round"/></svg>`)}")`)
</script>
<style scoped>
.line-icon { width: 1em; height: 1em; background:currentColor; mask-size:contain; -webkit-mask-size:contain; flex-shrink:0; }
</style>
