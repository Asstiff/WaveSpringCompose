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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset

// ==========================================
// 1. waveSpring() — 对标 Compose 的 spring()
// ==========================================

/**
 * 以 Compose 习惯的 dampingRatio + stiffness 创建 Wave 弹簧。
 *
 * ```
 * // Compose 原始写法：
 * spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium)
 *
 * // 替换为：
 * waveSpring(dampingRatio = 0.6f, stiffness = WaveSpringConst.StiffnessMedium)
 * ```
 */
fun waveSpring(
    dampingRatio: Float = WaveSpringConst.DampingRatioNoBouncy,
    stiffness: Float = WaveSpringConst.StiffnessMedium,
    mass: Float = 1f
): Spring = Spring.withStiffness(
    dampingRatio = dampingRatio.coerceAtLeast(0.0001f),
    stiffness = stiffness.coerceAtLeast(0.0001f),
    mass = mass
)

/**
 * 以 Compose 习惯的 dampingRatio + response 创建 Wave 弹簧。
 * response 是一个周期的持续时间（秒），类似 iOS 的 frequency response。
 *
 * 推荐用于从设计感觉出发调参：先决定是否回弹，再用 response 控制速度。
 */
fun waveSpringResponse(
    dampingRatio: Float = WaveSpringConst.DampingRatioNoBouncy,
    response: Float = 0.82f,
    mass: Float = 1f
): Spring = Spring.withResponse(
    dampingRatio = dampingRatio.coerceAtLeast(0.0001f),
    response = response,
    mass = mass
)

// ==========================================
// 2. 常量 — 镜像 Compose 的 Spring 常量
// ==========================================

/**
 * 与 [androidx.compose.animation.core.Spring] 对应的常量。
 * 避免命名冲突，用 WaveSpringConst 区分。
 */
object WaveSpringConst {
    /** 明显回弹，适合强调反馈。 */
    const val DampingRatioHighBouncy = 0.2f

    /** 中等回弹，适合卡片、面板等较活泼 UI。 */
    const val DampingRatioMediumBouncy = 0.5f

    /** 轻微回弹，适合手势释放或细节反馈。 */
    const val DampingRatioLowBouncy = 0.75f

    /** 不主动过冲，推荐作为默认页面动效阻尼。 */
    const val DampingRatioNoBouncy = 1f

    /** 很硬、很快，适合极短反馈，不建议大面积移动使用。 */
    const val StiffnessHigh = 10_000f

    /** 中高刚度，适合按钮、chip、局部状态变化。 */
    const val StiffnessMedium = 1500f

    /** 中低刚度，适合卡片、面板、普通位移动画。 */
    const val StiffnessMediumLow = 400f

    /** 低刚度，适合较慢的大范围移动。 */
    const val StiffnessLow = 200f

    /** 很低刚度，适合背景、装饰或非常柔和的过渡。 */
    const val StiffnessVeryLow = 50f
}

// ==========================================
// 3. Drop-in 替换函数 — 签名对标 animateXxxAsState
// ==========================================

/**
 * **替换** `animateFloatAsState(targetValue, spring(dampingRatio, stiffness))`。
 *
 * ```
 * // Before:
 * val alpha by animateFloatAsState(
 *     targetValue = if (visible) 1f else 0f,
 *     animationSpec = spring(dampingRatio = 0.6f, stiffness = 200f)
 * )
 *
 * // After (一行改):
 * val alpha by waveAnimateFloatAsState(
 *     targetValue = if (visible) 1f else 0f,
 *     dampingRatio = 0.6f,
 *     stiffness = 200f
 * )
 * ```
 */
@Composable
fun waveAnimateFloatAsState(
    targetValue: Float,
    dampingRatio: Float = WaveSpringConst.DampingRatioNoBouncy,
    stiffness: Float = WaveSpringConst.StiffnessMedium,
    finishedListener: ((Float) -> Unit)? = null,
    eventListener: ((WaveAnimationEvent<Float>) -> Unit)? = null
): State<Float> = animateFloatWithWave(
    targetValue = targetValue,
    spring = waveSpring(dampingRatio, stiffness),
    finishedListener = finishedListener,
    eventListener = eventListener
)

/**
 * 使用已创建的 [Spring] 动画 [Float]。
 *
 * 当同一个弹簧参数在多个动画中复用时，推荐先创建 [Spring] 再调用这个重载，
 * 避免每个调用点重复写调参细节。
 */
@Composable
fun waveAnimateFloatAsState(
    targetValue: Float,
    spring: Spring,
    finishedListener: ((Float) -> Unit)? = null,
    eventListener: ((WaveAnimationEvent<Float>) -> Unit)? = null
): State<Float> = animateFloatWithWave(targetValue, spring, finishedListener, eventListener)

