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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import kotlin.math.max
import kotlin.math.min

/**
 * 对超出边界的值做橡皮筋压缩。
 *
 * 当 [value] 位于 [[lowerBound], [upperBound]] 内时原样返回；超出边界后，
 * 距离会被压缩到 [interval] 控制的范围内，适合拖拽越界、阻尼滚动、
 * 或把过大的物理参数柔化到可用区间。
 *
 * @param c 压缩曲线系数，越大越接近硬边界，默认值接近 UIScrollView 的手感。
 */
fun rubberband(
    value: Float,
    lowerBound: Float,
    upperBound: Float,
    interval: Float,
    c: Float = 0.55f
): Float {
    if (value in lowerBound..upperBound) return value
    val d = interval
    return if (value > upperBound) {
        val x = value - upperBound
        upperBound + (1f - (1f / ((x * c / d) + 1f))) * d
    } else {
        val x = lowerBound - value
        lowerBound - (1f - (1f / ((x * c / d) + 1f))) * d
    }
}

/**
 * 根据当前位置和速度估算自然减速后的落点。
 *
 * [velocity] 的单位应是每秒的 value 单位。例如像素动画传 px/s，
 * Dp 动画传 dp/s。默认 [decelerationRate] 与常见滚动投影类似。
 */
fun project(
    value: Float,
    velocity: Float,
    decelerationRate: Float = 0.998f
): Float = value + projectDistance(velocity, decelerationRate)

/**
 * [Offset] 版本的自然减速落点估算，x/y 轴独立计算。
 */
fun project(
    point: Offset,
    velocity: Offset,
    decelerationRate: Float = 0.998f
): Offset = Offset(
    x = point.x + projectDistance(velocity.x, decelerationRate),
    y = point.y + projectDistance(velocity.y, decelerationRate)
)

private fun projectDistance(
    initialVelocity: Float,
    decelerationRate: Float
): Float = (initialVelocity / 1000f) * decelerationRate / (1f - decelerationRate)

/**
 * 把 [value] 从输入区间线性映射到输出区间。
 *
 * 当 [clip] 为 `true` 时，结果会被限制在输出区间内；输出区间允许反向，
 * 例如 `outMin = 1f, outMax = 0f`。
 */
fun mapRange(
    value: Float,
    inMin: Float,
    inMax: Float,
    outMin: Float,
    outMax: Float,
    clip: Boolean = false
): Float {
    val result = (value - inMin) * (outMax - outMin) / (inMax - inMin) + outMin
    return if (clip) result.coerceIn(min(outMin, outMax), max(outMin, outMax)) else result
}

/** 把 [value] 限制到 [[lower], [upper]] 区间。 */
fun clip(value: Float, lower: Float, upper: Float): Float =
    min(upper, max(value, lower))

/** 把 [value] 限制到 `0f..1f`，常用于动画进度。 */
fun clipUnit(value: Float): Float = clip(value, 0f, 1f)

/**
 * 在线性 RGB 分量上插值颜色。
 *
 * [progress] 会先被限制到 `0f..1f`，因此可以直接传入未裁剪的动画进度。
 */
fun lerpColor(from: Color, to: Color, progress: Float): Color {
    val p = clipUnit(progress)
    return Color(
        red = (1f - p) * from.red + p * to.red,
        green = (1f - p) * from.green + p * to.green,
        blue = (1f - p) * from.blue + p * to.blue,
        alpha = (1f - p) * from.alpha + p * to.alpha
    )
}
