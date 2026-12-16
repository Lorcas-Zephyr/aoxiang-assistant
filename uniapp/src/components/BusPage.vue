<template>
  <view class="page-stack">
    <PageHeading title="校车"><view class="row"><text class="glass-pill" @tap="$emit('open','home')">返回</text><text class="glass-pill" @tap="$emit('sync','bus')">更新</text></view></PageHeading>
    <view class="section-title">我的预约</view>
    <GlassCard>
      <view v-for="(row,i) in bookings" :key="row.orderNo||i" class="trip stack" @tap="detail(row)">
        <view class="between"><text class="bold">{{ row.routeName || row.summary }}</text><text class="status">{{ row.status }}</text></view>
        <text class="muted">{{ row.date }}　{{ row.departTime }}</text>
      </view>
      <view v-if="!bookings.length" class="blank">暂无预约</view>
    </GlassCard>
    <view class="between"><text class="section-title">班次</text><view class="segmented"><text v-for="(label,i) in ['今天','明天']" :key="label" :class="{active:day===i}" @tap="day=i">{{label}}</text></view></view>
    <GlassSelect :options="routes" label-key="name" :value="route" placeholder="全部线路" title="线路" @change="route=+$event.detail.value"/>
    <GlassCard>
      <view v-for="(trip,i) in trips" :key="trip.objId||i" class="trip row" @tap="detail(trip)">
        <text class="bold">{{ trip.departTime }}</text><view class="stack filler"><text>{{ trip.routeName }}</text><text class="muted">{{ trip.open?'可预约':'未开放' }}　{{ trip.hint }}</text></view>
        <text class="status">{{ trip.remaining >= 0 ? `余 ${trip.remaining} 座` : '—' }}</text>
      </view>
      <view v-if="!trips.length" class="blank">暂无班次</view>
    </GlassCard>
    <template v-if="state.bus.routes.length"><text class="section-title">线路</text><GlassCard><view v-for="r in state.bus.routes" :key="r.objId" class="trip stack" @tap="detail(r)"><text class="bold">{{ r.name }}</text><text class="muted" v-if="r.startStation">{{r.startStation}} → {{r.endStation}}</text></view></GlassCard></template>
  </view>
</template>
<script setup>
import GlassSelect from './GlassSelect.vue'
import { showGlassModal, showGlassActionSheet } from '../services/dialogs.js'
import { ref, computed } from 'vue'
import GlassCard from './GlassCard.vue'
import PageHeading from './PageHeading.vue'
import {dateKey,shiftDate} from '../services/scheduleMath.js'
const props=defineProps({state:Object})
defineEmits(['sync','open'])
const day=ref(0), route=ref(0)
const routes=computed(()=>[{name:'全部线路'},...props.state.bus.routes])
const bookings=computed(()=>[...props.state.bus.reservations].sort((a,b)=>`${b.date}${b.departTime}`.localeCompare(`${a.date}${a.departTime}`)))
const trips=computed(()=>props.state.bus.trips.filter(x=>x.date===dateKey(shiftDate(new Date(),day.value)) && (!route.value||x.routeId===routes.value[route.value]?.objId)).sort((a,b)=>a.departTime.localeCompare(b.departTime)))
function detail(row){
  const fields={status:'状态',date:'乘车日期',departTime:'发车',startStation:'起点',endStation:'终点',studentCharge:'学生票',staffCharge:'教职工票',capacity:'总座位',booked:'已预约',deadline:'预约截止',hint:'状态',note:'备注',orderNo:'预约单号',reviewer:'审核人',fee:'费用',driverPhone:'司机电话'}
  const content=Object.entries(fields).filter(([k])=>row[k]!=null && row[k]!=='').map(([k,v])=>`${v}　${row[k]}`).join('\n')
  showGlassModal({title:row.routeName||row.name||'预约',content,showCancel:false})
}
</script>
<style scoped>
.trip{margin:0 28rpx;padding:26rpx 0;border-bottom:1px solid var(--line)}.trip:last-child{border:none}.bold{font-size:30rpx;font-weight:670}.status{color:var(--link);white-space:nowrap;font-size:24rpx}
</style>
