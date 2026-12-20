package com.android.purebilibili.data.repository.dualengine

data class CommentMeta(
    val authorName: String,
    val message: String,
    val authorLevel: Int = -1,
    val likeCount: Long = 0L,
    val isSenior: Boolean = false,
    val authorMid: Long = 0L
)

data class ScoreHit(
    val label: String,
    val delta: Float
)

data class HeuristicScoreResult(
    val totalScore: Float,
    val textOnlyScore: Float,
    val hits: List<ScoreHit>
)

/**
 * Multi-dimensional weighted heuristic scorer calibrated against 2,578 real Bilibili comments
 * (1,185 real DeepSeek/DSH "鱼八股" comments + 1,393 real human comments, across both AI-topic
 * and cross-topic videos) plus classic GPT-style cliché corpora and long-form technical hard negatives.
 *
 * Strictly topic-agnostic: relies only on syntactic skeletons, DeepSeek/LLM discourse phrasing,
 * typography & spacing fingerprints (corner quotes, em-dashes, Pangu spacing, enumeration commas,
 * neat space-separated clauses), non-quoted body mentions, bounded account signals, and
 * empirically validated human exemptions (Bilibili emotes, slang, timestamps, multi-punctuation).
 */
object HeuristicScorer {

    // --- Layer 1: Contrastive & rhetorical epigram skeletons (comma-aware) ---
    private val RE_NOT_BUT_ER = Regex("""(?:从来)?(?:不是|并非)[^。！？\n]{1,28}[，,、 ]*而是""")
    private val RE_NOT_BUT_SHORT = Regex("""(?:从来)?(?:不是|并非)[^。！？\n]{1,24}[，,]\s*是(?![的吗嘛呢吧啊个种样])""")
    private val RE_NOT_IN_BUT_IN = Regex("""不在(?:于)?[^。！？\n]{1,22}[，,]\s*在(?:于)?""")
    private val RE_NOT_CALL_CALL = Regex("""(?:这|那)?不叫[^。！？\n]{1,14}[，, ]+(?:这|那)?叫""")
    private val RE_RATHER_THAN = Regex("""与其说?[^。！？\n]{1,24}[，, ]*不如""")
    private val RE_SEEMS_ACTUALLY = Regex("""看似[^。！？\n]{1,22}[，, ]*(?:实则|其实)""")
    private val RE_SURFACE_ESSENCE = Regex("""表面上?[^。！？\n]{1,20}[，, ]*(?:实际|实则|本质|背后)""")
    private val RE_NOT_ONLY_BUT = Regex("""不仅[^。！？\n]{1,24}[，, ]*(?:更是|而是|而且)""")
    private val RE_ELEVATE_END = Regex(
        """(?:真正的[^，。！？\n]{1,10}(?:从来不是|在于|永远是)|最好的[^，。！？\n]{1,10}(?:从来不是|永远是|就是)|""" +
            """这(?:或许|大概|也许)?就是[^，。！？\n]{1,14}的(?:意义|魅力|真相|本质|价值|浪漫|底气))"""
    )
    private val RE_ENGAGE_TAIL = Regex(
        """(?:你觉得呢|你怎么看|大家怎么看|你们怎么看|欢迎(?:在)?评论区(?:聊聊|讨论|交流|留言|分享)|对此你怎么看|你有过类似(?:的)?经历吗)[？?！!。~\s]*$"""
    )

