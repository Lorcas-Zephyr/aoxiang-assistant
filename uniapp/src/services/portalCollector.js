import examSource from '../../../src/model/portal-exams.js?raw'
import apiSource from '../assets/api_collect.js?raw'
import pageTemplate from '../assets/auto_collect.js?raw'
import webviewSdk from '../assets/uni.webview.1.5.8.js?raw'
import { collectorSource } from './collectorSource.js'
import { missingGrades } from './syncDiff.js'
import { parsePortalResult } from './portalParsers.js'

const apiTemplate = apiSource.replace('__collectCampusExams__', () => examSource)
export const PORTAL_ENTRY = {
  grades: 'https://jwxt.nwpu.edu.cn/student/sso-login',
  schedule: 'https://jwxt.nwpu.edu.cn/student/sso-login',
  electricity: 'https://yktapp.nwpu.edu.cn/berserker-auth/cas/login/supwisdom?targetUrl=https%3A%2F%2Fyktapp.nwpu.edu.cn%2Fplat',
  bus: 'https://hq-bus.nwpu.edu.cn/h5/',
  networkFee: 'https://zizhu.nwpu.edu.cn:8900/home',
}

let active = null
let sequence = 0
let harmonyHost = null

export function registerHarmonyPortalHost(host) {
  harmonyHost = host
}

// The classroom page keeps one authenticated WebView for its read-only queries.
export function openClassroomHost(url, receive, cancel) {
  if (active || !harmonyHost) throw new Error('校园服务窗口忙，请稍后重试')
  const id = 'rooms-' + ++sequence
  const host = harmonyHost
  function close() {
    if (active?.id !== id) return
    active = null
    host.close()
  }
  active = { id, cancel }
  host.start({
    id, url, visible: false,
    onMessage: raw => { if (active?.id === id) receive(messageValue(raw)) },
    onError: () => cancel('学校页面加载失败'),
    onClose: () => cancel(),
  })
  return {
    poll: script => host.evalJS(bridgeScript(script, true)),
    show: host.show, hide: host.hide, close,
  }
}

function appRuntime() {
  return typeof plus !== 'undefined' && plus.webview && typeof plus.webview.create === 'function'
}

function bridgeScript(source, harmony = false) {
  const dispatch = harmony
    ? `try{const data={__aoxiangPortal:String(value)};if(typeof window.__uniapp_x_?.postMessage==='function'){window.__uniapp_x_.postMessage(JSON.stringify({data}));return}if(!window.uni||!window.uni.postMessage)(0,eval)(${JSON.stringify(webviewSdk)});window.uni.postMessage({data})}catch(ignored){}`
    : `try{const parent=plus.webview.currentWebview().opener();if(parent)parent.evalJS('globalThis.__aoxiangPortalDispatch('+JSON.stringify(String(value))+')')}catch(ignored){}`
  return `(function(){function send(value){${dispatch}}let output;try{output=(0,eval)(${JSON.stringify(source)});}catch(error){output=JSON.stringify({phase:'target_error',message:String(error&&error.message||error)});}Promise.resolve(output).then(send,function(error){send(JSON.stringify({phase:'target_error',message:String(error&&error.message||error)}));});})()`
}

function messageValue(input) {
  let value = input
  for (let depth = 0; depth < 6; depth++) {
    if (typeof value === 'string') {
      try { value = JSON.parse(value); continue } catch (_) { return value }
    }
    if (!value || typeof value !== 'object') return value
    if (typeof value.phase === 'string') return value
    if (Object.prototype.hasOwnProperty.call(value, '__aoxiangPortal')) return value.__aoxiangPortal
    if (Object.prototype.hasOwnProperty.call(value, 'arg')) { value = value.arg; continue }
    if (Object.prototype.hasOwnProperty.call(value, 'detail')) { value = value.detail; continue }
    if (Object.prototype.hasOwnProperty.call(value, 'data')) { value = value.data; continue }
    if (Array.isArray(value) && value.length) { value = value[value.length - 1]; continue }
    return value
  }
  return value
}

