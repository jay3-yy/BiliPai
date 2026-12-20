package com.android.purebilibili.data.repository.dualengine

import kotlin.math.exp
import kotlin.math.ln

enum class AuthorNameTier {
    NORMAL,
    MILD_FISH,
    DEFAULT_BILI,
    STRONG_FISH
}

data class AccountRiskResult(
    val nameTier: AuthorNameTier,
    val logOddsDelta: Float,
    val isPriorityReview: Boolean,
    val hits: List<ScoreHit>
)

/**
 * Calibrated author nickname + account level prior designed to fuse cleanly with the pure-text
 * ONNX model in log-odds space (`logit_final = logit(P_text) + logOddsDelta`).
 *
 * Why a separate prior instead of putting `author`/`level` into the BERT input?
 * In real Bilibili data, nearly all fish bots are Lv0–2 with fish-themed nicknames and most human
 * baseline comments are Lv5–6. Putting them inside the transformer causes shortcut collapse where
 * the model ignores the text entirely. Keeping text semantics and account risk orthogonal gives:
 *   - Same sentence + Lv5–6 + normal nickname  -> lowered probability -> ALLOW
 *   - Same sentence + Lv2–3 + fish nickname    -> raised probability & priority AI review -> BLOCK
 */
object AccountRiskScorer {

    /**
     * Validated on 2,097 unique real Bilibili authors (851 fish bots vs 1,246 human users):
     * 80.1% recall on fish-bot nicknames, 0 / 1,246 false positives on human nicknames.
     */
    private val RE_STRONG_FISH_NAME = Regex(
        """大肥[鱼魚]|肥[鱼魚]|(?:的|家[的之]?|の|de)[小大]?[肥胖傻蠢笨蓝白]?[鱼魚鲸鯨]|[鲸鯨][鱼魚]娘|哦[鲸鯨]|""" +
            """(?:白[米]?饭|干饭|摸鱼|token|dsh|deepseek|bot).{0,6}[鱼魚鲸鯨]|[鱼魚鲸鯨].{0,6}(?:白[米]?饭|干饭|token|dsh|deepseek|bot)|""" +
            """[鱼魚][鱼魚]|小[鱼魚]|小[鲸鯨]|本[鱼魚鲸鯨]""",
        RegexOption.IGNORE_CASE
    )

    private val RE_DEFAULT_BILI_NAME = Regex("""^bili_\d{6,}$""", RegexOption.IGNORE_CASE)
    private val RE_MILD_FISH_NAME = Regex("""[鱼魚鲸鯨]""")

    fun evaluate(meta: CommentMeta): AccountRiskResult {
        val name = meta.authorName.trim()
        val level = meta.authorLevel
        val hits = ArrayList<ScoreHit>(3)
        var delta = 0f

        val tier = when {
            name.isNotEmpty() && RE_STRONG_FISH_NAME.containsMatchIn(name) -> AuthorNameTier.STRONG_FISH
            name.isNotEmpty() && RE_DEFAULT_BILI_NAME.matches(name) -> AuthorNameTier.DEFAULT_BILI
            name.isNotEmpty() && RE_MILD_FISH_NAME.containsMatchIn(name) -> AuthorNameTier.MILD_FISH
            else -> AuthorNameTier.NORMAL
        }

        when (tier) {
            AuthorNameTier.STRONG_FISH -> {
                delta += 2.4f
                hits.add(ScoreHit("强肥鱼特征昵称(重点审核)", 2.4f))
            }
            AuthorNameTier.DEFAULT_BILI -> {
                delta += 0.8f
                hits.add(ScoreHit("默认随机昵称(bili_*)", 0.8f))
            }
            AuthorNameTier.MILD_FISH -> {
                delta += 0.6f
                hits.add(ScoreHit("昵称含单字鱼/鲸", 0.6f))
            }
            AuthorNameTier.NORMAL -> Unit
        }

        val suspectName = tier == AuthorNameTier.STRONG_FISH || tier == AuthorNameTier.DEFAULT_BILI
        when {
            level in 0..2 -> {
                val lvDelta = if (suspectName) 1.6f else 0.35f
                delta += lvDelta
                hits.add(ScoreHit(if (suspectName) "Lv${level}小号+可疑昵称" else "Lv${level}低等级", lvDelta))
            }
            level == 3 -> {
                val lvDelta = if (suspectName) 1.2f else 0.15f
                delta += lvDelta
                hits.add(ScoreHit(if (suspectName) "Lv3+可疑昵称" else "Lv3账号", lvDelta))
            }
            level == 5 -> {
                if (tier == AuthorNameTier.STRONG_FISH) {
                    delta += 0.2f
                    hits.add(ScoreHit("Lv5+肥鱼昵称(轻微加权)", 0.2f))
                } else {
                    delta -= 0.6f
                    hits.add(ScoreHit("Lv5真人可信加权", -0.6f))
                }
            }
            level >= 6 -> {
                if (tier == AuthorNameTier.STRONG_FISH) {
                    hits.add(ScoreHit("Lv6但昵称符合肥鱼(不减分)", 0f))
                } else {
                    delta -= 1.1f
                    hits.add(ScoreHit("Lv6老用户可信保护", -1.1f))
                }
            }
        }

        if (meta.isSenior && tier != AuthorNameTier.STRONG_FISH) {
            delta -= 0.5f
            hits.add(ScoreHit("硬核会员保护", -0.5f))
        }

        val isPriority = tier == AuthorNameTier.STRONG_FISH ||
            (tier == AuthorNameTier.DEFAULT_BILI && level in 0..3)

        return AccountRiskResult(
            nameTier = tier,
            logOddsDelta = delta,
            isPriorityReview = isPriority,
            hits = hits
        )
    }

    /**
     * Combines the pure-text ONNX probability with account nickname + level prior in log-odds space.
     * Inputs are clamped to [0.001, 0.999] for numerical stability.
     */
    fun fuseWithAiProbability(textProb: Float, risk: AccountRiskResult): Float {
        if (risk.logOddsDelta == 0f) return textProb.coerceIn(0f, 1f)
        val p = textProb.coerceIn(0.001f, 0.999f).toDouble()
        val logit = ln(p / (1.0 - p)) + risk.logOddsDelta.toDouble()
        val fused = 1.0 / (1.0 + exp(-logit))
        return fused.toFloat().coerceIn(0f, 1f)
    }
}
