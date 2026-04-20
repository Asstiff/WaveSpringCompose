# Recommended Usage

## 选择 API

优先使用 `waveAnimate*AsState`。它最接近 Compose 官方 `animate*AsState`，调用点少、重组语义清晰，适合直接由 state 驱动的 UI。

需要以下能力时再使用 `WaveAnimatable`：

- 需要从手势速度继续动画；
- 需要在同一个协程里串联多个目标；
- 需要 `snapTo` 或 `setVelocity`；
- 需要读取 `isRunning` 或当前速度。

## 参数调试顺序

1. 先决定 `dampingRatio`：`1f` 稳定不过冲，`0.75f` 轻微弹性，`0.5f` 明显弹性。
2. 再决定速度：用 `response` 时数值越小越快；用 `stiffness` 时数值越大越快。
3. 最后才调 `mass`。多数 UI 动画不需要改质量。

## 推荐默认值

```kotlin
// 页面级动效，稳
val pageSpring = waveSpringResponse(dampingRatio = 1f, response = 0.82f)

// 手势释放，跟手
val dragSpring = Spring.DefaultInteractive

// 小组件反馈，快
val chipSpring = waveSpring(dampingRatio = 0.8f, stiffness = 1500f)
```

## 性能注意点

- 不要在每次重组里手动 `WaveAnimatable(...)`，在 Compose 中使用 `rememberWaveAnimatable(...)`。
- 自定义 `WaveVectorConverter` 的 `dimensions` 必须固定，且 `toVector` 必须完整写入 `dest`。
- `fromVector` 会在每帧生成值对象，尽量让自定义类型保持轻量。
- 频繁改变 target 是允许的，库会保留速度并平滑重定向。

## 迁移 Checklist

- 把 `animateFloatAsState` 替换成 `waveAnimateFloatAsState`。
- 把 Compose `Spring.Stiffness*` 替换成 `WaveSpringConst.Stiffness*`。
- 如果旧代码使用 `animationSpec = tween(...)`，不要机械替换；先确认是否真的需要弹簧。
- 对手势释放动画传入 `initialVelocity`，否则松手后的运动会失去速度连续性。
