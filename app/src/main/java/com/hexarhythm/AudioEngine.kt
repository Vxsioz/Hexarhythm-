package com.hexarhythm

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object AudioEngine {
    private val nativeAvailable: Boolean = runCatching {
        System.loadLibrary("hexarhythm_audio")
        true
    }.getOrDefault(false)

    private external fun nativeEqualPowerGain(progress: Float, fadeIn: Boolean): Float

    fun equalPowerFadeGain(progress: Float, fadeIn: Boolean): Float {
        val boundedProgress = progress.coerceIn(0f, 1f)
        return if (nativeAvailable) {
            runCatching { nativeEqualPowerGain(boundedProgress, fadeIn) }
                .getOrElse { fallbackGain(boundedProgress, fadeIn) }
        } else {
            fallbackGain(boundedProgress, fadeIn)
        }
    }

    private fun fallbackGain(progress: Float, fadeIn: Boolean): Float {
        val angle = progress * (PI.toFloat() / 2f)
        return if (fadeIn) sin(angle) else cos(angle)
    }
}