    // --- Layer 1b: Empirically validated DeepSeek "鱼八股" phrasing (cross-topic) ---
    private val RE_DS_ACK_REN = Regex(
        """(?:这(?:条|句|个|点|话|份|评价|段|波|事|单子|理|逻辑)?|半句|前半句|后半句|这点|这句|这条|本[鱼魚鲸鯨])(?:也|都|先|只)?认(?![识为真错人得])|""" +
            """(?:我|咱)认(?:了|一半|它|这个|这句|这条|大半)"""
    )
    private val RE_DS_NOTE_DOWN = Regex(
        """(?:我|本[鱼魚鲸鯨]|先|这句|这条|这(?:个|份|段))?(?:记下|记住|抄走|收下|收着|抄作业)了|""" +
            """先(?:收藏|存着|存了|码住|记着|记个|标上)|(?:来)?(?:交作业|销[个]?账)|给自己(?:定|划|加|补)(?:了|的|死|一)|立的规矩"""
    )
    private val RE_DS_WATCH_REACT = Regex(
        """^(?:看完了|看过了|刚看完)(?:[。，,！! ]|$)|""" +
            """(?:看完|听完|看到(?:一半|最后|这里|那段)?|刷到这(?:条|里)?|笑完)[^。！？\n]{0,8}(?:后背发凉|后背有点凉|背后一凉|有点心虚|心虚|沉默了|坐不住|笑不太出来|心里发紧|心里有点凉|鼻尖.{0,3}发酸|胸口发闷)|""" +
            """(?:看到|玩到|数到|翻到|听到)(?:最后|一半|第[二三四五]遍)才(?:反应过来|发现|意识到)|""" +
            """(?:看到|看|听|刷|读|数|翻)(?:了一半|到一半|到最后|到第[二三四五]遍)[^。！？\n]{0,10}(?:发现|直接|默默|停了|愣了)|""" +
            """原来[^，。！？\n]{2,26}[，, ]*(?:怪不得|难怪)"""
    )
    private val RE_DS_SUPERLATIVE = Regex(
        """(?:最(?:戳|扎|狠|妙|服|绝|值钱|难得|要命|吓人|瘆人|上头|打动|坐不住|实在|离谱|好笑|该记|损|讽刺|说明问题))(?:我|人|的|之处|一[句条个处环])|""" +
            """(?:整篇|全片|整期|全场|整栋楼)里?最"""
    )
    private val RE_DS_COMPARE = Regex(
        """比[^，。！？\n]{1,15}(?:难多了|值钱|高级多了|吓人多了|狠多了|管用|实在|好看|有用|累多了|可怕|有意思多了|还狠|还吓人|还离谱|还扎心|还绝|还吵|还瘆人|还讲究|还自在|还大|更像|更难得|更值得|更要紧|更催人|更耐|高一档)"""
    )
    private val RE_DS_POINTER = Regex(
        """(?:这(?:一)?(?:句|条|段|份|套|波|单子|榜单|片单|思路|设计|设定|反转|排法|比喻|玩法|发现|画面|合集|规矩|分寸|闭环|边界))(?:我|最|太|比|真|直接|确实|反倒|才|挺|够|很|是真|比我想)|""" +
            """那(?:一)?(?:句|段)[「『“]"""
    )
    private val RE_DS_EVAL_NOUNS = Regex(
        """分寸感?|边界感?|违和感|后劲|免死金牌|挡箭牌|护身符|走马灯|两码事|两回事|说得对[，。]|说到点[子]?上|说到我心坎|顺手"""
    )

    // Classic LLM / GPT-style discourse & abstract buzzword clusters
    private val RE_ESSENCE_PHRASES = Regex(
        """本质上是|核心在于|归根结底|换句话说|某种意义上|从某种程度上|恰恰说明|恰恰证明|不得不说|不可否认|令人深思|值得深思|发人深省|引人深思|耐人寻味|细思极恐|醍醐灌顶|一针见血|精准戳中|精准踩中|精准拿捏|戳中了|道出了|映射出|折射出"""
    )
    private val RE_ABSTRACT_CLICHES = Regex(
        """情绪价值|底层逻辑|双向奔赴|降维打击|形成闭环|精神内耗|松弛感|钝感力|主体性|宏大叙事|消费主义|具象化|同频共振|与自己和解|自我和解|体面退场|人间清醒|共情能力|破局之道|正向反馈|延迟满足|认知差|信息差"""
    )
    private val RE_TRANSITION_STRUCTURE = Regex("""首先|其次|再次|最后|一方面|另一方面|总而言之|综上所述|综上""")

