# Recommended Usage

这份文档只说明本移植版在 Compose 里的推荐用法。原版 Wave 的 UIKit/AppKit block-based API 没有移植，不能把 iOS 示例逐字套到 Android 项目里。

## API 选择

优先使用 `waveAnimate*AsState`。它最接近 Compose 官方 `animate*AsState`，调用点少、重组语义清晰，适合直接由 state 驱动的 UI。

需要以下能力时再使用 `WaveAnimatable`：

- 从手势速度继续动画；
- 在同一个协程里串联多个目标；
- 手动 `snapTo` 或 `setVelocity`；
- 读取 `isRunning` 或当前速度；
- 为自定义类型提供 `WaveVectorConverter<T>`。

## 参数调试顺序

1. 先决定 `dampingRatio`：`1f` 稳定不过冲，`0.75f` 轻微弹性，`0.5f` 明显弹性。
2. 再决定速度：用 `response` 时数值越小越快；用 `stiffness` 时数值越大越快。
3. 最后才调 `mass`。多数 UI 动画不需要改质量。

推荐从这几组开始：

```kotlin
// 页面级动效，稳
val pageSpring = waveSpringResponse(dampingRatio = 1f, response = 0.82f)

// 手势释放，跟手
val dragSpring = Spring.DefaultInteractive

// 小组件反馈，快
val chipSpring = waveSpring(dampingRatio = 0.8f, stiffness = 1500f)
```

## Retargeting 使用方式

原版 Wave 的核心体验是 retargeting：动画运行中目标值改变时，不从零速度重新开始，而是保留当前速度转向新目标。本移植版在 Compose 中通过 `LaunchedEffect(targetValue)` 和 `WaveAnimatable` 的内部速度向量实现相同目标。

声明式 API 中，频繁改变 `targetValue` 是允许的：

```kotlin
val x by waveAnimateDpAsState(
    targetValue = selectedTabLeft,
    dampingRatio = 0.82f,
    stiffness = WaveSpringConst.StiffnessMediumLow,
    eventListener = { event ->
        when (event) {
            is WaveAnimationEvent.Finished -> Unit
            is WaveAnimationEvent.Retargeted -> {
                // 旧目标 event.from 被新目标 event.to 接管。
            }
        }
    }
)
```

命令式 API 中，手势释放时推荐传入 `initialVelocity`：

```kotlin
offset.animateTo(
    target = settlePoint,
    spring = Spring.DefaultInteractive,
    initialVelocity = releaseVelocity
)
```

`finishedListener` 只在最新目标真正稳定后触发。需要知道旧目标是否被新目标接管时，用 `eventListener` 或命令式 `animateTo(..., onEvent = { ... })`。

## UI 绑定方式

为了接近原版 Wave 的“属性动画”体验，优先把视觉变换接到 `graphicsLayer`：

```kotlin
val offset by waveAnimateOffsetAsState(targetValue = targetOffset)
val scale by waveAnimateFloatAsState(targetValue = if (pressed) 0.96f else 1f)
val alpha by waveAnimateFloatAsState(targetValue = if (visible) 1f else 0f)

Box(
    Modifier.graphicsLayer {
        translationX = offset.x
        translationY = offset.y
        scaleX = scale
        scaleY = scale
        this.alpha = alpha
    }
)
```

推荐规则：

- 位移、缩放、透明度、旋转：优先 `graphicsLayer`。
- 拖拽、手势释放：优先 `Offset`，速度单位使用 px/s，直接传 `initialVelocity`。
- 真实影响布局的尺寸、边距、占位：使用 `Dp`、`Size` 或 `IntOffset` 绑定到布局 modifier。
- 需要视觉连续移动时，避免 `IntOffset` 过早取整；用 `Offset` + `graphicsLayer.translationX/Y`。
- `Color` 可以直接绑定到背景色、绘制颜色或内容色，但注意颜色变化会触发对应绘制更新。

## 性能注意点

- 不要在每次重组里手动 `WaveAnimatable(...)`，在 Compose 中使用 `rememberWaveAnimatable(...)`。
- 自定义 `WaveVectorConverter` 的 `dimensions` 必须固定，且 `toVector` 必须完整写入 `dest`。
- `fromVector` 会在每帧生成值对象，尽量让自定义类型保持轻量。
- 频繁改变 target 是正常用法，不需要在调用方手动清零速度。

## 迁移 Checklist

- 把 `animateFloatAsState` 替换成 `waveAnimateFloatAsState`。
- 把 `animateDpAsState` 替换成 `waveAnimateDpAsState`。
- 把 Compose `Spring.Stiffness*` 替换成 `WaveSpringConst.Stiffness*`。
- 如果旧代码使用 `animationSpec = tween(...)`，不要机械替换；先确认是否真的需要弹簧。
- 对手势释放动画传入 `initialVelocity`，否则松手后的运动会失去速度连续性。

## 不要这样写

不要在文档或注释里写“官方 Android 版 Wave”“Janum Trivedi 维护的 Compose 版本”或类似说法。本仓库是非官方移植版，应明确原作者和原仓库，同时避免暗示原作者背书。
