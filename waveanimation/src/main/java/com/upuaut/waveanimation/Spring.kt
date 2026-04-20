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

import kotlin.math.*

/**
 * WaveAnimation 使用的弹簧参数模型。
 *
 * 这个类把 UI 更容易理解的 [response] 或 Compose 习惯的 [stiffness]
 * 转换成积分器需要的刚度、阻尼系数和预计收敛时长。推荐外部代码通过
 * [withResponse]、[withStiffness]、[waveSpring] 或 [waveSpringResponse] 创建实例，
 * 不直接缓存或手写底层物理参数。
 *
 * @property dampingRatio 阻尼比。`1f` 接近临界阻尼，低于 `1f` 会产生回弹。
 * @property response 一个自然周期的近似时长，单位秒。数值越小，动画越快。
 * @property stiffness 弹簧刚度，数值越大，回正越快。
 * @property mass 质量。多数 UI 动画保持 `1f` 即可。
 * @property dampingCoefficient 积分器实际使用的阻尼系数。
 * @property settlingDuration 预计动画可视上稳定的时长，单位秒。
 */
class Spring private constructor(
    val dampingRatio: Float,
    val response: Float,
    val stiffness: Float,
    val mass: Float,
    val dampingCoefficient: Float,
    val settlingDuration: Float
) {
    /** `false` 表示这个 Spring 用作无动画 snap。 */
    val isAnimated: Boolean get() = response > 0f

    companion object {
        private const val SETTLING_PERCENTAGE = 0.0001f
        private val LOG_SETTLING = ln(SETTLING_PERCENTAGE)

        /** 推荐给手势释放、拖拽回弹等需要快速响应的交互动画。 */
        val DefaultInteractive = withResponse(dampingRatio = 0.8f, response = 0.20f)

        /** 推荐给普通页面状态变化，稳定、不过冲。 */
        val DefaultAnimated = withResponse(dampingRatio = 1.0f, response = 0.82f)

        /** 用于可访问性降级或业务要求立即切换的场景。 */
        val DefaultNonAnimated = withResponse(dampingRatio = 1.0f, response = 0.0f)

        /**
         * 使用阻尼比和响应时间创建弹簧。
         *
         * [response] 表示一个自然周期的近似时长，单位秒。相比直接调刚度，
         * 它更适合从设计感觉出发调参：数值越小越快，数值越大越柔和。
         */
        fun withResponse(
            dampingRatio: Float,
            response: Float,
            mass: Float = 1f
        ): Spring {
            require(dampingRatio > 0f) { "dampingRatio must be greater than 0." }
            require(response >= 0f)
            val stiffness = computeStiffness(response, mass)
            val rawDamping = computeDampingCoefficient(dampingRatio, response, mass)
            val damping = rubberband(rawDamping, 0f, 60f, 15f)
            val settling = computeSettlingTime(dampingRatio, stiffness, mass)
            return Spring(dampingRatio, response, stiffness, mass, damping, settling)
        }

        /**
         * 使用 Compose `spring()` 风格的阻尼比和刚度创建弹簧。
         *
         * 这个入口适合从已有 Compose 动画迁移：把
         * `androidx.compose.animation.core.Spring.Stiffness*`
         * 替换成 [WaveSpringConst] 中的对应常量即可。
         */
        fun withStiffness(
            dampingRatio: Float,
            stiffness: Float,
            mass: Float = 1f
        ): Spring {
            require(dampingRatio > 0f)
            require(stiffness > 0f)
            val response = computeResponse(stiffness, mass)
            val damping = computeDampingCoefficient(dampingRatio, response, mass)
            val settling = computeSettlingTime(dampingRatio, stiffness, mass)
            return Spring(dampingRatio, response, stiffness, mass, damping, settling)
        }

        /** 根据响应时间换算刚度，供测试和高级调参使用。 */
        internal fun computeStiffness(response: Float, mass: Float): Float {
            if (response == 0f) return Float.POSITIVE_INFINITY
            return (2f * PI.toFloat() / response).pow(2) * mass
        }

        /** 根据刚度反推响应时间，供 [withStiffness] 使用。 */
        internal fun computeResponse(stiffness: Float, mass: Float): Float =
            (2f * PI.toFloat()) / sqrt(stiffness * mass)

        /** 计算阻尼系数，积分器会用它抵消速度。 */
        internal fun computeDampingCoefficient(
            dampingRatio: Float, response: Float, mass: Float
        ): Float {
            if (response == 0f) return 0f
            return 4f * PI.toFloat() * dampingRatio * mass / response
        }

        /** 估算稳定时间，到达该时间后会 snap 到目标值以避免尾部抖动。 */
        internal fun computeSettlingTime(
            dampingRatio: Float, stiffness: Float, mass: Float
        ): Float {
            if (stiffness.isInfinite()) return 1f
            if (dampingRatio >= 1f) {
                val nearCritical = computeSettlingTime(1f - 1e-7f, stiffness, mass)
                return nearCritical * 1.25f
            }
            val wn = sqrt(stiffness / mass)
            return -LOG_SETTLING / (dampingRatio * wn)
        }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Spring) return false
        return dampingRatio == other.dampingRatio
                && response == other.response
                && mass == other.mass
    }

    override fun hashCode(): Int =
        31 * (31 * dampingRatio.hashCode() + response.hashCode()) + mass.hashCode()

    override fun toString(): String =
        "Spring(dampingRatio=$dampingRatio, response=$response, " +
                "stiffness=${"%.3f".format(stiffness)}, " +
                "settling=${"%.3f".format(settlingDuration)})"
}
