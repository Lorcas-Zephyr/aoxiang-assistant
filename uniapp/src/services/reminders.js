import { dateKey, shiftDate, entriesForDate } from './scheduleMath.js'

export const reservationKey = row => String(row.orderNo || row.yydh || row.reservationNo || row.id || [row.routeName || '', row.date || '', row.departTime || row.startTime || ''].join('|'))
export const reservationStatus = row => String(row.status || row.YYZT || row.yyzt || row.summary || '')
export const checklistReminderKey = list => `aoxiang.reminded.${list.id}.${list.deadline}`

export function pendingReminders(state, now, includeManualEvents = false) {
  const out = []
  if (state.preferences.courseReminderEnabled) out.push(...courseReminders(state, now))
  if (state.preferences.mattersEnabled) {
    for (const list of state.checklists) {
      if (!list.deadline || !(Number(list.reminderMinutes) >= 0) || (list.items.length && list.items.every(item => item.done))) continue
      if (list.reminded === `${list.deadline}/${list.reminderMinutes}`) continue
      const at = Date.parse(list.deadline.replace(' ', 'T')) - list.reminderMinutes * 60000
      if (Number.isFinite(at)) out.push({ key:checklistReminderKey(list), at, title:'待办提醒', content:list.title })
    }
    if (includeManualEvents) {
      for (const entry of manualEventReminders(state.events ?? [], now)) out.push(entry)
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

export const courseLeadTimes = [5, 10, 15, 20, 30, 45, 60]

function courseReminders(state, now) {
  const lead = Number(state.preferences.courseReminderMinutes)
  const minutes = courseLeadTimes.includes(lead) ? lead : 15
  const result = new Map()
  const schedule = { courses: state.courses || [], preferences: {} }
  for (let offset = 0; offset <= 7; offset++) {
    const day = shiftDate(new Date(now), offset)
    const date = dateKey(day)
    // Browsing another term should never change which classes trigger alerts.
    const term = state.semesters?.find(t => t.startDate && t.startDate <= date && (!t.endDate || t.endDate >= date))
    if (!term) continue
    for (const row of entriesForDate(schedule, day, term)) {
      const start = Date.parse(date + 'T' + row.startTime)
      const at = start - minutes * 60000
      if (!Number.isFinite(at) || at < now - 60000) continue
      const key = ['aoxiang.course', term.id, date, row.id || row.name, row.first].join('.')
      result.set(key, { key, at, title: '上课提醒', content: [row.startTime, row.name, row.location].filter(Boolean).join('　') })
    }
  }
  return [...result.values()]
}

function manualEventReminders(events, now) {
  const entries = []
  for (const event of events) {
    const minutes = Number(event.reminderMinutes)
    if (event.reminderMinutes == null || event.reminderMinutes === '' || !Number.isSafeInteger(minutes) || minutes < 0) continue
    const firstDate = new Date(`${event.date}T00:00:00`)
    if (!event.id || !Number.isFinite(+firstDate)) continue
    const weeks = event.weekly ? Math.min(60, Math.max(1, Math.floor(Number(event.repeatWeeks)) || 1)) : 1
    for (let week = 0; week < weeks; week++) {
      const date = dateKey(shiftDate(firstDate, week * 7))
      const start = Date.parse(`${date}T${event.startTime}`)
      // Allow a delayed foreground tick after a failed system registration.
      if (!Number.isFinite(start) || start + 90000 < now) continue
      entries.push({
        key: `aoxiang.event.reminded.${event.id}.${week}`,
        at: start - minutes * 60000,
        title: '日程提醒',
        content: `${event.startTime}　${event.title}`,
      })
    }
  }
  return entries
}

// Persist only the system reminder handle and timing. The OS retains calendar
// reminders after the app closes. Do not send a second copy on the next launch.
export async function reconcileReminders(entries, now, storage, command, notify) {
  const indexKey = 'aoxiang.scheduled.v1'
  const booked = storage.getStorageSync(indexKey) || {}
  // Course occurrences have a short foreground grace period. Keep a bounded
  // delivery record instead of leaving one storage entry per class forever.
  const recentKey = 'aoxiang.course.delivered'
  const recent = storage.getStorageSync(recentKey) || {}
  for (const [key, at] of Object.entries(recent)) if (at < now - 60000) delete recent[key]
  function markDelivered(key, at) {
    if (!key.startsWith('aoxiang.course.')) return storage.setStorageSync(key, at)
    recent[key] = at
    storage.setStorageSync(recentKey, recent)
  }
  const wanted = new Map(entries.map(entry => [entry.key,entry]))
  const save = () => storage.setStorageSync(indexKey, booked)
  for (const [key, old] of Object.entries(booked)) {
    const entry = wanted.get(key)
    if (old.at <= now) {
      markDelivered(key, old.at)
    } else if (!entry || old.at !== entry.at || old.label !== labelHash(entry)) {
      try { await command('cancel', String(old.handle)) } catch { continue }
    } else continue
    delete booked[key]
    save()
  }
  for (const entry of entries) {
    const deliveredAt = recent[entry.key] ?? storage.getStorageSync(entry.key)
    if (booked[entry.key] || deliveredAt === entry.at || (deliveredAt === true && entry.at <= now)) continue
    if (entry.at <= now) {
      await notify(entry.title, entry.content)
      markDelivered(entry.key, entry.at)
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
