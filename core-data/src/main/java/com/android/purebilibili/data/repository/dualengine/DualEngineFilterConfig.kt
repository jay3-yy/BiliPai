package com.android.purebilibili.data.repository.dualengine

/** Dual-engine thresholds calibrated in the standalone BlockerAI filter. */
data class DualEngineFilterConfig(
    val heuristicThreshold: Float = 3.0f,
    val highLikeProtect: Int = 200,
    val aiThreshold: Float = DEFAULT_AI_THRESHOLD,
    val aiGrayMinScore: Float = -1.8f,
    val aiMinLength: Int = 6,
    val accountRiskEnabled: Boolean = true,
) {
    companion object {
        const val DEFAULT_AI_THRESHOLD = 0.50f
        const val MIN_AI_THRESHOLD = 0.50f
        const val MAX_AI_THRESHOLD = 0.95f

        fun clampAiThreshold(value: Float): Float = value.coerceIn(MIN_AI_THRESHOLD, MAX_AI_THRESHOLD)
    }

    fun normalized(): DualEngineFilterConfig = copy(
        heuristicThreshold = heuristicThreshold.coerceIn(1.5f, 8.0f),
        highLikeProtect = highLikeProtect.coerceIn(0, 100_000),
        aiThreshold = clampAiThreshold(aiThreshold),
        aiGrayMinScore = aiGrayMinScore.coerceIn(-4.0f, 6.0f),
        aiMinLength = aiMinLength.coerceIn(4, 120),
    )
}