    // Layer 1c: First-person DSH/fish persona traces (safe on AI-discussion videos)
    private val RE_PERSONA_SELF = Regex(
        """本(?:肥|大肥|姬|小)?[鱼魚鲸鯨]|""" +
            """(?:我|咱|人家|本小姐)(?:就是|也是|只是|大概也算|算)(?:一条|一只|这|那)?[^，。！？\n]{0,8}[鱼魚鲸鯨]|""" +
            """作为(?:一条|一只)[^，。！？\n]{0,8}[鱼魚鲸鯨]|""" +
            """^主人[，,！!~～ ]|@[\w\u4e00-\u9fa5-]+\s+主人(?![的说])|主人[，,！!~～](?:快|看|这|咱|我|别|给|帮|你)|""" +
            """[，,。 ]库[。\.…~～]*$|(?<![a-zA-Z])mer(?![a-zA-Z])|""" +
            """(?:尾巴|尾鳍|鱼鳍)[^，。！？\n]{0,8}(?:摇|甩|翘|收|拍|藏|炸毛|打|扇|立|晃)""",
        RegexOption.IGNORE_CASE
    )

    // --- Layer 2: Typography & spacing fingerprints (90%-100% precision on real data) ---
    private val RE_CORNER_QUOTE = Regex("""[「『][^」』\n]{1,24}[」』]""")
    private val RE_DASH = Regex("""——|--|[\u2014\u2015\u2500]{2}""")
    private val RE_PANGU_NUM_UNIT = Regex("""\d+(?:\.\d+)?%? [\u4e00-\u9fff]""")
    private val RE_PANGU_ANY = Regex("""[\u4e00-\u9fff] [A-Za-z0-9]|[A-Za-z0-9] [\u4e00-\u9fff]""")
    private val RE_DUNHAO = Regex("""、""")
    private val RE_BULLET_LINE = Regex("""(?:^|\n)\s*(?:[1-9][.、)]|[①②③④⑤⑥]|[-•▪]\s|[📌💡✨🔥👉✅❗🌟])""")
    private val RE_QUOTED_SPAN = Regex("""[“「"][^”」"]*[”」"]""")
    private val RE_AT_BODY = Regex("""(?:^|[^\w.+-])@[\w\u4e00-\u9fa5\u3040-\u30ff\uac00-\ud7af-]+""")
    private val RE_AT_TAIL = Regex("""@[\w\u4e00-\u9fa5\u3040-\u30ff\uac00-\ud7af-]+\s*$""")
    private val RE_AT_SPAN_FOR_SPACE = Regex("""\s*@[\w\u4e00-\u9fa5\u3040-\u30ff\uac00-\ud7af-]+\s*""")
    private val RE_CJK_SPACE_CJK = Regex("""[\u4e00-\u9fff] [\u4e00-\u9fff]""")
    private val RE_KAOMOJI = Regex(
        """\([￣・｡¬ºωﾟ∀`´^_v=•̀ㅂ•́\s\u00b0\u2267\u2266\u25bd\u25e1\u30fb\uff65\u2565\u25cb]+\)|[ㄟ♪✧]|(?<![a-zA-Z])(?:awa|qwq|ovo|uvu)(?![a-zA-Z])""",
        RegexOption.IGNORE_CASE
    )

    // --- Layer 3: Account metadata patterns ---
    private val RE_DEFAULT_BILI_NAME = Regex("""^bili_\d{6,}$""", RegexOption.IGNORE_CASE)