export function startPortalCollection({ target, state, onStatus, onResult, automatic = false, studentId = '' }) {
  if (!PORTAL_ENTRY[target]) throw new Error('未知同步类型')
  const nativeApp = appRuntime()
  if (!nativeApp && !harmonyHost) throw new Error('当前运行环境不支持校内网页同步')
  if (active) throw new Error('已有同步任务正在运行')

  const id = `aoxiang-portal-${++sequence}`
  const busNo = studentId || state.profile.studentId || state.bus.no || ''
  const webPreference = {
    grades: 'showGradeCollectionWeb', schedule: 'showScheduleCollectionWeb',
    electricity: 'showElectricityCollectionWeb', bus: 'showBusCollectionWeb',
    networkFee: 'showNetworkFeeCollectionWeb',
  }[target]
  const showBrowser = !automatic && Boolean(state.preferences?.[webPreference])
  let stage = 'api'
  let pollTimer = null
  let timeoutTimer = null
  let done = false
  let pendingGrades = null
  let portraitTimer, pageReadyAt = 0, loginVisible = showBrowser
  let lastNavigationAt = 0
  let webview

  const cleanup = () => {
    if (done) return
    done = true
    clearInterval(pollTimer)
    clearTimeout(timeoutTimer)
    clearTimeout(portraitTimer)
    if (nativeApp) {
      try { delete globalThis.__aoxiangPortalDispatch } catch (_) { globalThis.__aoxiangPortalDispatch = undefined }
      try { webview?.close('none') } catch (_) {}
    } else {
      try { webview?.close?.() } catch (_) {}
    }
    if (active?.id === id) active = null
  }
  const finish = (error, value) => {
    if (done) return
    cleanup()
    if (error) onStatus?.(error.message || '同步失败')
    onResult?.(error, value)
  }
  const reopenForLogin = () => {
    if (done) return
    if (automatic) return finish(new Error('需要校园认证'))
    if (!loginVisible) {
      webview?.setStyle?.({ top: '0px', left: '0px', width: '100%', height: '100%' })
      webview?.show?.('slide-in-right', 180)
      loginVisible = true
    }
    onStatus?.('请完成校园统一认证')
  }

  const handleRaw = (raw) => {
    if (done) return
    raw = messageValue(raw)
    let payload
    try { payload = typeof raw === 'string' ? JSON.parse(raw) : raw } catch (_) { return }
    if (!payload?.phase) return
    const phase = payload.phase
    if (pendingGrades) {
      if (phase === 'portrait_data' && payload.gpa != null && Number.isFinite(+payload.gpa)) {
        finish(null, { ...pendingGrades, gpa: Number(payload.gpa) })
      }
      return
    }
    if (phase === 'api_unavailable' || phase === 'target_error') {
      if (target === 'bus' && phase === 'target_error') return finish(new Error(payload.message || '校车更新失败'))
      if (stage === 'api') stage = 'page'
      else if (phase === 'target_error') finish(new Error(payload.message || '读取失败'))
      return
    }
    if (['credentials_pending', 'credentials_required', 'credentials_error', 'interactive_login', 'sms_required', 'sms_error'].includes(phase)) return reopenForLogin()
    if (['page', 'clicked', 'credentials_valid'].includes(phase)) stage = 'api'
    if (phase === 'account_locked') return finish(new Error(payload.message || '账号已锁定'))
    try {
      const result = parsePortalResult(target, payload, !nativeApp)
      if (!result) return
      if (target === 'grades') {
        if (result.pageOnly) {
          // The grade table fills incrementally. Don't replace the transcript with one term.
          if (!pageReadyAt) pageReadyAt = Date.now() + 4500
          if (Date.now() < pageReadyAt || !result.grades.length) return
          if (missingGrades(state.grades, result.grades)) return finish(new Error('成绩数据暂不完整'))
        }
        if (result.gpa == null) {
          pendingGrades = result
          portraitTimer = setTimeout(() => finish(null, result), 9000)
          stage = 'page'
          lastNavigationAt = Date.now()
          onStatus?.('正在读取 GPA')
          webview.loadURL('https://jwxt.nwpu.edu.cn/student/for-std/student-portrait')
          return
        }
      }
      finish(null, result)
    } catch (error) {
      if (pendingGrades) finish(null, pendingGrades)
      else finish(error)
    }
  }

  const onLoaded = () => {
    if (done) return
    if (!pendingGrades) stage = 'api'
    if (pollTimer) return
    onStatus?.(`正在更新${({grades:'成绩',schedule:'课表',electricity:'电费',networkFee:'网费',bus:'校车'})[target]||'数据'}`)
    const poll = () => {
      if (done) return
      const allowNavigation = Date.now() - lastNavigationAt > 1600
      if (target === 'networkFee') {
        const networkScript = `JSON.stringify((function(){var t=String(document.body&&document.body.innerText||'').replace(/\\s+/g,' ');var m=t.match(/(?:账户总余额|账户余额|可用余额|总余额)\\s*[：:]?\\s*(?:¥|￥)?\\s*(-?\\d+(?:\\.\\d{1,2})?)/);if(!m&&document.querySelector('input[type=password]'))return {phase:'credentials_pending'};return m?{phase:'network_fee_data',balance:Number(m[1])}:{phase:'waiting'};})())`
        webview.evalJS(bridgeScript(networkScript, !nativeApp))
        return
      }
      const source = collectorSource(stage === 'api' ? apiTemplate : pageTemplate, target, allowNavigation, busNo, !state.profile.name, !nativeApp)
      webview.evalJS(bridgeScript(source, !nativeApp))
    }
    pollTimer = setInterval(poll, 850)
    poll()
  }

  if (nativeApp) {
    globalThis.__aoxiangPortalDispatch = handleRaw
    const styles = automatic || !showBrowser
      ? { top: '-1500px', left: '-1500px', width: '1px', height: '1px', background: '#fff', cachemode: 'default' }
      : { top: '0px', left: '0px', width: '100%', height: '100%', background: '#fff', cachemode: 'default' }
    webview = plus.webview.create(PORTAL_ENTRY[target], id, styles)
    active = { id, webview, cancel: () => finish(new Error('已取消')) }
    webview.addEventListener('loaded', onLoaded)
    webview.addEventListener('close', () => { if (!done) finish(new Error('同步已关闭')) })
    webview.show(showBrowser ? 'slide-in-right' : 'none', showBrowser ? 180 : 0)
  } else {
    webview = {
      evalJS: (script) => harmonyHost?.evalJS?.(script),
      loadURL: (url) => { stage = 'page'; harmonyHost?.loadURL?.(url) },
      show: () => harmonyHost?.show?.(),
      close: () => harmonyHost?.close?.(),
    }
    active = { id, cancel: () => finish(new Error('已取消')) }
    harmonyHost.start({
      id, url: PORTAL_ENTRY[target], visible: showBrowser,
      onLoaded, onMessage: handleRaw,
      onClose: () => { if (!done) finish(new Error('同步已关闭')) },
      onError: () => pendingGrades ? finish(null, pendingGrades) : finish(new Error('校内页面加载失败')),
    })
  }

  if (!done) timeoutTimer = setTimeout(() => finish(new Error('同步超时')), automatic ? 45_000 : 180_000)
  return { cancel: () => finish(new Error('已取消')) }
}

export function cancelPortalCollection() {
  active?.cancel?.()
}

export function hasActivePortalCollection() {
  return Boolean(active)
}

export function supportsHiddenPortalCollection() {
  return appRuntime()
}

export function portalEntryAvailable() {
  return appRuntime() || Boolean(harmonyHost)
}

export function readNetworkFeeFromPageText(value) {
  const body = String(value || '')
  const match = body.match(/(?:账户总余额|账户余额|可用余额|总余额)\s*[：:]?\s*(?:¥|￥)?\s*(-?\d+(?:\.\d{1,2})?)/)
  const balance = match ? Number(match[1]) : null
  return Number.isFinite(balance) ? balance : null
}
