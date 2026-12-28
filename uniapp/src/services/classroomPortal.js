import { nativeShell, sendNative } from './androidShell.js'
import { classroomUrl } from './idleClassroom.js'
// #ifdef APP-HARMONY
import querySource from '../static/idleQuery.js?raw'
import { openClassroomHost } from './portalCollector.js'
import { harmonyCommand } from './platform.js'
// #endif

export function openOfficialClassroom() {
  if (nativeShell) return sendNative('classroomSite')
  // #ifdef APP-HARMONY
  return harmonyCommand('open', classroomUrl).catch(() => uni.setClipboardData({ data: classroomUrl }))
  // #endif
  // #ifdef H5
  window.open(classroomUrl, '_blank', 'noopener')
  // #endif
  // #ifdef APP-PLUS
  plus.runtime.openURL(classroomUrl)
  // #endif
}

export function supportsClassrooms() {
  // #ifdef APP-HARMONY
  return true
  // #endif
  return nativeShell
}

let serial = 0
export function classroomPortal() {
  let host, pending, timer, deadline, loginVisible = false
  function finish(error, data) {
    clearInterval(timer)
    clearTimeout(deadline)
    const current = pending
    pending = null
    if (loginVisible) host?.hide()
    loginVisible = false
    if (error) current?.reject(new Error(error))
    else current?.resolve(data)
  }
  function close(reason = '已取消查询') {
    finish(reason)
    host?.close()
    host = null
  }
  function receive(raw) {
    if (!pending) return
    let message = raw
    try { if (typeof raw === 'string') message = JSON.parse(raw) } catch { return }
    if (!message || message.id !== pending.id) return
    switch (message.phase) {
      case 'login':
        if (!loginVisible) {
          loginVisible = true
          host.show()
          clearTimeout(deadline)
          deadline = setTimeout(() => close('校园认证超时，请重试'), 180000)
        }
        break
      case 'rooms': finish('', message.data); break
      case 'expired': close('校园认证已失效，请重新连接'); break
      case 'failed': close('学校服务暂时无法查询，请重试或查看官方页面'); break
    }
  }
  function connect() {
    if (nativeShell) {
      const cancel = () => close()
      uni.$on('classroomResult', receive)
      uni.$on('classroomCancel', cancel)
      sendNative('classroomOpen')
      return {
        poll: json => sendNative('classroomQuery', json),
        show: () => sendNative('classroomShow'),
        hide: () => sendNative('classroomHide'),
        close: () => {
          uni.$off('classroomResult', receive)
          uni.$off('classroomCancel', cancel)
          sendNative('classroomClose')
        },
      }
    }
    // #ifdef APP-HARMONY
    const portal = openClassroomHost(classroomUrl, receive, close)
    return {...portal, poll: json => portal.poll(querySource + '(' + json + ')')}
    // #endif
    throw new Error('请在客户端内查询')
  }
  function request(query) {
    if (pending) finish('已切换查询条件')
    return new Promise((resolve,reject) => {
      if (!host) host = connect()
      const id = ++serial
      const json = JSON.stringify({...query, id})
      pending = {id, resolve, reject}
      const poll = () => host.poll(json)
      timer = setInterval(poll, 550)
      deadline = setTimeout(() => close('连接学校服务超时，请重试或查看官方页面'), 35000)
      poll()
    })
  }
  return {request, close, cancelLogin() {
    if (!loginVisible) return false
    close()
    return true
  }}
}
