import examSource from './portal-exams.js?raw'
import scheduleSource from './portal-schedule-page.js?raw'
import { campusNavigation, isAuthenticatedPortalPage, PortalReply, portalEntry } from './portal-bridge'
import { localDateText } from './agenda'
import { parsePortalSchedule } from './portal-schedule'
import type { PortalScheduleResult } from './portal-schedule'

const pageSource = scheduleSource.replace('__collectCampusExams__', () => examSource)

// #ifdef APP-PLUS || APP-HARMONY
import gradesSource from './portal-grades-page.js?raw'
import balanceSource from './campus-balance-page.js?raw'
import busSource from './portal-bus-page.js?raw'
import { parseGradeSync } from './grades'
import { parseBusSync } from './campus-bus'
import { validBalance } from './campus-balances'
import type { BalanceService } from './campus-balances'

const serviceEntries = {
  electricity: 'https://yktapp.nwpu.edu.cn/berserker-auth/cas/login/supwisdom?targetUrl=https%3A%2F%2Fyktapp.nwpu.edu.cn%2Fplat',
  network: 'https://zizhu.nwpu.edu.cn:8900/home',
  bus: 'https://hq-bus.nwpu.edu.cn/bs',
}

type PortalPayload = { ok?: boolean; stage?: string; value?: unknown }

function readGrades(payload: PortalPayload) {
  if (payload.ok !== true) {
    const messages: Record<string, string> = { 'grade-page': '无法加载校方成绩页。', 'grade-terms': '未读取到成绩学期。',
      'grade-student': '未识别当前学生，请重新登录教务系统。', size: '教务成绩数据超出同步容量。' }
    throw new Error(messages[payload.stage ?? ''] ?? '教务成绩读取失败。')
  }
  return parseGradeSync(payload)
}

function readBalanceResult(payload: PortalPayload, service: BalanceService) {
  if (payload.ok !== true || !validBalance(service, payload.value)) throw new Error('校方余额读取失败。')
  return payload.value
}

function readBusResult(payload: PortalPayload) {
  if (payload.ok !== true) {
    if (payload.stage === 'account') throw new Error('校车系统未找到当前账号，请在校方页面核对所用账号和校车权限。')
    if (payload.stage === 'session') throw new Error('校车系统未接受当前登录，请重新验证后查询。')
    throw new Error('校车查询失败，已保留本地数据。')
  }
  return parseBusSync(payload)
}
// #endif

function portalFailure(stage: unknown): string {
  switch (stage) {
    case 'course-page': return '已打开教务系统，但课表页面加载失败。'
    case 'semester': return '已打开教务系统，但未读取到有效的教务学期。'
    case 'student': return '已打开教务系统，但未读取到当前学生信息。'
    case 'timetable': return '已读取教务学期，但教务排课接口未返回有效课表。'
    case 'size': return '教务课表数据超出应用的同步容量。'
    case 'session': return '教务登录状态已失效，请重新登录后重试。'
    default: return '教务课表读取失败，请确认已登录后重试。'
  }
}

// #ifdef APP-PLUS
import { strFromU8 } from 'fflate'
import { androidAccountEntry, androidInstallation } from './android-account'