/**
 * **替换** `animateDpAsState`。
 *
 * 适合位置、尺寸、圆角等 dp 值；如果动画来自手势速度，改用 [rememberWaveAnimatable]。
 */
@Composable
fun waveAnimateDpAsState(
    targetValue: Dp,
    dampingRatio: Float = WaveSpringConst.DampingRatioNoBouncy,
    stiffness: Float = WaveSpringConst.StiffnessMedium,
    finishedListener: ((Dp) -> Unit)? = null,
    eventListener: ((WaveAnimationEvent<Dp>) -> Unit)? = null
): State<Dp> = animateDpWithWave(
    targetValue = targetValue,
    spring = waveSpring(dampingRatio, stiffness),
    finishedListener = finishedListener,
    eventListener = eventListener
)

/**
 * **替换** `animateColorAsState`。
 *
 * 推荐用于主题色、背景色、内容色等 UI 色彩过渡。
 */
@Composable
fun waveAnimateColorAsState(
    targetValue: Color,
    dampingRatio: Float = WaveSpringConst.DampingRatioNoBouncy,
    stiffness: Float = WaveSpringConst.StiffnessMedium,
    finishedListener: ((Color) -> Unit)? = null,
    eventListener: ((WaveAnimationEvent<Color>) -> Unit)? = null
): State<Color> = animateColorWithWave(
    targetValue = targetValue,
    spring = waveSpring(dampingRatio, stiffness),
    finishedListener = finishedListener,
    eventListener = eventListener
)

/**
 * **替换** Offset 类状态动画。
 *
 * [initialVelocity] 用于手势释放后的速度延续，单位是 Offset 单位/秒。
 */
@Composable
fun waveAnimateOffsetAsState(
    targetValue: Offset,
    dampingRatio: Float = WaveSpringConst.DampingRatioNoBouncy,
    stiffness: Float = WaveSpringConst.StiffnessMedium,
    initialVelocity: Offset? = null,
    finishedListener: ((Offset) -> Unit)? = null,
    eventListener: ((WaveAnimationEvent<Offset>) -> Unit)? = null
): State<Offset> = animateOffsetWithWave(
    targetValue = targetValue,
    spring = waveSpring(dampingRatio, stiffness),
    initialVelocity = initialVelocity,
    finishedListener = finishedListener,
    eventListener = eventListener
)

/** **替换** Size 类状态动画，适合容器尺寸或测量结果的弹簧过渡。 */
@Composable
fun waveAnimateSizeAsState(
    targetValue: Size,
    dampingRatio: Float = WaveSpringConst.DampingRatioNoBouncy,
    stiffness: Float = WaveSpringConst.StiffnessMedium,
    finishedListener: ((Size) -> Unit)? = null,
    eventListener: ((WaveAnimationEvent<Size>) -> Unit)? = null
): State<Size> = animateSizeWithWave(
    targetValue = targetValue,
    spring = waveSpring(dampingRatio, stiffness),
    finishedListener = finishedListener,
    eventListener = eventListener
)

/**
 * **替换** IntOffset 类状态动画。
 *
 * 适合 `Modifier.offset { ... }`。如果已有浮点坐标，优先使用 [waveAnimateOffsetAsState]。
 */
@Composable
fun waveAnimateIntOffsetAsState(
    targetValue: IntOffset,
    dampingRatio: Float = WaveSpringConst.DampingRatioNoBouncy,
    stiffness: Float = WaveSpringConst.StiffnessMedium,
    initialVelocity: IntOffset? = null,
    finishedListener: ((IntOffset) -> Unit)? = null,
    eventListener: ((WaveAnimationEvent<IntOffset>) -> Unit)? = null
): State<IntOffset> = animateIntOffsetWithWave(
    targetValue = targetValue,
    spring = waveSpring(dampingRatio, stiffness),
    initialVelocity = initialVelocity,
    finishedListener = finishedListener,
    eventListener = eventListener
)

/** **替换** DpOffset 类状态动画，适合以 dp 表示的二维偏移。 */
@Composable
fun waveAnimateDpOffsetAsState(
    targetValue: DpOffset,
    dampingRatio: Float = WaveSpringConst.DampingRatioNoBouncy,
    stiffness: Float = WaveSpringConst.StiffnessMedium,
    finishedListener: ((DpOffset) -> Unit)? = null,
    eventListener: ((WaveAnimationEvent<DpOffset>) -> Unit)? = null
): State<DpOffset> = animateDpOffsetWithWave(
    targetValue = targetValue,
    spring = waveSpring(dampingRatio, stiffness),
    finishedListener = finishedListener,
    eventListener = eventListener
)
