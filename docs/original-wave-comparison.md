# Original Wave Comparison

本文对照的是 [jtrivedi/Wave](https://github.com/jtrivedi/Wave) `main` 分支，检查时本地浅克隆的提交为 `27b7e1d2d42b8a4f56d9e84213910b0441c8b810`，提交日期为 2024-06-03。GitHub 页面显示原仓库为 MIT License，原 README 描述 Wave 是面向 iOS、iPadOS 和 macOS 的弹簧动画引擎。

## 原版 Wave 的组成

原版 Swift 包主要包含：

- `Spring`：弹簧参数、刚度/响应时间换算、阻尼和收敛时间。
- `SpringAnimator<T>`：属性动画器，持有当前值、目标值、速度、状态和回调。
- `SpringInterpolatable`：为 `CGFloat`、`CGPoint`、`CGSize`、`CGRect`、颜色分量等类型提供弹簧更新。
- `AnimationController`：用 `CADisplayLink` / `CVDisplayLink` 驱动所有动画。
- `Wave.animate`：block-based API，和 UIKit/AppKit 属性代理配合使用。
- `UIView.animator` / `CALayer.animator`：把常见 UI 属性映射到底层弹簧动画。
- `UIMathUtilities`：`rubberband`、`project`、`mapRange`、`clip` 等工具。

## 本移植版保留的部分

本仓库保留了和平台无关、适合 Compose 的核心：

- 弹簧参数模型：`Spring.withResponse`、`Spring.withStiffness`。
- 默认弹簧：`DefaultInteractive`、`DefaultAnimated`、`DefaultNonAnimated`。
- 物理更新方程：位移、弹簧力、阻尼力、加速度、速度和值更新。
- 收敛时间估算：使用与原版相同的 settling percentage 思路。
- 速度保留：目标值改变时继续使用当前速度，避免重新从静止状态启动。
- 常用数学工具：`rubberband`、`project`、`mapRange`、`clip`、`clipUnit`。
- 类型向量化：把 Compose 的 `Offset`、`Size`、`Rect`、`Color`、`Dp` 等拆成 `FloatArray` 维度。

## 本移植版的改写

这些部分不是 Swift API 的逐字翻译，而是为 Android/Compose 重新设计：

- `SpringAnimator<T>` 改为 `WaveAnimatable<T>`，值由 Compose `mutableStateOf` 暴露。
- 原版协议 `SpringInterpolatable` 改为 `WaveVectorConverter<T>`，用固定维度 `FloatArray` 做通用计算。
- 原版 display link 控制器改为 Compose `withFrameNanos`。
- 原版按 display link dt 更新；本移植版使用固定 timestep 积分，并限制单帧最大累计时间，降低掉帧时的轨迹抖动。
- 原版可以直接动画 UIKit/AppKit 属性；本移植版提供 `waveAnimate*AsState` 和 `rememberWaveAnimatable`，由调用方把值接到 Compose `Modifier` 或绘制逻辑。
- 原版的 completion 区分 finished/retargeted；本移植版通过 `eventListener` 和 `WaveAnimationEvent` 暴露 `Finished` / `Retargeted`，但没有移植原版 grouped block completion。

## 没有移植的能力

当前仓库没有提供以下原版功能：

- `Wave.animate(withSpring:gestureVelocity:animations:completion:)` 这类 block-based API；
- `UIView.animator`、`CALayer.animator` 和相关属性代理；
- shadow、border、corner radius、frame、bounds 等 UIKit/AppKit 属性列表；
- 原版 sample app 和图片资源；
- Swift Package Manager 配置；
- macOS/AppKit 支持。

## 行为差异

- 平台：原版面向 Apple 平台；本移植版面向 Android Jetpack Compose。
- 调度：原版由 `CADisplayLink` / `CVDisplayLink` 集中驱动；本移植版由 Compose 协程帧时钟驱动。
- 类型系统：原版靠 Swift protocol extension；本移植版靠显式 converter。
- 时间步长：原版直接用显示链接的 `dt`；本移植版内部固定为 `1/120s` 积分。
- 对外 API：原版可以“给 View 属性赋目标值”；本移植版返回 state 或 animatable，调用方自己绑定到 UI。
- 依赖：原版无外部依赖；本移植版依赖 Android Gradle Plugin、Kotlin、Compose Runtime/UI。

## 命名建议

推荐在文档中使用：

- “WaveAnimation is an unofficial Kotlin / Jetpack Compose port of Wave by Janum Trivedi.”
- “Ported from selected parts of jtrivedi/Wave.”
- “Original Wave is MIT licensed; this port preserves the original copyright notice.”

避免使用：

- “official Android version of Wave”
- “maintained by Janum Trivedi”
- “endorsed by the original author”
- “fully compatible with Wave”

这些说法会夸大移植范围，或者暗示原作者参与维护。
