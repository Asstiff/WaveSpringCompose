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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.CancellationException
import kotlin.math.min
import kotlin.math.roundToInt

// ==========================================
// 动画模式 & 事件
// ==========================================

/**
 * 控制一次 [WaveAnimatable.animateTo] 是否真正运行弹簧。
 */
enum class AnimationMode {
    /** 使用 [Spring] 进行逐帧动画。 */
    Animated,

    /** 立即跳到目标值，并把速度清零。 */
    NonAnimated
}

/**
 * [WaveAnimatable.animateTo] 对外暴露的生命周期事件。
 */
sealed class WaveAnimationEvent<T> {
    /** 动画正常稳定后触发，值已经被 snap 到最终目标。 */
    data class Finished<T>(val value: T) : WaveAnimationEvent<T>()

    /** 动画运行中目标被新目标接管时触发。 */
    data class Retargeted<T>(val from: T, val to: T) : WaveAnimationEvent<T>()
}

// ==========================================
// 向量转换器（零分配版：写入预分配数组）
// ==========================================

/**
 * 把任意值类型转换成固定维度的 [FloatArray]，供弹簧积分器计算。
 *
 * 实现自定义类型时要满足两个约束：
 *
 * - [dimensions] 在实例生命周期内必须固定；
 * - [toVector] 必须完整写入 [dest] 的每个维度，不能留下旧值。
 */
interface WaveVectorConverter<T> {
    /** 向量维度，例如 `Offset` 是 2，`Color` 是 4。 */
    val dimensions: Int

    /** 将 [value] 写入 [dest]，不分配新数组。 */
    fun toVector(value: T, dest: FloatArray)

    /** 从 [vector] 构造值。 */
    fun fromVector(vector: FloatArray): T

    /** 创建初始数组（仅在构造时调用一次）。 */
    fun createVector(value: T): FloatArray {
        val arr = FloatArray(dimensions)
        toVector(value, arr)
        return arr
    }
}

// ---- 内置转换器 ----

/** `Float` 与一维动画向量的转换器。 */
object FloatConverter : WaveVectorConverter<Float> {
    override val dimensions = 1
    override fun toVector(value: Float, dest: FloatArray) { dest[0] = value }
    override fun fromVector(vector: FloatArray) = vector[0]
}

/** `Offset(x, y)` 与二维动画向量的转换器。 */
object OffsetConverter : WaveVectorConverter<Offset> {
    override val dimensions = 2
    override fun toVector(value: Offset, dest: FloatArray) {
        dest[0] = value.x; dest[1] = value.y
    }
    override fun fromVector(vector: FloatArray) = Offset(vector[0], vector[1])
}

/** `Size(width, height)` 与二维动画向量的转换器。 */
object SizeConverter : WaveVectorConverter<Size> {
    override val dimensions = 2
    override fun toVector(value: Size, dest: FloatArray) {
        dest[0] = value.width; dest[1] = value.height
    }
    override fun fromVector(vector: FloatArray) = Size(vector[0], vector[1])
}

/**
 * `Rect` 与四维动画向量的转换器。
 *
 * 向量存储为 `left, top, width, height`，避免右下角随左上角移动时产生重复约束。
 */
object RectConverter : WaveVectorConverter<Rect> {
    override val dimensions = 4
    override fun toVector(value: Rect, dest: FloatArray) {
        dest[0] = value.left; dest[1] = value.top
        dest[2] = value.width; dest[3] = value.height
    }
    override fun fromVector(vector: FloatArray) =
        Rect(vector[0], vector[1], vector[0] + vector[2], vector[1] + vector[3])
}

/** `Color(red, green, blue, alpha)` 与四维动画向量的转换器。 */
object ColorConverter : WaveVectorConverter<Color> {
    override val dimensions = 4
    override fun toVector(value: Color, dest: FloatArray) {
        dest[0] = value.red; dest[1] = value.green
        dest[2] = value.blue; dest[3] = value.alpha
    }
    override fun fromVector(vector: FloatArray) = Color(
        red = vector[0].coerceIn(0f, 1f),
        green = vector[1].coerceIn(0f, 1f),
        blue = vector[2].coerceIn(0f, 1f),
        alpha = vector[3].coerceIn(0f, 1f)
    )
}

