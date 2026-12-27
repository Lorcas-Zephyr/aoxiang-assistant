// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiBrowserDefaults
import ui.feice.mochi.basic.MochiBrowserDismissStyle
import ui.feice.mochi.basic.MochiBrowserExternalPolicy
import ui.feice.mochi.basic.MochiBrowserSheet
import ui.feice.mochi.basic.MochiSheetDetent
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.mochiSheetBackdrop
import ui.feice.mochi.basic.rememberMochiBrowserState
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.DemoPanelsPage
import ui.feice.mochi.demo.common.DemoSettingsSection
import ui.feice.mochi.demo.tr
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.theme.MochiTheme

private const val MochiRepoUrl = "https://github.com/feice11/mochi-compose"
private const val ComposeDocsUrl = "https://developer.android.com/jetpack/compose"
private const val MdnDocsUrl = "https://developer.mozilla.org/zh-CN/"
private const val SandboxBaseUrl = "https://mochi.local/"

private val LargeOnlyDetents = persistentListOf(MochiSheetDetent.Large)
private val MediumAndLargeDetents = persistentListOf(MochiSheetDetent.Medium, MochiSheetDetent.Large)

private val DismissStyleOptions get() = listOf(
    tr("图标", "Icon", "Icono") to MochiBrowserDismissStyle.Close,
    tr("完成") to MochiBrowserDismissStyle.Done,
)

private val DetentModeOptions get() = listOf(
    tr("全屏") to false,
    tr("半屏") to true,
)

private val ExternalPolicyOptions get() = listOf(
    tr("询问") to MochiBrowserExternalPolicy.Ask,
    tr("允许") to MochiBrowserExternalPolicy.Allow,
    tr("仅页内") to MochiBrowserExternalPolicy.Block,
)

/** 内置浏览器 */
@Composable
fun BrowserPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    var dismissStyle by rememberSaveable { mutableStateOf(MochiBrowserDismissStyle.Close) }
    var halfFirst by rememberSaveable { mutableStateOf(false) }
    var externalPolicy by rememberSaveable { mutableStateOf(MochiBrowserExternalPolicy.Ask) }
    var collapseBarsOnScroll by rememberSaveable { mutableStateOf(true) }

    val largeBrowser = rememberMochiBrowserState(
        detents = LargeOnlyDetents,
        initialDetent = MochiSheetDetent.Large,
    )
    val mediumBrowser = rememberMochiBrowserState(
        detents = MediumAndLargeDetents,
        initialDetent = MochiSheetDetent.Medium,
    )
    val activeBrowser = if (halfFirst) mediumBrowser else largeBrowser
    val isDark = MochiTheme.colorScheme.isDark
    val behavior = MochiBrowserDefaults.behavior(
        dismissStyle = dismissStyle,
        externalPolicy = externalPolicy,
        showBottomBar = true,
        collapseBarsOnScroll = collapseBarsOnScroll,
    )

    fun openSandbox(section: String, title: String) {
        activeBrowser.openHtml(
            html = buildSandboxHtml(initialSection = section, isDark = isDark),
            baseUrl = SandboxBaseUrl,
            title = title,
        )
    }

    DemoPanelsPage(entry, modifier.mochiSheetBackdrop(activeBrowser.sheetState)) {
        panel("online") {
            MochiListSection(
                header = tr("在线网页"),
                footer = tr("侧滑先退回上一级网页，退到首页后再关闭面板。"),
            ) {
                MochiListRow(
                    tr("Mochi 开源仓库"),
                    subtitle = "github.com/feice11/mochi-compose",
                    chevron = true,
                    onClick = { activeBrowser.open(MochiRepoUrl) },
                )
                MochiListRow(
                    tr("Android 开发者文档"),
                    subtitle = "developer.android.com/jetpack/compose",
                    chevron = true,
                    onClick = { activeBrowser.open(ComposeDocsUrl) },
                )
                MochiListRow(
                    tr("MDN Web 文档"),
                    subtitle = "developer.mozilla.org",
                    chevron = true,
                    onClick = { activeBrowser.open(MdnDocsUrl) },
                )
            }
        }
        panel("sandbox") {
            MochiListSection(
                header = tr("离线示例"),
                footer = tr("本地网页，离线演示后退、长文滚动和外部链接。"),
            ) {
                MochiListRow(
                    tr("多级页面"),
                    subtitle = tr("连续翻页后用返回手势逐级后退"),
                    chevron = true,
                    onClick = { openSandbox("steps", tr("多级页面（第 1 页）")) },
                )
                MochiListRow(
                    tr("长文阅读"),
                    subtitle = tr("往下读收起底栏，回到顶部后下拉关闭"),
                    chevron = true,
                    onClick = { openSandbox("article", tr("长文阅读")) },
                )
                MochiListRow(
                    tr("唤起外部应用"),
                    subtitle = tr("邮件、电话与第三方链接"),
                    chevron = true,
                    onClick = { openSandbox("schemes", tr("唤起外部应用")) },
                )
            }
        }
        panel("settings") {
            DemoSettingsSection(
                tr("设置"),
                footer = browserConfigFooter(externalPolicy, halfFirst),
            ) {
                Toggles(tr("关闭按钮"), DismissStyleOptions, dismissStyle) { dismissStyle = it }
                Toggles(tr("默认高度"), DetentModeOptions, halfFirst) { halfFirst = it }
                Toggles(tr("外部应用"), ExternalPolicyOptions, externalPolicy) { externalPolicy = it }
                MochiListRow(
                    tr("阅读时自动收起底栏"),
                    trailing = { MochiSwitch(collapseBarsOnScroll, { collapseBarsOnScroll = it }) },
                )
            }
        }
    }

    MochiBrowserSheet(largeBrowser, behavior = behavior)
    MochiBrowserSheet(mediumBrowser, behavior = behavior)
}

