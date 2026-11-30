package com.hexarhythm

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

/**
 * Shared motion language for Hexarhythm's immersive interface.
 * Keep transitions responsive and restrained for lower-powered devices.
 */
object MotionTokens {
    const val QUICK = 160
    const val STANDARD = 260
    const val EMPHASIZED = 420

    val navigation = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    val artwork = spring<Float>(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness = Spring.StiffnessLow
    )

    fun fade(duration: Int = STANDARD) = tween<Float>(durationMillis = duration)
}
