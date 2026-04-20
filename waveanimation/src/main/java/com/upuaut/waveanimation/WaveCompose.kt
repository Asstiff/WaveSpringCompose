/*
 * Copyright (c) 2022 Janum Trivedi
 * Copyright (c) 2026 upuaut
 *
 * SPDX-License-Identifier: MIT
 *
 * Kotlin / Jetpack Compose port of selected parts of Wave:
 * https://github.com/jtrivedi/Wave
 */

package com.upuaut.waveanimation

import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset

// ==========================================
// remember 工厂
// ==========================================

/**
 * 在 Compose 中记住一个 [Float] 类型的 [WaveAnimatable]。
 *
 * 推荐在手势或分段动画中使用；普通状态动画优先用 [waveAnimateFloatAsState]。
 */
@Composable
fun rememberWaveAnimatable(initialValue: Float): WaveAnimatable<Float> =
    remember { WaveAnimatable(initialValue, FloatConverter) }

/** 在 Compose 中记住一个 [Offset] 类型的 [WaveAnimatable]。 */
@Composable
fun rememberWaveAnimatable(initialValue: Offset): WaveAnimatable<Offset> =
    remember { WaveAnimatable(initialValue, OffsetConverter) }

/** 在 Compose 中记住一个 [Size] 类型的 [WaveAnimatable]。 */
@Composable
fun rememberWaveAnimatable(initialValue: Size): WaveAnimatable<Size> =
    remember { WaveAnimatable(initialValue, SizeConverter) }

/** 在 Compose 中记住一个 [Color] 类型的 [WaveAnimatable]。 */
@Composable
fun rememberWaveAnimatable(initialValue: Color): WaveAnimatable<Color> =
    remember { WaveAnimatable(initialValue, ColorConverter) }

/** 在 Compose 中记住一个 [Dp] 类型的 [WaveAnimatable]。 */
@Composable
fun rememberWaveAnimatable(initialValue: Dp): WaveAnimatable<Dp> =
    remember { WaveAnimatable(initialValue, DpConverter) }

/** 在 Compose 中记住一个 [DpOffset] 类型的 [WaveAnimatable]。 */
@Composable
fun rememberWaveAnimatable(initialValue: DpOffset): WaveAnimatable<DpOffset> =
    remember { WaveAnimatable(initialValue, DpOffsetConverter) }

/** 在 Compose 中记住一个 [IntOffset] 类型的 [WaveAnimatable]。 */
@Composable
fun rememberWaveAnimatable(initialValue: IntOffset): WaveAnimatable<IntOffset> =
    remember { WaveAnimatable(initialValue, IntOffsetConverter) }

// ==========================================
// 泛型 animate 基础设施
// ==========================================

/**
 * 内部泛型实现。直接返回 [WaveAnimatable] 的 [State]，
 * 不包 [derivedStateOf]（animatable.value 已是 mutableStateOf，无需额外层）。
 *
 * [rememberUpdatedState] 用来保持 listener、spring 和初速度为最新值，
 * 同时让 [LaunchedEffect] 只由 [targetValue] 重启。
 */
@Composable
private fun <T> animateWithWaveInternal(
    targetValue: T,
    converter: WaveVectorConverter<T>,
    spring: Spring,
    initialVelocity: T? = null,
    finishedListener: ((T) -> Unit)? = null,
    eventListener: ((WaveAnimationEvent<T>) -> Unit)? = null
): State<T> {
    val animatable = remember { WaveAnimatable(targetValue, converter) }
    val currentSpring by rememberUpdatedState(spring)
    val currentVelocity by rememberUpdatedState(initialVelocity)
    val currentListener by rememberUpdatedState(finishedListener)
    val currentEventListener by rememberUpdatedState(eventListener)

    LaunchedEffect(targetValue) {
        animatable.animateTo(
            target = targetValue,
            spring = currentSpring,
            initialVelocity = currentVelocity,
            onEvent = { event ->
                currentEventListener?.invoke(event)
                if (event is WaveAnimationEvent.Finished) {
                    currentListener?.invoke(event.value)
                }
            }
        )
    }

    // 直接返回 animatable 内部的 State 引用，零开销
    return animatable.asState()
}

/**
 * 将 [WaveAnimatable] 暴露为只读 [State]。
 * 不创建 derivedStateOf，直接读取内部 mutableStateOf。
 *
 * 适合把命令式 [WaveAnimatable] 传给只期望 [State] 的 UI 代码。
 */
