package com.sky22333.skyadb.vehicle.center

data class AnimationScaleSnapshot(
    val windowScale: String?,
    val transitionScale: String?,
    val animatorScale: String?,
    val capturedAtMillis: Long,
)

data class AnimationTransactionResult(
    val success: Boolean,
    val appliedPreset: String?,
    val failedKey: String? = null,
    val message: String,
)

object AnimationTransactionEngine {
    val allowedPresets = setOf("0", "0.5", "1")
    val animationKeys = listOf(
        "window_animation_scale",
        "transition_animation_scale",
        "animator_duration_scale",
    )

    fun isAllowedPreset(value: String): Boolean = value.trim() in allowedPresets

    fun originalValueForKey(snapshot: AnimationScaleSnapshot, key: String): String? = when (key) {
        "window_animation_scale" -> snapshot.windowScale
        "transition_animation_scale" -> snapshot.transitionScale
        "animator_duration_scale" -> snapshot.animatorScale
        else -> null
    }
}