/** `Dp` 与一维动画向量的转换器，向量值使用 dp 数值本身。 */
object DpConverter : WaveVectorConverter<Dp> {
    override val dimensions = 1
    override fun toVector(value: Dp, dest: FloatArray) { dest[0] = value.value }
    override fun fromVector(vector: FloatArray) = Dp(vector[0])
}

/** `DpOffset(x, y)` 与二维动画向量的转换器，向量值使用 dp 数值本身。 */
object DpOffsetConverter : WaveVectorConverter<DpOffset> {
    override val dimensions = 2
    override fun toVector(value: DpOffset, dest: FloatArray) {
        dest[0] = value.x.value; dest[1] = value.y.value
    }
    override fun fromVector(vector: FloatArray) = DpOffset(Dp(vector[0]), Dp(vector[1]))
}

/** `IntOffset(x, y)` 与二维动画向量的转换器，回写时会四舍五入到整数像素。 */
object IntOffsetConverter : WaveVectorConverter<IntOffset> {
    override val dimensions = 2
    override fun toVector(value: IntOffset, dest: FloatArray) {
        dest[0] = value.x.toFloat(); dest[1] = value.y.toFloat()
    }
    override fun fromVector(vector: FloatArray) =
        IntOffset(vector[0].roundToInt(), vector[1].roundToInt())
}

// ==========================================
// WaveAnimatable — 零分配弹簧动画器
// ==========================================

/**
 * 基于弹簧物理的可动画值容器。
 *
 * **零分配优化**：物理计算全部在预分配的 [FloatArray] 上原地操作，
 * 每帧仅在 [fromVector] 时创建一个 Compose 值对象（Offset/Size 等轻量值类型）。
 *
 * **重定向机制**：当协程被 [LaunchedEffect] 因 key 变化而取消时，
 * [velocityVector] 被保留。下一次 [animateTo] 自动继承该速度，实现平滑重定向。
 *
 * @param initialValue 动画初始值。
 * @param converter 类型和值向量之间的转换器。自定义类型需要提供自己的转换器。
 */
