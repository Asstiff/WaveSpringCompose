# WaveAnimation

WaveAnimation 是 [Wave](https://github.com/jtrivedi/Wave) 的非官方 Kotlin / Jetpack Compose 移植版。原版 Wave 由 [Janum Trivedi](https://github.com/jtrivedi) 创建，是一个面向 iOS、iPadOS 和 macOS 的弹簧动画引擎；本仓库把其中和平台无关的弹簧模型、速度保留、目标重定向和常用数值工具移植到 Android Compose。

这个项目不是原作者维护的官方版本，也不代表原作者对本移植版背书。原版 Wave 使用 MIT License，本仓库保留原版权声明，并把移植代码也按 MIT License 发布。详见 [LICENSE.md](./LICENSE.md) 和 [NOTICE.md](./NOTICE.md)。

## 移植范围

已移植或改写：

- `Spring` 的 `dampingRatio + response` / `dampingRatio + stiffness` 参数模型；
- 弹簧力、阻尼力、速度更新和收敛时间估算；
- retargeting 的核心行为：目标变化时保留当前速度，继续转向新目标；
- `rubberband`、`project`、`mapRange`、`clip` 等数学工具；
- `Float`、`Offset`、`Size`、`Rect`、`Color`、`Dp`、`DpOffset`、`IntOffset` 的向量化插值；
- Compose 声明式 API：`waveAnimate*AsState`；
- Compose 命令式 API：`WaveAnimatable`。

没有移植：

- Swift Package、UIKit、AppKit、SwiftUI 接入层；
- 原版的 block-based `Wave.animate { ... }`；
- `UIView.animator` / `CALayer.animator` 属性代理；
- `CADisplayLink` / `CVDisplayLink` 驱动器；
- 原版 sample app、logo、gif 和文档站点。

更细的差异见 [docs/original-wave-comparison.md](./docs/original-wave-comparison.md)。

## 接入方式

当前仓库是一个独立 Android library。推荐作为相邻工程接入：

```kotlin
// settings.gradle.kts of your app
includeBuild("../WaveAnimation")
```

然后在 app 模块中依赖：

```kotlin
dependencies {
    implementation("com.upuaut.waveanimation:waveanimation:0.1.0")
}
```

如果暂时不使用 composite build，也可以直接复制 `waveanimation/src/main/java/com/upuaut/waveanimation` 到现有项目。复制源码时请同时保留 [LICENSE.md](./LICENSE.md) 或至少保留原 MIT 版权与许可声明。

常用 import：

```kotlin
import com.upuaut.waveanimation.Spring
import com.upuaut.waveanimation.WaveAnimationEvent
import com.upuaut.waveanimation.WaveSpringConst
import com.upuaut.waveanimation.waveAnimateFloatAsState
import com.upuaut.waveanimation.rememberWaveAnimatable
```

## 首选用法：声明式 Compose 动画

大部分 UI 状态建议直接使用 `waveAnimate*AsState`。它的形态接近 Compose 官方 `animate*AsState`，但内部使用 Wave 风格的弹簧和速度重定向。

```kotlin
@Composable
fun FadingTitle(visible: Boolean) {
    val alpha by waveAnimateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        dampingRatio = WaveSpringConst.DampingRatioNoBouncy,
        stiffness = WaveSpringConst.StiffnessMediumLow
    )

    Text(
        text = "WaveAnimation",
        modifier = Modifier.graphicsLayer { this.alpha = alpha }
    )
}
```

从 Compose 官方弹簧迁移时，通常只需要把 `animate*AsState` 换成 `waveAnimate*AsState`，把 stiffness 常量换成 `WaveSpringConst`：

```kotlin
// Before
val offset by animateDpAsState(
    targetValue = target,
    animationSpec = spring(dampingRatio = 0.75f, stiffness = 400f)
)

// After
val offset by waveAnimateDpAsState(
    targetValue = target,
    dampingRatio = 0.75f,
    stiffness = 400f
)
```

需要区分“真正完成”和“被新目标接管”时，使用 `eventListener`。`finishedListener` 只在最终稳定时触发；`eventListener` 会收到 `Finished` 和 `Retargeted`：

```kotlin
val x by waveAnimateDpAsState(
    targetValue = selectedTabLeft,
    dampingRatio = 0.82f,
    stiffness = WaveSpringConst.StiffnessMediumLow,
    eventListener = { event ->
        when (event) {
            is WaveAnimationEvent.Finished -> Unit
            is WaveAnimationEvent.Retargeted -> {
                // event.from 是上一段未完成动画的旧目标，event.to 是新目标。
            }
        }
    }
)
```

## 进阶用法：命令式 WaveAnimatable

`WaveAnimatable` 适合手势释放、串行动画、外部协程控制、注入初速度等场景。

```kotlin
@Composable
fun DragReturnBox(target: Offset, releaseVelocity: Offset?) {
    val offset = rememberWaveAnimatable(Offset.Zero)

    LaunchedEffect(target, releaseVelocity) {
        offset.animateTo(
            target = target,
            spring = Spring.DefaultInteractive,
            initialVelocity = releaseVelocity
        )
    }

    Box(
        Modifier
            .offset { IntOffset(offset.value.x.roundToInt(), offset.value.y.roundToInt()) }
            .size(64.dp)
    )
}
```

## 推荐绑定方式

为了更接近原版 Wave 的属性动画体验，优先把动画值绑定到 `graphicsLayer`。这类属性通常不触发布局重算，适合位移、缩放、透明度、旋转：

```kotlin
val offset by waveAnimateOffsetAsState(targetValue = targetOffset)
val scale by waveAnimateFloatAsState(targetValue = if (pressed) 0.96f else 1f)

Box(
    Modifier.graphicsLayer {
        translationX = offset.x
        translationY = offset.y
        scaleX = scale
        scaleY = scale
    }
)
```

需要真实改变布局尺寸或位置时，再把动画值绑定到 `Modifier.size`、`Modifier.padding`、`Modifier.offset { ... }` 等布局相关 modifier。`IntOffset` 会按像素取整，适合布局偏移；如果想要更连续的视觉位移，优先使用 `Offset` + `graphicsLayer.translationX/Y`。

手势速度建议使用像素单位的 `Offset`，直接传给 `initialVelocity`。如果业务状态是 `Dp`，先明确速度单位再转换，避免 dp/s 和 px/s 混用导致手感不一致。

## 参数建议

- 页面级状态切换：`waveSpringResponse(dampingRatio = 1f, response = 0.6f..0.9f)`。
- 手势释放、拖拽回弹：`Spring.DefaultInteractive`。
- 局部组件反馈：`waveSpring(dampingRatio = 0.8f, stiffness = 1500f)`。
- 大范围慢移动：`waveSpring(dampingRatio = 1f, stiffness = 200f..400f)`。
- 无动画降级：`Spring.DefaultNonAnimated` 或 `AnimationMode.NonAnimated`。

优先调 `dampingRatio` 和 `response`。`response` 越小，动画越快；`dampingRatio < 1` 会有回弹；`dampingRatio = 1` 接近不过冲。

## 支持类型

内置支持：

- `Float`
- `Offset`
- `Size`
- `Rect`
- `Color`
- `Dp`
- `DpOffset`
- `IntOffset`

自定义类型需要实现 `WaveVectorConverter<T>`：

```kotlin
data class ScaleAlpha(val scale: Float, val alpha: Float)

object ScaleAlphaConverter : WaveVectorConverter<ScaleAlpha> {
    override val dimensions = 2

    override fun toVector(value: ScaleAlpha, dest: FloatArray) {
        dest[0] = value.scale
        dest[1] = value.alpha
    }

    override fun fromVector(vector: FloatArray): ScaleAlpha =
        ScaleAlpha(scale = vector[0], alpha = vector[1])
}
```

## 开发验证

```bash
ANDROID_HOME=/path/to/android-sdk ./gradlew :waveanimation:compileDebugKotlin
```

源码入口：

- `Spring.kt`：弹簧参数模型与 `response/stiffness` 换算。
- `WaveAnimation.kt`：核心 `WaveAnimatable`、向量转换器、动画事件。
- `WaveCompose.kt`：Compose `remember` 与声明式动画 API。
- `WaveMigration.kt`：对标 Compose `animate*AsState` 的迁移 API。
- `WaveMath.kt`：常用插值、投影、夹取工具。
