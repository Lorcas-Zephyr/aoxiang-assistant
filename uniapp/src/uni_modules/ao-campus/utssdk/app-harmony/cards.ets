import { fileIo as fs } from '@kit.CoreFileKit'
import { BusinessError } from '@kit.BasicServicesKit'
import { formBindingData, formInfo, formProvider } from '@kit.FormKit'
import { hilog } from '@kit.PerformanceAnalysisKit'

const TAG = 'AoxiangCards'
const SNAPSHOT = 'campus-card-snapshot.json'

interface Day {
  date: string
  lines: string[]
}
interface Job {
  target: string
  minutes: number
  synced: number
  fetched: number
  attempted?: number
}
export interface Snapshot {
  jobs?: Job[]
  calendar?: string
  gpa: string
  weighted: string
  electricity: string
  network: string
  days: Day[]
}
interface Content {
  kind: string
  compact: boolean
  gpa: string
  weighted: string
  electricity: string
  network: string
  today: string
  second: string
  third: string
  tomorrow: string
}

export function readCardSnapshot(filesDir: string): Snapshot {
  try {
    return JSON.parse(fs.readTextSync(filesDir + '/' + SNAPSHOT)) as Snapshot
  } catch (error) {
    const code = (error as BusinessError).code
    if (code !== 13900002) hilog.warn(0x0001, TAG, 'Snapshot read failed: %{public}d', code ?? 0)
    return { gpa: '—', weighted: '—', electricity: '—', network: '—', days: [] }
  }
}

export function cardData(snapshot: Snapshot, kind: string, dimension: number): formBindingData.FormBindingData {
  const d = new Date()
  const key = `${d.getFullYear()}-${String(d.getMonth()+1).padStart(2,'0')}-${String(d.getDate()).padStart(2,'0')}`
  const index = snapshot.days.findIndex((day: Day) => day.date === key)
  const lines: string[] = index >= 0 ? snapshot.days[index].lines : []
  const tomorrow: string[] = index >= 0 && index+1 < snapshot.days.length ? snapshot.days[index+1].lines : []
  const content: Content = {
    compact: kind === 'Combined' && dimension === formInfo.FormDimension.Dimension_1_2,
    kind, gpa: snapshot.gpa, weighted: snapshot.weighted, electricity: snapshot.electricity, network: snapshot.network,
    today: lines[0] || (index >= 0 ? '今日暂无安排' : '—'), second: lines[1] || '', third: lines[2] || '',
    tomorrow: tomorrow[0] || (index >= 0 && index+1 < snapshot.days.length ? '明日暂无安排' : '—')
  }
  return formBindingData.createFormBindingData(content)
}

function visible(kind: string, target: string): boolean {
  if (kind === 'Overview') return true
  if (kind === 'Combined') return target === 'grades' || target === 'electricity'
  if (kind === 'Gpa') return target === 'grades'
  if (kind === 'Electricity') return target === 'electricity'
  return (kind === 'Schedule' || kind === 'TwoDays') && target === 'schedule'
}

function remaining(job: Job, now: number): number {
  const delay = Math.max(job.synced, job.attempted || job.fetched) + job.minutes * 60000 - now
  const campus = new Date(now + 8 * 3600000)
  if (job.target === 'electricity' && campus.getUTCHours() === 0) {
    return Math.max(delay, 3600000 - campus.getTime() % 3600000)
  }
  return delay
}

export function dueTargets(snapshot: Snapshot, kind: string, now: number): string[] {
  return (snapshot.jobs ?? []).filter(job => visible(kind, job.target) && remaining(job, now) <= 0)
    .sort((a, b) => (a.attempted || a.synced) - (b.attempted || b.synced))
    .map(job => job.target)
}

export function planRefresh(id: string, kind: string, snapshot: Snapshot): void {
  const now = Date.now()
  let delay = Infinity
  for (const job of snapshot.jobs ?? []) {
    if (visible(kind, job.target)) delay = Math.min(delay, remaining(job, now))
  }
  if (!Number.isFinite(delay)) return
  const minutes = Math.max(5, Math.ceil(delay / 60000))
  try {
    formProvider.setFormNextRefreshTime(id, minutes).catch((error: BusinessError) => {
      hilog.warn(0x0001, TAG, 'Next refresh unavailable: %{public}d', error.code ?? 0)
    })
  } catch {
    hilog.warn(0x0001, TAG, 'Cannot schedule form')
  }
}

// Reopening the app must not replace a newer background result with stale UI data.
export function preserveFresh(previous: Snapshot, next: Snapshot): void {
  for (const job of next.jobs ?? []) {
    const old = previous.jobs?.find(item => item.target === job.target)
    if (!old || old.synced !== job.synced) continue
    job.attempted = old.attempted
    if (old.fetched <= job.synced) continue
    if (job.target === 'schedule') {
      if (previous.calendar !== next.calendar || !previous.days.some(day => day.date === next.days[0]?.date)) continue
      next.days = previous.days
    } else if (job.target === 'grades') {
      next.gpa = previous.gpa
      next.weighted = previous.weighted
    } else if (job.target === 'electricity') next.electricity = previous.electricity
    else if (job.target === 'networkFee') next.network = previous.network
    job.fetched = old.fetched
  }
}

// The UI and the extension can run in different processes. Lock the stable
// sidecar (not the replaced file) and never hold the lock across a request.
export async function changeSnapshot(filesDir: string,
  change: (previous: Snapshot) => Snapshot | undefined): Promise<boolean> {
  const lock = fs.openSync(filesDir + '/' + SNAPSHOT + '.lock', fs.OpenMode.CREATE | fs.OpenMode.READ_WRITE)
  try {
    await lock.lock(true)
    const next = change(readCardSnapshot(filesDir))
    if (!next) return false
    writeCardSnapshot(filesDir, next)
    return true
  } finally {
    fs.closeSync(lock)
  }
}

function writeCardSnapshot(filesDir: string, snapshot: Snapshot): void {
  const value = JSON.stringify(snapshot)
  const path = filesDir + '/' + SNAPSHOT
  const temporary = path + '.tmp'
  const file = fs.openSync(temporary, fs.OpenMode.CREATE | fs.OpenMode.WRITE_ONLY | fs.OpenMode.TRUNC)
  try {
    fs.writeSync(file.fd, value)
  } finally {
    fs.closeSync(file)
  }
  // The form extension can read the old or the new complete snapshot during a write.
  fs.renameSync(temporary, path)
}

export async function updateCards(filesDir: string, value: string): Promise<void> {
  const snapshot = JSON.parse(value) as Snapshot
  await changeSnapshot(filesDir, previous => {
    preserveFresh(previous, snapshot)
    return snapshot
  })
  const forms = await formProvider.getPublishedRunningFormInfos()
  let updated = 0
  let attempted = 0
  for (const form of forms) {
    if (form.abilityName !== 'CampusFormAbility') continue
    attempted++
    try {
      const current = readCardSnapshot(filesDir)
      planRefresh(form.formId, form.formName, current)
      await formProvider.updateForm(form.formId, cardData(current, form.formName, form.dimension))
      updated++
    } catch (error) {
      hilog.warn(0x0001, TAG, 'Widget update failed: %{public}d', (error as BusinessError).code ?? 0)
    }
  }
  hilog.info(0x0001, TAG, 'Updated %{public}d of %{public}d widgets', updated, attempted)
}