@Composable
fun <T> WaveAnimatable<T>.asState(): State<T> {
    val self = this
    return remember {
        object : State<T> {
            override val value: T get() = self.value
        }
    }
}

// ==========================================
// 类型化声明式 API
// ==========================================

/**
 * 使用 Wave 弹簧动画一个 [Float] 状态。
 *
 * 推荐用于 alpha、progress、scale 等一维值。需要 Compose 风格的
 * `dampingRatio + stiffness` 参数时，也可以直接用 [waveAnimateFloatAsState]。
 */
@Composable
fun animateFloatWithWave(
    targetValue: Float,
    spring: Spring = Spring.DefaultAnimated,
    finishedListener: ((Float) -> Unit)? = null,
    eventListener: ((WaveAnimationEvent<Float>) -> Unit)? = null
): State<Float> = animateWithWaveInternal(
    targetValue, FloatConverter, spring,
    finishedListener = finishedListener,
    eventListener = eventListener
)

/**
 * 使用 Wave 弹簧动画一个 [Offset] 状态。
 *
 * [initialVelocity] 的单位是 Offset 单位/秒，常用于拖拽松手后的连续运动。
 */
@Composable
fun animateOffsetWithWave(
    targetValue: Offset,
    spring: Spring = Spring.DefaultAnimated,
    initialVelocity: Offset? = null,
    finishedListener: ((Offset) -> Unit)? = null,
    eventListener: ((WaveAnimationEvent<Offset>) -> Unit)? = null
): State<Offset> = animateWithWaveInternal(
    targetValue, OffsetConverter, spring, initialVelocity, finishedListener, eventListener
)

/** 使用 Wave 弹簧动画一个 [Size] 状态。 */
@Composable
fun animateSizeWithWave(
    targetValue: Size,
    spring: Spring = Spring.DefaultAnimated,
    finishedListener: ((Size) -> Unit)? = null,
    eventListener: ((WaveAnimationEvent<Size>) -> Unit)? = null
): State<Size> = animateWithWaveInternal(
    targetValue, SizeConverter, spring,
    finishedListener = finishedListener,
    eventListener = eventListener
)

/**
 * 使用 Wave 弹簧动画一个 [Color] 状态。
 *
 * RGBA 四个分量会独立弹簧插值，并在回写时限制到 `0f..1f`。
 */
@Composable
fun animateColorWithWave(
    targetValue: Color,
    spring: Spring = Spring.DefaultAnimated,
    finishedListener: ((Color) -> Unit)? = null,
    eventListener: ((WaveAnimationEvent<Color>) -> Unit)? = null
): State<Color> = animateWithWaveInternal(
    targetValue, ColorConverter, spring,
    finishedListener = finishedListener,
    eventListener = eventListener
)

/** 使用 Wave 弹簧动画一个 [Dp] 状态。 */
@Composable
fun animateDpWithWave(
    targetValue: Dp,
    spring: Spring = Spring.DefaultAnimated,
    finishedListener: ((Dp) -> Unit)? = null,
    eventListener: ((WaveAnimationEvent<Dp>) -> Unit)? = null
): State<Dp> = animateWithWaveInternal(
    targetValue, DpConverter, spring,
    finishedListener = finishedListener,
    eventListener = eventListener
)

/** 使用 Wave 弹簧动画一个 [DpOffset] 状态。 */
@Composable
fun animateDpOffsetWithWave(
    targetValue: DpOffset,
    spring: Spring = Spring.DefaultAnimated,
    finishedListener: ((DpOffset) -> Unit)? = null,
    eventListener: ((WaveAnimationEvent<DpOffset>) -> Unit)? = null
): State<DpOffset> = animateWithWaveInternal(
    targetValue, DpOffsetConverter, spring,
    finishedListener = finishedListener,
    eventListener = eventListener
)

/**
 * 使用 Wave 弹簧动画一个 [IntOffset] 状态。
 *
 * 物理计算使用浮点数，回写 [IntOffset] 时再四舍五入，适合 `Modifier.offset { ... }`。
 */
@Composable
fun animateIntOffsetWithWave(
    targetValue: IntOffset,
    spring: Spring = Spring.DefaultAnimated,
    initialVelocity: IntOffset? = null,
    finishedListener: ((IntOffset) -> Unit)? = null,
    eventListener: ((WaveAnimationEvent<IntOffset>) -> Unit)? = null
): State<IntOffset> = animateWithWaveInternal(
    targetValue, IntOffsetConverter, spring, initialVelocity, finishedListener, eventListener
)
