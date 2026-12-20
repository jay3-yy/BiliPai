package com.android.purebilibili.data.repository.dualengine

enum class DualEngineMatchReason {
    NONE,
    HEURISTIC_SCORE,
    LOCAL_AI_MODEL,
}

data class DualEngineEvaluation(
    val blocked: Boolean,
    val reason: DualEngineMatchReason,
    val heuristicScore: Float = 0f,
    val inAiGrayZone: Boolean = false,
    val aiProbability: Float? = null,
)

/**
 * Hybrid decision path from BlockerAI: heuristic high-confidence hits fold immediately,
 * remaining gray-zone comments are reviewed by the local ONNX model.
 */
object CommentFilterEngine {
    private val RE_QUOTE = Regex("""^回复\s*@[\s\S]{0,40}?\s*[:：]\s*""")

    fun stripQuotePrefix(full: String): String {
        if (full.length >= 2 && full[0] == '回' && full[1] == '复') {
            val match = RE_QUOTE.find(full)
            if (match != null && match.range.first == 0) {
                return full.substring(match.range.last + 1)
            }
        }
        return full
    }

    fun formatAiInput(meta: CommentMeta): String = stripQuotePrefix(meta.message).trim()

    fun evaluateHybrid(meta: CommentMeta, config: DualEngineFilterConfig = DualEngineFilterConfig()): DualEngineEvaluation {
        val normalized = config.normalized()
        val cleanBodyLen = stripQuotePrefix(meta.message).trim().length
        val scoreRes = HeuristicScorer.score(meta, normalized)
        val accountRisk = if (normalized.accountRiskEnabled) AccountRiskScorer.evaluate(meta) else null
        val priorityReview = accountRisk?.isPriorityReview == true
        if (scoreRes.totalScore >= normalized.heuristicThreshold) {
            return DualEngineEvaluation(
                blocked = true,
                reason = DualEngineMatchReason.HEURISTIC_SCORE,
                heuristicScore = scoreRes.totalScore,
            )
        }
        val inGrayZone = (priorityReview && cleanBodyLen >= 4) ||
            (cleanBodyLen >= normalized.aiMinLength && scoreRes.totalScore >= normalized.aiGrayMinScore)
        return DualEngineEvaluation(
            blocked = false,
            reason = DualEngineMatchReason.NONE,
            heuristicScore = scoreRes.totalScore,
            inAiGrayZone = inGrayZone,
        )
    }

    fun applyAiProbability(
        evaluation: DualEngineEvaluation,
        meta: CommentMeta,
        textProb: Float,
        config: DualEngineFilterConfig = DualEngineFilterConfig(),
    ): DualEngineEvaluation {
        if (evaluation.blocked || !evaluation.inAiGrayZone) return evaluation
        val normalized = config.normalized()
        val finalProb = if (normalized.accountRiskEnabled) {
            AccountRiskScorer.fuseWithAiProbability(textProb, AccountRiskScorer.evaluate(meta))
        } else {
            textProb
        }
        return if (finalProb >= normalized.aiThreshold) {
            evaluation.copy(
                blocked = true,
                reason = DualEngineMatchReason.LOCAL_AI_MODEL,
                inAiGrayZone = false,
                aiProbability = finalProb,
            )
        } else {
            evaluation.copy(aiProbability = finalProb, inAiGrayZone = false)
        }
    }
}
