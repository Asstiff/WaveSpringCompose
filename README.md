# WaveAnimation

WaveAnimation 是一套面向 Jetpack Compose 的弹簧动画工具。它从 HyperMemory 项目中拆出，核心目标是：

- 用 `response` 或 `stiffness` 描述自然弹簧；
- 在动画过程中保留速度，目标值变化时平滑重定向；
- 复用内部 `FloatArray`，减少每帧临时对象；
- 提供接近 `animate*AsState` 的迁移 API，也提供命令式 `WaveAnimatable`。

## 推荐接入方式

当前仓库是一个独立 Android library。最稳妥的本地接入方式是把仓库作为相邻工程引入：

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

如果你的工程暂时不使用 composite build，也可以直接复制 `waveanimation/src/main/java/com/upuaut/waveanimation` 到现有项目，并把 import 改成：

```kotlin
import com.upuaut.waveanimation.waveAnimateFloatAsState
import com.upuaut.waveanimation.WaveAnimatable
import com.upuaut.waveanimation.FloatConverter
```

## 首选：声明式动画

声明式 API 适合大部分 UI 状态，例如 alpha、offset、size、color、dp：

```kotlin
@Composable
fun FadingTitle(visible: Boolean) {
    val alpha by waveAnimateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        dampingRatio = WaveSpringConst.DampingRatioNoBouncy,
        stiffness = WaveSpringConst.StiffnessMediumLow
    )

    Text(
        text = "Wave",
        modifier = Modifier.graphicsLayer { this.alpha = alpha }
    )
}
```

推荐把它当作 Compose `animate*AsState` 的替代：

```kotlin
// Before
val x by animateDpAsState(
    targetValue = target,
    animationSpec = spring(dampingRatio = 0.75f, stiffness = 400f)
)

// After
val x by waveAnimateDpAsState(
    targetValue = target,
    dampingRatio = 0.75f,
    stiffness = 400f
)
```

## 进阶：命令式动画

`WaveAnimatable` 适合手势、分段时间线、多个动画并行、或者需要注入初速度的场景：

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

## 弹簧参数建议

- 普通页面状态切换：`waveSpringResponse(dampingRatio = 1f, response = 0.6f..0.9f)`。
- 手势释放、拖拽回弹：`Spring.DefaultInteractive` 或 `waveSpring(dampingRatio = 0.75f, stiffness = 400f)`。
- 快速小组件反馈：`waveSpring(dampingRatio = 0.8f, stiffness = 1500f)`。
- 无动画降级：`Spring.DefaultNonAnimated` 或 `AnimationMode.NonAnimated`。

优先调 `dampingRatio` 和 `response`。`response` 越小，动画越快；`dampingRatio < 1` 会有弹性，`dampingRatio = 1` 接近不过冲。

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

自定义类型需要实现 `WaveVectorConverter<T>`，把类型拆成固定维度的 `FloatArray`：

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
./gradlew :waveanimation:compileDebugKotlin
```

源码入口：

- `Spring.kt`：弹簧参数模型与 `response/stiffness` 换算。
- `WaveAnimation.kt`：核心 `WaveAnimatable`、向量转换器、动画事件。
- `WaveCompose.kt`：Compose `remember` 与声明式动画 API。
- `WaveMigration.kt`：对标 Compose `animate*AsState` 的迁移 API。
- `WaveMath.kt`：常用插值、投影、夹取工具。
