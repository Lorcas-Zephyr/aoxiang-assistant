import { common } from '@kit.AbilityKit'
import { BuilderNode, UIContext } from '@kit.ArkUI'
import { webview } from '@kit.ArkWeb'
import { pollScript } from './cardData'

const SCHOOL = /^https:\/\/(?:[a-z0-9-]+\.)*nwpu\.edu\.cn(?::443)?(?:[/?#]|$)/i
const NETWORK = /^https:\/\/zizhu\.nwpu\.edu\.cn:8900(?:[/?#]|$)/i

class Page {
  controller: webview.WebviewController = new webview.WebviewController()
  url: string
  network: boolean
  constructor(target: string) {
    this.network = target === 'networkFee'
    if (this.network) this.url = 'https://zizhu.nwpu.edu.cn:8900/home'
    else if (target === 'electricity') {
      this.url = 'https://yktapp.nwpu.edu.cn/berserker-auth/cas/login/supwisdom?targetUrl=https%3A%2F%2Fyktapp.nwpu.edu.cn%2Fplat'
    } else if (target === 'grades') this.url = 'https://jwxt.nwpu.edu.cn/student/for-std/grade/sheet/'
    else this.url = 'https://jwxt.nwpu.edu.cn/student/for-std/course-table'
  }
}

@Builder
function campusPage(page: Page) {
  Web({ src:page.url, controller:page.controller })
    .width(360).height(640)
    .fileAccess(false).enableAutoFill(false).domStorageAccess(true).mixedMode(MixedMode.None)
    .onControllerAttached(() => page.controller.onActive())
    .onLoadIntercept(event => event.data.isMainFrame() &&
      !(page.network ? NETWORK : SCHOOL).test(event.data.getRequestUrl()))
    .onSslErrorEventReceive(event => event.handler.handleCancel())
}

// A form extension has no window. Use the app's ArkWeb session without
// launching a UIAbility, reading a password or answering login challenges.
let users = 0
let ui: UIContext | undefined
export async function readPortalCard(context: common.ExtensionContext, target: string, deadline: number): Promise<string> {
  if (!ui) {
    webview.WebviewController.initializeWebEngine()
    ui = UIContext.createUIContextWithoutWindow(context)
  }
  if (!ui) throw new Error('No card context')
  const node = new BuilderNode<[Page]>(ui)
  users++
  let stopped = false
  let timer = -1
  try {
    const page = new Page(target)
    node.build(wrapBuilder(campusPage), page)
    const script = pollScript(target)
    const poll = async (): Promise<string> => {
      while (!stopped) {
        await new Promise<void>(resolve => setTimeout(resolve, 350))
        if (stopped) break
        let raw = ''
        try {
          raw = await page.controller.runJavaScript(script)
        } catch {
          // A redirect may detach the document between polls.
          continue
        }
        if (raw && raw !== 'null' && raw !== '""') {
          const result = JSON.parse(raw) as string
          if (typeof result === 'string' && result.length <= 1200000) return result
        }
      }
      return ''
    }
    const timeout = new Promise<string>(resolve => {
      timer = setTimeout(() => resolve(''), Math.max(1, deadline - Date.now()))
    })
    return await Promise.race([poll(), timeout])
  } finally {
    stopped = true
    clearTimeout(timer)
    node.dispose()
    if (--users === 0) {
      UIContext.destroyUIContextWithoutWindow()
      ui = undefined
    }
  }
}
