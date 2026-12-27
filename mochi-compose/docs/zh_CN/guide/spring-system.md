# Mochi 弹簧系统

[指南](../../../README.zh-CN.md#指南)  /  [English](../../guide/spring-system.md)

让手指决定拖动时的位置，让松手速度决定弹回时的起步。控件在运动中改目标时，保留此刻的位置和速度。应用和组件库共用 `ui.feice.mochi.anim`。

## 选择驱动方式

| 场景 | 用法 |
| --- | --- |
| 一个属性随布尔值变化 | 用 `animateFloatAsState` 配合 `MochiMotionTokens` |
| 需要反向、手势交接、速度形变或脉冲 | 用 `remember { MochiSpringState(initialValue) }`，每个独立自由度一份 |
| 多个属性同时起落 | 共用一个状态，按各自的起点与终点换算。跨组件用 `ProvideMochiTransition` 传递同一套规格 |
| 二维目标每帧变化 | 用 `MochiFollowSpring`。拖动中的主体直接跟手，跟随弹簧留给被牵引的元素 |
| 多块玻璃融开、收回 | 用 `MochiGlassGroupState.bloom`，保留每块的位置、宽高和速度 |
| 颜色、语义计时、循环 | 色板、长按确认、笔迹、进度指示器和光标保留各自的时间规则 |

`MochiSpringState` 复用 Compose 的 `Animatable`。它保存最后一帧速度，供下一个协程接手。普通属性只需声明目标。需要交接手势时再持有状态。

## 选档

| 档位 | 周期（秒） | 阻尼比 | 使用位置 |
| --- | ---: | ---: | --- |
| `Page` | 0.42 | 1.00 | 整页移动、不宜露底的容器 |
| `Present` | 0.42 | 0.86 | 面板展开 |
| `Pop` | 0.36 | 0.78 | 气泡和一般小浮层 |
| `Control` | 0.34 | 0.86 | 滑块换档、控件移动 |
| `Settle` | 0.28 | 1.00 | 收起、布局高度、精确落位 |
| `QuickSettle` | 0.16 | 1.00 | 短距离退场、菜单内容快速收束 |
| `Bounce` | 0.34 | 0.55 | 选中反馈、弹性分离 |
| `PressDown` / `PressRelease` | 0.22 / 0.38 | 0.62 | 按下、松开 |

周期控制响应速度，不保证在该秒数结束。质量取 1 时，刚度为 `(2π / response)²`。阻尼比低于 1 时可以越过目标，等于 1 时从静止出发单调接近目标。即使是临界阻尼，过大的初速度也可能带来越界。只在输出端约束透明度、裁剪、半径和业务值，保留空间弹簧的真实位移。

应用要自定义手感时可选 `MochiSprings.snappy<Float>()` 等[弹簧预设](content-transitions.md)，或使用 `MochiTheme.motionScheme`。组件内部优先复用上表。确有独立物理依据的专用模型需写明单位、来源和边界。

## 中途折返

```kotlin
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.MochiSpringState
import ui.feice.mochi.anim.mochiReduceMotion

@Composable
fun SlidingThumb(on: Boolean, travelPx: Float, modifier: Modifier = Modifier) {
    val progress = remember { MochiSpringState(if (on) 1f else 0f) }
    val reduce = mochiReduceMotion()
    LaunchedEffect(on, reduce) {
        val target = if (on) 1f else 0f
        if (reduce) progress.snapTo(target)
        else progress.animateTo(target, MochiMotionTokens.Control)
    }
    Box(modifier.graphicsLayer { translationX = progress.value * travelPx })
}
```

切换 `on` 会取消旧协程。保持同一份状态，`animateTo` 默认继承速度。显式传 `initialVelocity = 0f` 会从静止起步。示例可在[形变页的勿扰开关](../../../example/src/commonMain/kotlin/ui/feice/mochi/demo/pages/ElasticPage.kt)连续点按观察。

## 交互规范

1. **拖动和松手。** 拖动中调用 `snapTo(position)` 接管并清零旧速度。松手调用 `animateTo(end, initialVelocity = vxPxPerSecond / travelPx)`。此例的进度范围为 0 到 1，行程须为正，反向布局按实际移动方向换算符号。若状态本身是像素，直接传像素每秒。
2. **单次反馈。** 在事件协程调用 `scale.pulse(restValue = 1f, amplitude = -0.2f)`。从静止出发先缩到约 0.8，再越过 1 并收敛。重复触发保持位置连续，新的冲量重设速度。减弱动态效果时跳过脉冲。
3. **形变与显影。** 用速度或两个弹簧的相对位移表达拉伸。共享顶栏让内侧追随外侧，[选择列表](../components/dropdown.md)按实际经过的时间分别计算展开和收起的弹簧曲线，托盘、圆角和水滴共用同一个时钟。校准峰值时同时检查出现顺序和幅度，避免把不同动作压到同一帧。内容可独立使用 `Fade` / `FadeOut`，或从有界的效果通道取值。避免回弹时旧内容重现。
4. **生命周期。** 只在首次进入时设置起点。结束清理放在正常返回之后，取消的旧任务不得复位新动画。等待多根弹簧时用 `coroutineScope`，不要按预估时长移除图层。系统动画倍率为零时状态直接落位。应用级开关通过 `mochiReduceMotion()` 接入。
5. **性能。** 优先在放置、图层或绘制阶段读值。自定义多轴模拟由同一帧回调按实际时间推进，积分分小步，绘制只读。不要用采样帧序号反查位置，也不要给正在跟手的位移再套一层平滑。

## 提交前验证

覆盖快速切换、按住中途接手、松手后反向、关闭动画、低帧率与高刷新率。检查峰值、回摆、速度方向、精确终点和任务退出。验证截图时同时观察第一帧、最大形变、折返与落定帧。

```shell
./gradlew :mochi-compose:testDebugUnitTest --tests "*MochiSpringStateTest" --tests "*GlassGroupMotionTest" --tests "*SharedBarMotionTest" --tests "*DropdownMorphTest" --tests "*SubmenuCloseAnimationTest"
```