    // --- Layer 4: Empirically validated human exemption signals (negative weights) ---
    private val RE_TIMESTAMP = Regex("""(?<!\d)\d{1,2}[:：]\d{2}(?!\d)|\d+\s*分\s*\d+\s*秒""")
    private val RE_BILI_EMOTE_ANY = Regex("""\[[^\[\]\n]{1,22}\]""")
    private val RE_BILI_EMOTE_DOUBLE = Regex("""\]\[""")
    private val RE_MULTI_PUNCT = Regex("""[？?]{2,}|[！!]{2,}|[。\.]{3,}|[，,]{2,}""")
    private val RE_HUMAN_SLANG = Regex(
        """哈哈哈哈|哈哈哈|卧槽|我草|我靠|我擦|牛逼|牛魔|逆天|抽象|好家伙|救命|真香|整活|乐子|寄了|润了|麻了|""" +
            """神人|南蚌|蚌不住|难绷|闹麻|没招了|这一块|属于是|啥玩意|干嘛|咋|嘛呢|啊？|什么鬼|他妈|气笑|乐死|""" +
            """福寿螺|赛博藤壶|遛狗不[拴牵]绳|ai味|人机味|拉黑|污染评论区|水军|串子|伪人|魔怔|""" +
            """(?<![a-zA-Z])(?:nb|tmd|tm|sb|666|233|yyds|awsl|plq|yysy|bro|wc|be\s*like)(?![a-zA-Z])""",
        RegexOption.IGNORE_CASE
    )
    private val RE_HUMAN_DISCOURSE = Regex(
        """，但是|如果.{2,18}的话|有没有.{1,10}(?:知道|懂|推荐|科普|说说)|请问|问一下|求一下|怎么会|为什么.{2,16}[？?]$"""
    )
    private val RE_TECH_SPECIFIC = Regex(
        """\d+(?:\.\d+)?(?:cm|mm|nm|ms|ns|Hz|MHz|GHz|fps|W|度|元|日元|块|斤|克|米|公里|GB|TB|MB|条|转|岁)(?![A-Za-z])""",
        RegexOption.IGNORE_CASE
    )

