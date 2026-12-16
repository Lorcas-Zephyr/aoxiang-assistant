export const reservationKey = row => String(row.orderNo || row.yydh || row.reservationNo || row.id || [row.routeName || '', row.date || '', row.departTime || row.startTime || ''].join('|'))
export const reservationStatus = row => String(row.status || row.YYZT || row.yyzt || row.summary || '')

export function pendingReminders(state, now) {
  const out = []
  if (state.preferences.mattersEnabled) {
    for (const list of state.checklists) {
      if (!list.deadline || !(Number(list.reminderMinutes) >= 0) || (list.items.length && list.items.every(item => item.done))) continue
      const at = Date.parse(list.deadline.replace(' ', 'T')) - list.reminderMinutes * 60000
      if (Number.isFinite(at)) out.push({ key:`aoxiang.reminded.${list.id}.${list.deadline}`, at, title:'待办提醒', content:list.title })
    }
  }
  if (state.preferences.busNotices && state.preferences.busDepartureReminder) {
    for (const row of state.bus.reservations) {
      if (/驳回|取消|失效|拒绝|已完成|已核验/.test(reservationStatus(row))) continue
      const date = row.date || row.CCRQ || ''
      const time = String(row.departTime || row.startTime || row.SJD || '').slice(0,5)
      const departure = Date.parse(`${date.replaceAll('/', '-')}T${time}:00`)
      if (departure >= now) out.push({key:`aoxiang.bus.reminded.${reservationKey(row)}.${date}.${time}`, at:departure-1800000, title:'校车提醒',content:[time,row.routeName].filter(Boolean).join('　')})
    }
  }
  return out.sort((a,b)=>a.at-b.at)
}

// Persist only the system reminder handle and timing. The OS retains calendar
// reminders after the app closes. Do not send a second copy on the next launch.
export async function reconcileReminders(entries, now, storage, command, notify) {
  const indexKey = 'aoxiang.scheduled.v1'
  const booked = storage.getStorageSync(indexKey) || {}
  const wanted = new Map(entries.map(entry => [entry.key,entry]))
  const save = () => storage.setStorageSync(indexKey, booked)
  for (const [key, old] of Object.entries(booked)) {
    const entry = wanted.get(key)
    if (old.at <= now) {
      storage.setStorageSync(key, true)
    } else if (!entry || old.at !== entry.at || old.label !== labelHash(entry)) {
      try { await command('cancel', String(old.handle)) } catch { continue }
    } else continue
    delete booked[key]
    save()
  }
  for (const entry of entries) {
    if (booked[entry.key] || storage.getStorageSync(entry.key)) continue
    if (entry.at <= now) {
      await notify(entry.title, entry.content)
      storage.setStorageSync(entry.key, true)
    } else if (command) {
      try {
        const {title,content,at} = entry
        const id = labelHash(entry)
        const handle = await command('notify', JSON.stringify({id,title,content,at}))
        booked[entry.key] = {at,handle,label:id}
        save()
      } catch { /* Fallback to the foreground check if registration fails. */ }
    }
  }
}
function labelHash(entry) {
  let h=0
  for (const ch of entry.key + entry.content) h=(Math.imul(h,31)+ch.charCodeAt(0))|0
  return (h & 0x3fffffff)+1
}
