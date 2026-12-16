export function openLink(url) {
  if (!/^https:\/\/(github\.com|gitcode\.com)\//i.test(url)) return
  // #ifdef APP-HARMONY
  harmonyCommand('open',url).catch(()=>uni.setClipboardData({data:url}))
  // #endif
  // #ifdef H5
  window.open(url, '_blank', 'noopener')
  // #endif
  // #ifdef APP-PLUS
  plus.runtime.openURL(url)
  // #endif
}

// #ifdef APP-HARMONY
import { campusCommand } from '@/uni_modules/ao-campus'
// #endif
export function harmonyCommand(action, value='') {
  return new Promise((resolve,reject) => {
    // #ifdef APP-HARMONY
    campusCommand(action,value,(ok,result)=>ok?resolve(result):reject(new Error(result)))
    // #endif
    // #ifndef APP-HARMONY
    reject(new Error('当前平台不支持'))
    // #endif
  })
}