const androidTimetableUrl = 'https://jwxt.nwpu.edu.cn/student/for-std/course-table'
const androidTimetablePage = /^https:\/\/jwxt\.nwpu\.edu\.cn(?::443)?\/student\/for-std\/course-table\/?(?:[?#]|$)/
const androidGradesUrl = 'https://jwxt.nwpu.edu.cn/student/for-std/grade/sheet/'
const androidGradesPage = /^https:\/\/jwxt\.nwpu\.edu\.cn(?::443)?\/student\/for-std\/grade\/sheet(?:[/?#]|$)/
const androidBalancePages = {
  electricity: /^https:\/\/yktapp\.nwpu\.edu\.cn(?::443)?\/(?:plat(?:[/?#]|$)|jfdt\/)/,
  network: /^https:\/\/zizhu\.nwpu\.edu\.cn:8900\/home\/?(?:[?#]|$)/,
}
const androidBusPage = /^https:\/\/hq-bus\.nwpu\.edu\.cn(?::443)?\/h5(?:[/?#]|$)/
const androidNetworkNavigation = '^https://zizhu\\.nwpu\\.edu\\.cn:8900(?:[/?#].*)?$'
const androidPortalClass = 'com.valuelesser.aoxiangassistant.uniapp.PortalWebView'
const androidSyncTitles: Record<string, string> = {
  'course-page': '正在加载教务课表', semester: '正在读取教务学期', student: '正在识别学生信息',
  timetable: '正在读取教务课表', exams: '正在读取考试安排',
}

type AndroidPortalOptions = {
  entry: string
  page: RegExp
  label: string
  returnLabel: string
  script: string
  studentTarget?: string
  navigation?: string
  poll?: boolean
  captureBus?: boolean
}

export async function openPortalSchedule(webLogin = false): Promise<PortalScheduleResult | undefined> {
  const entry = !webLogin && plus.os.name === 'Android' ? androidAccountEntry('education') || portalEntry : portalEntry
  const payload = await runAppPortal({ entry, page: androidTimetablePage, studentTarget: androidTimetableUrl,
    label: '教务课表', returnLabel: '返回课表',
    script: `void (${pageSource})(null, ${JSON.stringify(localDateText())}, stage => { window.__aoxiangPortalStage = stage });` })
  if (!payload) return
  if (payload.ok !== true) throw new Error(portalFailure(payload.stage))
  return parsePortalSchedule(payload)
}

export async function openAndroidPortalGrades() {
  const payload = await runAppPortal({ entry: androidAccountEntry('education') || portalEntry, page: androidGradesPage, studentTarget: androidGradesUrl,
    label: '教务成绩', returnLabel: '返回成绩', script: `void (${gradesSource})(${JSON.stringify(androidInstallation())});` })
  return payload ? readGrades(payload) : undefined
}

export async function openAndroidBalance(service: BalanceService) {
  const entry = serviceEntries[service] + (service === 'electricity' ? androidAccountEntry('electricity') : '')
  const payload = await runAppPortal({ entry, page: androidBalancePages[service],
    label: service === 'electricity' ? '宿舍电量' : '校园网费', returnLabel: '返回首页', poll: true,
    navigation: service === 'network' ? androidNetworkNavigation : undefined,
    script: `(${balanceSource})(${JSON.stringify(service)})` })
  return payload ? readBalanceResult(payload, service) : undefined
}

export async function openAndroidBus() {
  const payload = await runAppPortal({ entry: serviceEntries.bus, page: androidBusPage,
    label: '校车班次和预约', returnLabel: '返回校车', poll: true, captureBus: true,
    script: `(${busSource})(${JSON.stringify(androidInstallation())})` })
  return payload ? readBusResult(payload) : undefined
}

function runAppPortal(options: AndroidPortalOptions): Promise<PortalPayload | undefined> {
  return new Promise((resolve, reject) => {
    const nonce = `${Date.now()}-${Math.random().toString(36).slice(2)}`
    const reply = new PortalReply(nonce)
    const navigation = options.navigation ?? campusNavigation
    const allowedNavigation = new RegExp(navigation)
    const isAndroid = plus.os.name === 'Android'
    const previousStatusBarStyle = isAndroid ? plus.navigator.getStatusBarStyle() : undefined
    const webview = plus.webview.create('', `aoxiang-jwxt-${nonce}`, {
      plusrequire: 'none', popGesture: 'close', errorPage: 'none',
      backButtonAutoControl: isAndroid ? 'close' : undefined,
      titleNView: isAndroid ? {
        titleText: `请登录${options.label === '教务课表' || options.label === '教务成绩' ? '教务系统' : '校园服务'}`,
        buttons: [{ text: options.returnLabel, width: '85px', onclick: () => finish() }],
      } : { titleText: '教务登录与课表同步', autoBackButton: true },
    })
    let closed = false
    let collecting = false
    let timeout: ReturnType<typeof setTimeout> | undefined
    let nextRead: ReturnType<typeof setTimeout> | undefined
    let syncTitle = ''

    function finish(error?: Error, result?: PortalPayload, alreadyClosed = false) {
      if (closed) return
      closed = true
      if (timeout !== undefined) clearTimeout(timeout)
      if (nextRead !== undefined) clearTimeout(nextRead)
      if (!alreadyClosed) webview.close('none')
      if (previousStatusBarStyle === 'light' || previousStatusBarStyle === 'dark') {
        plus.navigator.setStatusBarStyle(previousStatusBarStyle)
      }
      if (error) reject(error)
      else resolve(result)
    }

    function showProgress(title: string) {
      if (title === syncTitle) return
      syncTitle = title
      webview.setStyle({ titleNView: { titleText: title } })
    }

    function finishPayload(json: string) {
      const payload = JSON.parse(json)
      if (!payload || typeof payload !== 'object') throw new Error('校园服务返回的数据无效。')
      if (payload.ok === true && isAndroid) plus.android.invoke(androidPortalClass, 'saveSession')
      finish(undefined, payload)
    }

    function collectOnAndroid() {
      const native = webview.nativeInstanceObject()
      if (!native) throw new Error('无法访问安卓教务窗口，请重试。')
      let json = ''
      let started = false
      const chunkSize = 16000
      const callback = plus.android.implements('android.webkit.ValueCallback', {
        onReceiveValue(value: string | null) {
          if (closed) return
          try {
            if (value === null || value === 'null') throw new Error('安卓校园服务页面未能执行读取，请重试。')
            const snapshot = JSON.parse(JSON.parse(value))
            if (!snapshot) {
              if (started && !options.poll) throw new Error('教务页面已离开，请重新同步。')
              nextRead = setTimeout(read, 350)
              return
            }
            started = true
            const title = androidSyncTitles[snapshot.stage]
            if (typeof title === 'string') showProgress(title)
            const { length, chunk } = snapshot
            if (length) {
              if (length > 1200000 || typeof chunk !== 'string' || !chunk.length || json.length + chunk.length > length) {
                throw new Error('教务返回数据不完整。')
              }
              json += chunk
              if (json.length === length) return finishPayload(json)
            }
            nextRead = setTimeout(read, length ? 0 : options.poll ? 700 : 350)
          } catch (error) {
            finish(error instanceof Error ? error : new Error('教务数据读取失败。'))
          }
        },
      })
      function read() {
        if (closed) return
        try {
          const start = started || options.poll ? '' : `window.__aoxiangPortalResult = ''; ${options.script}`
          const result = options.poll ? options.script : "window.__aoxiangPortalResult || ''"
          const script = `(() => {
            if (!${options.page}.test(location.href) || document.readyState === 'loading') return JSON.stringify(null);
            ${start}
            const result = ${result};
            return JSON.stringify({stage: window.__aoxiangPortalStage, length: result.length,
              chunk: result.slice(${json.length}, ${json.length + chunkSize})});
          })()`
          const posted = Reflect.apply(plus.android.invoke, plus.android,
            [androidPortalClass, 'evaluate', native, script, callback])
          if (posted !== true) throw new Error('无法启动安卓教务读取，请更新安装包后重试。')
        } catch (error) {
          finish(error instanceof Error ? error : new Error('无法读取安卓教务窗口。'))
        }
      }
      read()
    }

    try {
      webview.addEventListener('close', () => finish(undefined, undefined, true))
      webview.addEventListener('error', () => finish(new Error('教务网页加载失败，请检查网络后重试。')))
      webview.overrideUrlLoading({ mode: 'allow', match: navigation }, event => {
        if (isAndroid || closed || !collecting || !isAuthenticatedPortalPage(webview.getURL() ?? '')) return
        try {
          const message = reply.accept(event.url ?? '')
          if (!message) return
          if (message.next !== undefined) {
            webview.evalJS(`window.__aoxiangReadChunk(${message.next})`)
            return
          }
          if (message.payload === undefined) return
          finishPayload(strFromU8(new Uint8Array(uni.base64ToArrayBuffer(message.payload))))
        } catch (error) {
          finish(error instanceof Error ? error : new Error('教务数据读取失败。'))
        }
      })
      webview.addEventListener('loaded', () => {
        if (closed || collecting) return
        const url = webview.getURL() ?? ''
        if (!allowedNavigation.test(url)) return
        if (timeout !== undefined) clearTimeout(timeout)
        timeout = undefined
        if (options.studentTarget ? !isAuthenticatedPortalPage(url) : !options.page.test(url)) return
        try {
          collecting = true
          timeout = setTimeout(() => finish(new Error(`读取${options.label}超时，请确认校方页面已登录后重试。`)), options.poll ? 90000 : 70000)
          if (isAndroid) {
            if (options.page.test(url)) {
              showProgress(`正在读取${options.label}`)
            } else {
              showProgress(`已登录，正在打开${options.returnLabel.slice(2)}`)
              webview.loadURL(options.studentTarget!)
            }
            collectOnAndroid()
          } else {
            webview.evalJS(`(${pageSource})(${JSON.stringify(reply.url)}, ${JSON.stringify(localDateText())})`)
          }
        } catch (error) {
          finish(error instanceof Error ? error : new Error('无法读取教务课表。'))
        }
      })
      if (previousStatusBarStyle !== undefined) plus.navigator.setStatusBarStyle('dark')
      timeout = setTimeout(() => finish(new Error('校园服务登录页加载超时，请检查网络后重试。')), 30000)
      function open() {
        if (closed) return
        webview.loadURL(options.entry)
        webview.show('slide-in-right')
      }
      if (options.captureBus) {
        const callback = plus.android.implements('android.webkit.ValueCallback', { onReceiveValue: open })
        const posted = Reflect.apply(plus.android.invoke, plus.android,
          [androidPortalClass, 'captureBusHandoff', webview.nativeInstanceObject(), callback])
        if (posted !== true) throw new Error('无法打开安卓校车页面。')
      } else open()
    } catch (error) {
      finish(error instanceof Error ? error : new Error('无法打开教务登录窗口。'))
    }
  })
}
// #endif

// #ifdef APP-HARMONY
type HarmonyPortal = {
  openPortal: (entry: string, script: string, accountMode: boolean, grades: boolean, balance?: string) => string
  readPortal: () => string
  clearPortalSession: () => boolean
}

let harmonyModule: HarmonyPortal | undefined

function harmonyPortal(): HarmonyPortal {
  if (harmonyModule) return harmonyModule
  const runtime = uni as typeof uni & { requireUTSPlugin?: (name: string) => HarmonyPortal | undefined }
  harmonyModule = runtime.requireUTSPlugin?.('aoxiang-education')
  if (!harmonyModule) throw new Error('当前安装包缺少鸿蒙教务登录模块。')
  return harmonyModule
}

async function runHarmonyPortal(script: string, accountMode: boolean, grades: boolean, service?: keyof typeof serviceEntries) {
  const portal = harmonyPortal()
  const failure = portal.openPortal(service ? serviceEntries[service] : portalEntry, script, accountMode, grades, service || '')
  if (failure) throw new Error(failure)
  let json = ''
  for (;;) {
    const message = portal.readPortal()
    if (message === 'cancel') return
    if (message.startsWith('error:')) throw new Error(message.slice(6))
    if (message.startsWith('chunk:')) {
      json += message.slice(6)
      continue
    }
    if (message.startsWith('done:')) {
      return JSON.parse(json + message.slice(5))
    }
    await new Promise(resolve => setTimeout(resolve, 350))
  }
}

export async function openHarmonyPortalSchedule(accountMode = false): Promise<PortalScheduleResult | undefined> {
  const payload = await runHarmonyPortal(`(${pageSource})(null, ${JSON.stringify(localDateText())})`, accountMode, false)
  if (!payload) return
  if (payload.ok !== true) throw new Error(portalFailure(payload.stage))
  return parsePortalSchedule(payload)
}

export async function openHarmonyPortalGrades() {
  const payload = await runHarmonyPortal(gradesSource, false, true)
  return payload ? readGrades(payload) : undefined
}

export async function openHarmonyBalance(service: BalanceService): Promise<number | undefined> {
  const payload = await runHarmonyPortal(balanceSource, false, false, service)
  return payload ? readBalanceResult(payload, service) : undefined
}

export async function openHarmonyBus() {
  const payload = await runHarmonyPortal(busSource, false, false, 'bus')
  return payload ? readBusResult(payload) : undefined
}

export function clearHarmonyPortalSession(): void {
  if (!harmonyPortal().clearPortalSession()) throw new Error('教务登录状态清理失败，请重试。')
}
// #endif

// #ifdef APP-PLUS || APP-HARMONY
export async function openCampusGrades() {
  // #ifdef APP-PLUS
  if (typeof plus !== 'undefined' && plus.os.name === 'Android') return openAndroidPortalGrades()
  // #endif
  // #ifdef APP-HARMONY
  return openHarmonyPortalGrades()
  // #endif
}

export async function openCampusBalance(service: BalanceService) {
  // #ifdef APP-PLUS
  if (typeof plus !== 'undefined' && plus.os.name === 'Android') return openAndroidBalance(service)
  // #endif
  // #ifdef APP-HARMONY
  return openHarmonyBalance(service)
  // #endif
}

export async function openCampusBus() {
  // #ifdef APP-PLUS
  if (typeof plus !== 'undefined' && plus.os.name === 'Android') return openAndroidBus()
  // #endif
  // #ifdef APP-HARMONY
  return openHarmonyBus()
  // #endif
}
// #endif
