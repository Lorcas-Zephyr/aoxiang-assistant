import { Want } from '@kit.AbilityKit'
import { BusinessError } from '@kit.BasicServicesKit'
import { FormExtensionAbility, formBindingData, formInfo, formProvider } from '@kit.FormKit'
import { hilog } from '@kit.PerformanceAnalysisKit'
import { cardData, changeSnapshot, dueTargets, planRefresh, readCardSnapshot, Snapshot } from './cards'
import { readPortalCard } from './CardPortal'
import { mergeCardResult } from './cardData'

const pending = new Map<string, Promise<void>>()

export default class CampusFormAbility extends FormExtensionAbility {
  onAddForm(want: Want): formBindingData.FormBindingData {
    const name = String(want.parameters?.[formInfo.FormParam.NAME_KEY] ?? 'Overview')
    const dimension = Number(want.parameters?.[formInfo.FormParam.DIMENSION_KEY] ?? 0)
    const id = String(want.parameters?.[formInfo.FormParam.IDENTITY_KEY] ?? '')
    const snapshot = readCardSnapshot(this.context.filesDir)
    if (id) planRefresh(id, name, snapshot)
    return cardData(snapshot, name, dimension)
  }

  private async collect(target: string, deadline: number): Promise<void> {
    const dir = this.context.filesDir
    const started = Date.now()
    const claimed = await changeSnapshot(dir, before => {
      const job = before.jobs?.find(item => item.target === target)
      if (!job || !dueTargets(before, 'Overview', started).includes(target)) return undefined
      job.attempted = started
      return before
    })
    if (!claimed) return
    const result = await readPortalCard(this.context, target, deadline)
    if (!result) return
    // Re-read after network I/O so parallel targets cannot overwrite each
    // other, or restore data after logout, disabling sync or a manual sync.
    await changeSnapshot(dir, current => {
      const active = current.jobs?.find(item => item.target === target)
      if (!active || active.attempted !== started) return undefined
      const merged = mergeCardResult(JSON.stringify(current), target, result, Date.now())
      return JSON.parse(merged) as Snapshot
    })
  }

  private refresh(target: string, deadline: number): Promise<void> {
    const existing = pending.get(target)
    if (existing) return existing
    if (pending.size >= 2) return Promise.resolve()
    const task = this.collect(target, deadline).catch(() => {
      hilog.warn(0x0001, 'AoxiangCards', 'Keeping cached %{public}s', target)
    }).finally(() => { pending.delete(target) })
    pending.set(target, task)
    return task
  }

  private async update(id: string): Promise<void> {
    const form = await formProvider.getPublishedRunningFormInfoById(id)
    const snapshot = readCardSnapshot(this.context.filesDir)
    const targets = dueTargets(snapshot, form.formName, Date.now())
    // Bound simultaneous Web components. Oldest attempts go first, so slow
    // portals cannot starve other services when the extension is reclaimed.
    const deadline = Date.now() + 8000
    if (targets.length) planRefresh(id, form.formName, snapshot)
    const shared = Array.from(pending.values())
    while (targets.length && Date.now() + 1500 < deadline) {
      await Promise.all(targets.splice(0, 2).map(target => this.refresh(target, deadline)))
    }
    await Promise.all(shared)
    const latest = readCardSnapshot(this.context.filesDir)
    planRefresh(id, form.formName, latest)
    await formProvider.updateForm(id, cardData(latest, form.formName, form.dimension))
  }

  onUpdateForm(id: string): void {
    this.update(id).catch((error: BusinessError) => {
      hilog.warn(0x0001, 'AoxiangCards', 'Scheduled widget update failed: %{public}d', error.code ?? 0)
    })
  }
}