@androidx.compose.runtime.Stable
class WaveAnimatable<T>(
    initialValue: T,
    private val converter: WaveVectorConverter<T>
) {
    private companion object {
        // Clamp how much real time a single frame may contribute to simulation.
        private const val MaxAccumulatedDtSeconds = 1f / 30f

        // Integrate with a fixed step to avoid frame-time jitter affecting the trajectory.
        private const val FixedTimeStepSeconds = 1f / 120f
    }

    /** 当前动画值。Compose 会观察这个状态，值变化会触发读取方重组。 */
    var value by mutableStateOf(initialValue)
        private set

    /** 当前是否有一段弹簧动画正在运行。 */
    var isRunning by mutableStateOf(false)
        private set

    // ---- 预分配工作数组（全生命周期复用，零 GC） ----
    private val dims = converter.dimensions
    private val valueVector = converter.createVector(initialValue)
    private val velocityVector = FloatArray(dims)
    private val targetVector = FloatArray(dims)
    private var activeTarget: T? = null
    private var interruptedTarget: T? = null
    private var runId = 0

    /** 当前速度，单位是“值单位 / 秒”，例如 px/s、dp/s 或 color 分量/s。 */
    val velocity: T get() = converter.fromVector(velocityVector)

    /**
     * 立即设置值，速度归零，不执行动画。
     *
     * 适合初始化、用户关闭动画、或外部状态已经不可连续过渡的情况。
     */
    fun snapTo(targetValue: T) {
        converter.toVector(targetValue, valueVector)
        velocityVector.fill(0f)
        activeTarget = null
        interruptedTarget = null
        runId += 1
        isRunning = false
        value = targetValue
    }

    /**
     * 注入速度但不改变当前值（用于手势松手前）。
     *
     * [vel] 的单位应与 [velocity] 一致，即“值单位 / 秒”。
     */
    fun setVelocity(vel: T) {
        converter.toVector(vel, velocityVector)
    }

    /**
     * 弹簧动画到 [target]。挂起直至稳定或被取消。
     *
     * 物理计算直接在预分配数组上原地执行，无 Pair 装箱、无中间数组分配。
     *
     * @param initialVelocity 可选初速度，单位是“值单位 / 秒”。手势释放时推荐传入。
     * @param onEvent 动画完成时回调 [WaveAnimationEvent.Finished]；上一段未完成动画被
     * 新目标接管时回调 [WaveAnimationEvent.Retargeted]。
     * @throws CancellationException 当调用协程被取消时抛出。取消不会清空速度，
     * 下一次 [animateTo] 可以继承当前速度继续运动。
     */
    suspend fun animateTo(
        target: T,
        spring: Spring = Spring.DefaultAnimated,
        mode: AnimationMode = AnimationMode.Animated,
        initialVelocity: T? = null,
        onEvent: ((WaveAnimationEvent<T>) -> Unit)? = null
    ) {
        val retargetFrom = interruptedTarget ?: activeTarget?.takeIf { isRunning }
        interruptedTarget = null

        converter.toVector(target, targetVector)

        if (retargetFrom != null && retargetFrom != target) {
            onEvent?.invoke(WaveAnimationEvent.Retargeted(from = retargetFrom, to = target))
        }

        if (initialVelocity != null) {
            converter.toVector(initialVelocity, velocityVector)
        }

        // 非动画：立即 snap
        if (!spring.isAnimated || mode == AnimationMode.NonAnimated) {
            targetVector.copyInto(valueVector)
            velocityVector.fill(0f)
            runId += 1
            activeTarget = null
            interruptedTarget = null
            isRunning = false
            value = target
            onEvent?.invoke(WaveAnimationEvent.Finished(target))
            return
        }

        // 从当前 compose state 同步（处理外部 snapTo 后的情况）
        converter.toVector(value, valueVector)

        val currentRunId = ++runId
        activeTarget = target
        isRunning = true

        val stiffness = spring.stiffness
        val damping = spring.dampingCoefficient
        val mass = spring.mass
        val settlingDuration = spring.settlingDuration

        var finished = false

        try {
            var prevNanos = withFrameNanos { it }
            var simulatedTime = 0f
            var accumulator = 0f

            while (true) {
                // 关键：物理计算和 value 更新必须在 withFrameNanos 回调内部完成。
                // 如果放在回调外部（协程恢复后），value 的写入时机取决于主线程消息调度，
                // 可能在 Compose recomposition 之前或之后，导致不规则跳帧。
                // 在回调内部更新保证 snapshot invalidation 在当帧被 Compose 处理。
                val settled = withFrameNanos { frameNanos ->
                    val rawDt = (frameNanos - prevNanos) / 1_000_000_000f
                    prevNanos = frameNanos

                    if (!rawDt.isFinite() || rawDt <= 0f) {
                        return@withFrameNanos false
                    }

                    accumulator += min(rawDt, MaxAccumulatedDtSeconds)

                    while (accumulator >= FixedTimeStepSeconds) {
                        // ---- 固定 timestep 的辛欧拉积分（内联，零分配） ----
                        for (i in 0 until dims) {
                            val displacement = valueVector[i] - targetVector[i]
                            val springForce = -stiffness * displacement
                            val dampingForce = damping * velocityVector[i]
                            val acceleration = (springForce - dampingForce) / mass
                            velocityVector[i] += acceleration * FixedTimeStepSeconds
                            valueVector[i] += velocityVector[i] * FixedTimeStepSeconds
                        }
                        accumulator -= FixedTimeStepSeconds
                        simulatedTime += FixedTimeStepSeconds
                    }

                    if (simulatedTime >= settlingDuration) {
                        targetVector.copyInto(valueVector)
                        velocityVector.fill(0f)
                        value = target
                        true
                    } else {
                        value = converter.fromVector(valueVector)
                        false
                    }
                }

                if (settled) {
                    finished = true
                    onEvent?.invoke(WaveAnimationEvent.Finished(target))
                    break
                }
            }
        } catch (cancellation: CancellationException) {
            if (!finished) {
                interruptedTarget = target
            }
            throw cancellation
        } finally {
            if (runId == currentRunId) {
                activeTarget = null
                isRunning = false
            }
        }
    }
}