private fun browserConfigFooter(policy: MochiBrowserExternalPolicy, halfFirst: Boolean): String {
    val externalText = when (policy) {
        MochiBrowserExternalPolicy.Ask -> tr("打开其他应用前先询问。")
        MochiBrowserExternalPolicy.Allow -> tr("允许网页直接打开其他应用。")
        MochiBrowserExternalPolicy.Block -> tr("外部应用链接一律留在当前页面。")
    }
    val detentText = if (halfFirst) tr("先打开半屏，往上拉可展开到全屏。") else ""
    return "$externalText$detentText"
}

private fun buildSandboxHtml(initialSection: String, isDark: Boolean): String {
    val bg = if (isDark) "#000000" else "#F2F2F7"
    val card = if (isDark) "#1C1C1E" else "#FFFFFF"
    val text = if (isDark) "#F5F5F7" else "#1C1C1E"
    val sub = if (isDark) "#98989F" else "#6C6C70"
    val line = if (isDark) "rgba(255,255,255,0.10)" else "rgba(60,60,67,0.12)"
    val accent = if (isDark) "#0A84FF" else "#007AFF"
    val fill = if (isDark) "#2C2C2E" else "#E9E9EE"
    return """
<!doctype html>
<html lang="zh-CN">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">
<title>多级页面（第 1 页）</title>
<style>
:root{color-scheme:${if (isDark) "dark" else "light"};}
*{box-sizing:border-box;-webkit-tap-highlight-color:transparent;}
body{margin:0;padding:16px 16px 72px;background:$bg;color:$text;font:16px/1.55 -apple-system,system-ui,sans-serif;}
h2{margin:22px 12px 8px;font-size:15px;font-weight:600;color:$sub;}
h2:first-of-type{margin-top:4px;}
.card{background:$card;border-radius:22px;overflow:hidden;}
.pad{padding:16px;}
.pill{display:inline-block;padding:4px 10px;border-radius:999px;background:$fill;color:$accent;font-size:13px;font-weight:600;}
.title{margin:10px 0 4px;font-size:20px;font-weight:700;}
.meta{margin:0;color:$sub;font-size:14px;word-break:break-all;}
.btns{display:flex;gap:8px;flex-wrap:wrap;margin-top:14px;}
button,.btn{
  appearance:none;border:0;border-radius:999px;padding:10px 16px;
  font:600 14px/1.2 inherit;cursor:pointer;text-decoration:none;
}
.primary{background:$accent;color:#FFFFFF;}
.tonal{background:$fill;color:$text;}
.row{
  display:flex;align-items:center;justify-content:space-between;gap:12px;width:100%;
  padding:14px 16px;background:none;border:0;border-top:0.5px solid $line;
  color:$text;text-decoration:none;text-align:left;font:16px/1.35 inherit;
}
.row:first-child{border-top:0;}
.row span{color:$sub;font-size:14px;flex-shrink:0;}
.article p{margin:0 0 16px;color:$text;font-size:16px;line-height:1.7;}
.article h3{margin:20px 0 8px;font-size:17px;}
</style>
</head>
<body id="top">
<h2 id="steps">多级页面</h2>
<div class="card pad">
  <span class="pill" id="step-badge">第 1 页</span>
  <div class="title" id="step-title">第 1 页</div>
  <p class="meta" id="step-desc">进入下一页后，用返回手势或底栏按钮退回上一页。</p>
  <p class="meta" id="step-url" style="margin-top:6px;">路径：/page-1</p>
  <div class="btns">
    <button type="button" class="primary" id="next-btn" onclick="nextStep()">前往第 2 页</button>
    <button type="button" class="tonal" onclick="goStep(1)">第 1 页</button>
    <button type="button" class="tonal" onclick="goStep(2)">第 2 页</button>
    <button type="button" class="tonal" onclick="goStep(3)">第 3 页</button>
  </div>
</div>

<h2>页内跳转与新窗口</h2>
<div class="card">
  <a class="row" href="#article">跳到下方长文<span>#article</span></a>
  <a class="row" href="#schemes">跳到外部链接<span>#schemes</span></a>
  <a class="row" href="$ComposeDocsUrl" target="_blank" rel="noopener">打开新窗口链接<span>当前面板</span></a>
  <button type="button" class="row" onclick="window.open('$MochiRepoUrl','_blank')">脚本打开新窗口<span>当前面板</span></button>
</div>

<h2 id="schemes">外部链接</h2>
<div class="card">
  <a class="row" href="mailto:hello@example.com">发送邮件<span>mailto</span></a>
  <a class="row" href="tel:10000">拨打电话<span>tel</span></a>
  <a class="row" href="bilibili://video/1">打开第三方应用<span>bilibili</span></a>
</div>

<h2 id="article">山居秋日札记</h2>
<div class="card pad article">
  <h3>清晨</h3>
  <p>山里的雾散得慢，七点钟推开木窗，院子里的柿子树叶上还挂着露水。沿着石板路往溪边走十分钟，就能听见水声从竹林后面传出来。</p>
  <h3>午后</h3>
  <p>太阳升到屋脊正上方时，廊下的风变得干爽。把前几天晒好的桂花收进玻璃罐里，泡一壶热茶，坐在台阶上翻完半本旧游记，不知不觉就到了傍晚。</p>
  <h3>入夜</h3>
  <p>山谷里没有路灯，天黑以后星空格外清楚。向下滑动阅读正文时底栏会自动收起；往上回看或滚到底部时，底栏会重新出现。回到页面顶部继续往下拉，就能关掉整个面板。</p>
  <div class="btns"><a class="btn tonal" href="#top">回到顶部</a></div>
</div>

<script>
const steps = {
  1: { title: '第 1 页', desc: '进入下一页后，用返回手势或底栏按钮退回上一页。', next: 2 },
  2: { title: '第 2 页', desc: '现在侧滑返回会先回到第 1 页，不会直接关掉面板。', next: 3 },
  3: { title: '第 3 页', desc: '连续后退两次可依次回到第 2 页和第 1 页。', next: 1 }
};
let current = 1;
function render(step) {
  current = steps[step] ? step : 1;
  const info = steps[current];
  document.title = '多级页面（第 ' + current + ' 页）';
  document.getElementById('step-badge').textContent = '第 ' + current + ' 页';
  document.getElementById('step-title').textContent = info.title;
  document.getElementById('step-desc').textContent = info.desc;
  document.getElementById('step-url').textContent = '路径：' + location.pathname + location.hash;
  document.getElementById('next-btn').textContent = current < 3 ? ('前往第 ' + info.next + ' 页') : '再进第 1 页';
}
function goStep(step) {
  history.pushState({ step: step }, '', '/page-' + step);
  render(step);
}
function nextStep() { goStep(steps[current].next); }
window.addEventListener('popstate', function(e) {
  const s = (e.state && e.state.step) ? e.state.step : 1;
  render(s);
});
window.addEventListener('hashchange', function() { render(current); });
history.replaceState({ step: 1 }, '', '/page-1');
render(1);
const target = '$initialSection';
if (target && target !== 'steps') {
  window.addEventListener('DOMContentLoaded', function() {
    const el = document.getElementById(target);
    if (el) el.scrollIntoView();
  });
}
</script>
</body>
</html>
    """.trimIndent()
}
