import { common } from '@kit.AbilityKit'
import { fileIo as fs, picker } from '@kit.CoreFileKit'
import { notificationManager } from '@kit.NotificationKit'
import { backgroundTaskManager, reminderAgentManager } from '@kit.BackgroundTasksKit'
import { webview } from '@kit.ArkWeb'

import { preferences } from '@kit.ArkData'
import { updateCards } from './cards'

let delayId = -1
function releaseDelay(): void {
  if (delayId < 0) return
  const id = delayId
  delayId = -1
  backgroundTaskManager.cancelSuspendDelay(id)
}

interface AlertData {
  title: string
  content: string
  at: number
  id: number
}

async function readBackup(ctx: common.UIAbilityContext): Promise<string> {
  const options = new picker.DocumentSelectOptions()
  options.maxSelectNumber = 1
  options.fileSuffixFilters = ['JSON|.json,.txt']
  const files = await new picker.DocumentViewPicker(ctx).select(options)
  return files.length ? await fs.readText(files[0]) : ''
}

async function writeBackup(ctx: common.UIAbilityContext, content: string): Promise<string> {
  const options = new picker.DocumentSaveOptions()
  options.newFileNames = ['翱翔助手.json']
  const files = await new picker.DocumentViewPicker(ctx).save(options)
  if (!files.length) return ''
  const file = await fs.open(files[0], fs.OpenMode.WRITE_ONLY | fs.OpenMode.TRUNC)
  try { await fs.write(file.fd, content) } finally { await fs.close(file) }
  return 'saved'
}

async function publish(value: string): Promise<string> {
  const data = JSON.parse(value) as AlertData
  if (!await notificationManager.isNotificationEnabled()) throw new Error('通知未开启')
  if (data.at > 0) {
    const d = new Date(data.at)
    const reminder: reminderAgentManager.ReminderRequestCalendar = {
      reminderType: reminderAgentManager.ReminderType.REMINDER_TYPE_CALENDAR,
      dateTime: { year:d.getFullYear(), month:d.getMonth()+1, day:d.getDate(), hour:d.getHours(), minute:d.getMinutes(), second:d.getSeconds() },
      title: data.title, content: data.content, notificationId: data.id,
      slotType: notificationManager.SlotType.SERVICE_INFORMATION
    }
    return String(await reminderAgentManager.publishReminder(reminder))
  }
  const request: notificationManager.NotificationRequest = {
    id: data.id,
    content: { notificationContentType: notificationManager.ContentType.NOTIFICATION_CONTENT_BASIC_TEXT,
      normal: { title:data.title, text:data.content } }
  }
  await notificationManager.publish(request)
  return 'published'
}

async function perform(action: string, value: string): Promise<string> {
  const ctx = getContext() as common.UIAbilityContext
  switch (action) {
    case 'cards': await updateCards(preferences.getPreferencesSync(ctx, { name: 'ao_forms' }), value); break
    case 'finishSync': releaseDelay(); break
    case 'delaySync':
      if (delayId < 0) {
        delayId = backgroundTaskManager.requestSuspendDelay('完成校园数据同步', () => releaseDelay()).requestId
      }
      break
    case 'read': return await readBackup(ctx)
    case 'write': return await writeBackup(ctx, value)
    case 'notify': return await publish(value)
    case 'cancel': await reminderAgentManager.cancelReminder(Number(value)); break
    case 'allow':
      if (!await notificationManager.isNotificationEnabled()) await notificationManager.requestEnableNotification(ctx)
      break
    case 'open': await ctx.startAbility({ action:'ohos.want.action.viewData', uri:value }); break
    case 'clear':
      await webview.WebCookieManager.clearAllCookies()
      webview.WebStorage.deleteAllData()
      break
    default: throw new Error('未知操作')
  }
  return ''
}

export function runCommand(action: string, value: string, callback: (ok:boolean, result:string) => void): void {
  perform(action, value).then((result: string) => callback(true, result)).catch((err: Error) => callback(false, err.message))
}