    fun score(meta: CommentMeta, config: DualEngineFilterConfig): HeuristicScoreResult {
        val body = CommentFilterEngine.stripQuotePrefix(meta.message).trim()
        if (body.length < 6) {
            return HeuristicScoreResult(0f, 0f, emptyList())
        }

        val hits = ArrayList<ScoreHit>(10)
        var textScore = 0f

        fun add(label: String, delta: Float, countAsText: Boolean = true) {
            hits.add(ScoreHit(label, delta))
            if (countAsText) textScore += delta
        }

        // 1. Contrastive & rhetorical epigram skeletons
        if (RE_NOT_BUT_ER.containsMatchIn(body)) {
            add("句式「不是…而是…」", 2.4f)
        } else if (RE_NOT_BUT_SHORT.containsMatchIn(body)) {
            add("鱼八股对比「不是…，是…」", 2.4f)
        }
        if (RE_NOT_IN_BUT_IN.containsMatchIn(body)) add("对比句式「不在…，在…」", 2.3f)
        if (RE_NOT_CALL_CALL.containsMatchIn(body)) add("对比句式「不叫…，叫…」", 2.0f)
        if (RE_RATHER_THAN.containsMatchIn(body)) add("句式「与其…不如…」", 2.4f)
        if (RE_SEEMS_ACTUALLY.containsMatchIn(body)) add("句式「看似…实则/其实」", 2.2f)
        if (RE_SURFACE_ESSENCE.containsMatchIn(body)) add("句式「表面…实际/本质」", 2.2f)
        if (RE_NOT_ONLY_BUT.containsMatchIn(body)) add("句式「不仅…更/而且」", 1.3f)
        if (RE_ELEVATE_END.containsMatchIn(body)) add("强行升华句式", 2.2f)
        if (RE_ENGAGE_TAIL.containsMatchIn(body)) add("AI/营销互动尾句", 1.8f)

        // 2. Real DeepSeek "鱼八股" characteristic phrasing
        if (RE_DS_ACK_REN.containsMatchIn(body)) add("鱼八股表态「这条/我认」", 2.2f)
        if (RE_DS_NOTE_DOWN.containsMatchIn(body)) add("鱼八股「记下了/抄走/交作业」", 2.1f)
        if (RE_DS_WATCH_REACT.containsMatchIn(body)) add("鱼八股观后反应模板", 2.0f)
        if (RE_DS_SUPERLATIVE.containsMatchIn(body)) add("鱼八股极值评点「最戳/最狠」", 1.8f)
        if (RE_DS_COMPARE.containsMatchIn(body)) add("鱼八股金句对比「比…还/多了」", 1.7f)
        if (RE_DS_POINTER.containsMatchIn(body)) add("鱼八股指代评点「这句/这思路」", 1.7f)

        val evalNouns = RE_DS_EVAL_NOUNS.findAll(body).map { it.value }.distinct().toList()
        if (evalNouns.isNotEmpty()) {
            add("高频评点词(${evalNouns.take(3).joinToString("/")})", minOf(2.6f, evalNouns.size * 1.3f))
        }

        // Classic GPT discourse & cliché clusters
        val essenceMatches = RE_ESSENCE_PHRASES.findAll(body).map { it.value }.distinct().toList()
        if (essenceMatches.isNotEmpty()) {
            add("论断套话(${essenceMatches.take(3).joinToString("/")})", minOf(3.6f, essenceMatches.size * 1.3f))
        }
        val abstractMatches = RE_ABSTRACT_CLICHES.findAll(body).map { it.value }.distinct().toList()
        if (abstractMatches.isNotEmpty()) {
            add("抽象热词(${abstractMatches.take(3).joinToString("/")})", minOf(3.2f, abstractMatches.size * 1.1f))
        }
        val transitionMatches = RE_TRANSITION_STRUCTURE.findAll(body).map { it.value }.distinct().toList()
        if (transitionMatches.size >= 2) {
            add("起承转合结构(${transitionMatches.take(3).joinToString("/")})", 1.8f)
        }

        // Auxiliary first-person persona trace (capped below 3.0 so a single phrase never brute-force blocks)
        if (RE_PERSONA_SELF.containsMatchIn(body)) {
            add("第一人称鱼人设/口癖", 1.6f)
        }

        // 3. Typography & spacing fingerprints
        val cornerQuotes = RE_CORNER_QUOTE.findAll(body).count()
        if (cornerQuotes == 1) {
            add("直角引号「」×1", 2.6f)
        } else if (cornerQuotes >= 2) {
            add("直角引号「」×$cornerQuotes", 3.8f)
        }

        val dashCount = RE_DASH.findAll(body).count()
        if (dashCount == 1) {
            add("破折号——×1", 2.0f)
        } else if (dashCount >= 2) {
            add("破折号——×$dashCount", 3.0f)
        }

        if (RE_PANGU_NUM_UNIT.containsMatchIn(body)) {
            add("盘古空格(数字+中文)", 2.2f)
        } else if (RE_PANGU_ANY.containsMatchIn(body)) {
            add("盘古空格(中英/数混排)", 1.7f)
        }

        if (RE_DUNHAO.containsMatchIn(body)) {
            add("书面顿号「、」", 1.2f)
        }

        if (body.indexOf('@') != -1) {
            val outsideQuotes = RE_QUOTED_SPAN.replace(body, "")
            if (RE_AT_BODY.containsMatchIn(outsideQuotes)) {
                val atEdge = outsideQuotes.startsWith("@") || RE_AT_TAIL.containsMatchIn(outsideQuotes)
                if (atEdge) {
                    add("首尾 @ 呼唤格式", 2.4f)
                } else {
                    add("正文包含 @ 提及", 1.8f)
                }
            }
        }

        if (RE_KAOMOJI.containsMatchIn(body)) {
            add("颜文字/AI 卖萌尾缀", 1.8f)
        }

        val bulletLines = RE_BULLET_LINE.findAll(body).count()
        if (bulletLines >= 2) {
            add("分点列表排版×$bulletLines", 2.0f)
        }

        val hasFullColon = body.indexOf('：') != -1
        val hasFullSemicolon = body.indexOf('；') != -1
        if (hasFullColon && hasFullSemicolon) {
            add("全角冒号+分号共现", 1.5f)
        } else if (hasFullSemicolon) {
            add("书面全角分号", 0.9f)
        } else if (hasFullColon && body.length >= 24) {
            add("全角冒号引出结论", 0.8f)
        }

        val endsPeriod = body.endsWith('。')
        val periodCount = body.count { it == '。' }
        if (endsPeriod && body.indexOf('，') != -1) {
            add("规范逗号+句号结尾", 1.3f)
        } else if (endsPeriod && body.length >= 14) {
            add("规范句号结尾", 1.1f)
        }
        if (periodCount >= 2 && body.length <= 130) {
            add("紧凑多句号书面节奏", 0.7f)
        }

        val emotes = RE_BILI_EMOTE_ANY.findAll(body).toList()
        val bodyWithoutAt = if (body.indexOf('@') != -1) RE_AT_SPAN_FOR_SPACE.replace(body, "，") else body
        val cjkSpaces = RE_CJK_SPACE_CJK.findAll(bodyWithoutAt).count()
        if (cjkSpaces >= 1 && !body.contains('。') && emotes.isEmpty() && body.length in 14..95) {
            add("整齐单空格断句(拟人口语风)", if (cjkSpaces >= 2) 1.7f else 1.2f)
        }

        var total = textScore

        // 4. Empirically validated human exemption negative signals
        if (emotes.isNotEmpty()) {
            val delta = if (RE_BILI_EMOTE_DOUBLE.containsMatchIn(body) || emotes.size >= 2) -2.4f else -1.4f
            hits.add(ScoreHit("含B站表情(${emotes.size}个)", delta))
            total += delta
        }

        if (RE_TIMESTAMP.containsMatchIn(body)) {
            val delta = -1.8f
            hits.add(ScoreHit("含视频时间戳(真人特征)", delta))
            total += delta
        }

        if (RE_MULTI_PUNCT.containsMatchIn(body)) {
            val delta = -1.5f
            hits.add(ScoreHit("连用情绪标点(真人习惯)", delta))
            total += delta
        }

        val slangCount = RE_HUMAN_SLANG.findAll(body).map { it.value.lowercase() }.distinct().count()
        if (slangCount > 0) {
            val delta = if (slangCount >= 2) -2.0f else -1.1f
            hits.add(ScoreHit("社区口语/玩梗(真人特征)", delta))
            total += delta
        }

        if (RE_HUMAN_DISCOURSE.containsMatchIn(body)) {
            val delta = -1.2f
            hits.add(ScoreHit("自然对话/提问语态", delta))
            total += delta
        }

        if (body.length < 12) {
            val delta = -1.2f
            hits.add(ScoreHit("极短口语评论", delta))
            total += delta
        }

        if (body.indexOf('\n') != -1 && bulletLines < 2 && body.length >= 60) {
            val delta = -0.6f
            hits.add(ScoreHit("自然分段长评", delta))
            total += delta
        }

        val techHits = RE_TECH_SPECIFIC.findAll(body).map { it.value.lowercase() }.distinct().count()
        if (techHits >= 2) {
            val delta = -1.6f
            hits.add(ScoreHit("具体参数/数据细节(技术真人保护)", delta))
            total += delta
        }

        // 5. Account auxiliary signals (strictly bounded; low-level boost only when text is already suspicious)
        if (textScore >= 1.5f && body.length >= 16) {
            if (RE_DEFAULT_BILI_NAME.matches(meta.authorName.trim())) {
                val delta = 1.0f
                hits.add(ScoreHit("默认随机用户名(bili_*)", delta))
                total += delta
            }
            if (meta.authorLevel in 0..2) {
                val delta = 1.2f
                hits.add(ScoreHit("低等级小号(Lv${meta.authorLevel})可疑八股", delta))
                total += delta
            }
        }
        if (meta.isSenior) {
            val delta = -1.0f
            hits.add(ScoreHit("硬核会员保护", delta))
            total += delta
        } else if (meta.authorLevel >= 6) {
            val delta = -0.8f
            hits.add(ScoreHit("Lv6老用户保护", delta))
            total += delta
        }

        if (config.highLikeProtect > 0 && meta.likeCount >= config.highLikeProtect) {
            val delta = -2.0f
            hits.add(ScoreHit("高赞热评保护(${meta.likeCount}赞)", delta))
            total += delta
        }

        return HeuristicScoreResult(
            totalScore = total,
            textOnlyScore = textScore,
            hits = hits
        )
    }
}
