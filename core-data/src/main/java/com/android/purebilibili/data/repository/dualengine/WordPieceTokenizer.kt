package com.android.purebilibili.data.repository.dualengine

import java.text.Normalizer

/** BERT-compatible WordPiece tokenizer for local comment classification. */
class WordPieceTokenizer(
    vocabLines: List<String>,
    private val maxLength: Int = 192,
    private val doLowerCase: Boolean = true,
) {
    private val vocab: HashMap<String, Long> = HashMap(vocabLines.size * 2)
    val padId: Long
    val unkId: Long
    val clsId: Long
    val sepId: Long

    init {
        for (i in vocabLines.indices) {
            val token = vocabLines[i].trimEnd('\r', '\n')
            if (token.isNotEmpty() && !vocab.containsKey(token)) {
                vocab[token] = i.toLong()
            }
        }
        padId = vocab["[PAD]"] ?: 0L
        unkId = vocab["[UNK]"] ?: 100L
        clsId = vocab["[CLS]"] ?: 101L
        sepId = vocab["[SEP]"] ?: 102L
    }

    fun tokenize(text: String): List<Long> {
        val basicTokens = basicTokenize(text)
        val out = ArrayList<Long>(minOf(basicTokens.size + 4, maxLength))
        for (token in basicTokens) {
            wordPiece(token, out)
            if (out.size >= maxLength - 2) break
        }
        return out
    }

    private fun basicTokenize(text: String): List<String> {
        val sb = StringBuilder(text.length * 2)
        var idx = 0
        while (idx < text.length) {
            val cp = text.codePointAt(idx)
            val charCount = Character.charCount(cp)
            idx += charCount
            if (cp == 0 || cp == 0xFFFD || isControl(cp)) continue
            if (isWhitespace(cp)) {
                sb.append(' ')
            } else if (isChineseChar(cp)) {
                sb.append(' ').appendCodePoint(cp).append(' ')
            } else {
                sb.appendCodePoint(cp)
            }
        }

        val rawPieces = sb.toString().trim().split(WHITESPACE_REGEX)
        val result = ArrayList<String>(rawPieces.size * 2)
        for (piece in rawPieces) {
            if (piece.isEmpty()) continue
            val normalized = if (doLowerCase) stripAccents(piece.lowercase()) else piece
            splitOnPunctuation(normalized, result)
        }
        return result
    }

    private fun stripAccents(token: String): String {
        val nfd = Normalizer.normalize(token, Normalizer.Form.NFD)
        val sb = StringBuilder(nfd.length)
        for (ch in nfd) {
            if (Character.getType(ch) != Character.NON_SPACING_MARK.toInt()) {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun splitOnPunctuation(text: String, out: MutableList<String>) {
        var i = 0
        val current = StringBuilder()
        while (i < text.length) {
            val cp = text.codePointAt(i)
            val count = Character.charCount(cp)
            if (isPunctuation(cp)) {
                if (current.isNotEmpty()) {
                    out.add(current.toString())
                    current.setLength(0)
                }
                out.add(String(Character.toChars(cp)))
            } else {
                current.appendCodePoint(cp)
            }
            i += count
        }
        if (current.isNotEmpty()) {
            out.add(current.toString())
        }
    }

    private fun wordPiece(token: String, out: MutableList<Long>) {
        if (token.length > 100) {
            out.add(unkId)
            return
        }
        val direct = vocab[token]
        if (direct != null) {
            out.add(direct)
            return
        }

        val subIds = ArrayList<Long>(4)
        var start = 0
        var isBad = false
        while (start < token.length) {
            var end = token.length
            var foundId: Long? = null
            while (start < end) {
                val substr = if (start > 0) "##${token.substring(start, end)}" else token.substring(start, end)
                val id = vocab[substr]
                if (id != null) {
                    foundId = id
                    break
                }
                end--
            }
            if (foundId == null) {
                isBad = true
                break
            }
            subIds.add(foundId)
            start = end
        }
        if (isBad) {
            out.add(unkId)
        } else {
            out.addAll(subIds)
        }
    }

    private fun isWhitespace(cp: Int): Boolean {
        return cp == ' '.code || cp == '\t'.code || cp == '\n'.code || cp == '\r'.code ||
            Character.getType(cp) == Character.SPACE_SEPARATOR.toInt()
    }

    private fun isControl(cp: Int): Boolean {
        if (cp == '\t'.code || cp == '\n'.code || cp == '\r'.code) return false
        val t = Character.getType(cp)
        return t == Character.CONTROL.toInt() || t == Character.FORMAT.toInt()
    }

    private fun isPunctuation(cp: Int): Boolean {
        if ((cp in 33..47) || (cp in 58..64) || (cp in 91..96) || (cp in 123..126)) return true
        val t = Character.getType(cp)
        return t == Character.CONNECTOR_PUNCTUATION.toInt() ||
            t == Character.DASH_PUNCTUATION.toInt() ||
            t == Character.START_PUNCTUATION.toInt() ||
            t == Character.END_PUNCTUATION.toInt() ||
            t == Character.INITIAL_QUOTE_PUNCTUATION.toInt() ||
            t == Character.FINAL_QUOTE_PUNCTUATION.toInt() ||
            t == Character.OTHER_PUNCTUATION.toInt()
    }

    private fun isChineseChar(cp: Int): Boolean {
        return (cp in 0x4E00..0x9FFF) ||
            (cp in 0x3400..0x4DBF) ||
            (cp in 0x20000..0x2A6DF) ||
            (cp in 0x2A700..0x2B73F) ||
            (cp in 0x2B740..0x2B81F) ||
            (cp in 0x2B820..0x2CEAF) ||
            (cp in 0xF900..0xFAFF) ||
            (cp in 0x2F800..0x2FA1F)
    }

    companion object {
        private val WHITESPACE_REGEX = Regex("\\s+")
    }
}
