import { preferences } from '@kit.ArkData'
import { formBindingData, formProvider } from '@kit.FormKit'

interface Day {
  date: string
  lines: string[]
}
interface Snapshot {
  gpa: string
  weighted: string
  electricity: string
  network: string
  days: Day[]
}
interface Content {
  kind: string
  gpa: string
  weighted: string
  electricity: string
  network: string
  today: string
  second: string
  third: string
  tomorrow: string
}

export function cardData(store: preferences.Preferences, id: string): formBindingData.FormBindingData {
  const kind = store.getSync('form-' + id, 'Overview') as string
  const raw = store.getSync('snapshot', '') as string
  const empty: Snapshot = { gpa: '—', weighted: '—', electricity: '—', network: '—', days: [] }
  const snapshot = raw ? JSON.parse(raw) as Snapshot : empty
  const d = new Date()
  const key = `${d.getFullYear()}-${String(d.getMonth()+1).padStart(2,'0')}-${String(d.getDate()).padStart(2,'0')}`
  const index = snapshot.days.findIndex((day: Day) => day.date === key)
  const lines: string[] = index >= 0 ? snapshot.days[index].lines : []
  const tomorrow: string[] = index >= 0 && index+1 < snapshot.days.length ? snapshot.days[index+1].lines : []
  const content: Content = {
    kind, gpa: snapshot.gpa, weighted: snapshot.weighted, electricity: snapshot.electricity, network: snapshot.network,
    today: lines[0] || (index >= 0 ? '今日暂无安排' : '—'), second: lines[1] || '', third: lines[2] || '',
    tomorrow: tomorrow[0] || (index >= 0 && index+1 < snapshot.days.length ? '明日暂无安排' : '—')
  }
  return formBindingData.createFormBindingData(content)
}

export async function updateCards(store: preferences.Preferences, snapshot: string): Promise<void> {
  store.putSync('snapshot', snapshot)
  await store.flush()
  const keys = Object.keys(store.getAllSync())
  for (const key of keys) {
    if (!key.startsWith('form-')) continue
    const id = key.slice(5)
    try { await formProvider.updateForm(id, cardData(store, id)) } catch {
      // A form can be removed while another is being updated.
      continue
    }
  }
}
