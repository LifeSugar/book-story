// SPDX-License-Identifier: GPL-3.0-only
package ua.acclorite.book_story.ui.study

import org.json.JSONObject
import ua.acclorite.book_story.data.study.ReadingService

internal data class Definition(
    val sound: String, val part: String, val meaning: String, val example: String, val translation: String,
    val clue: String, val other: String
) {
    fun json(): JSONObject = JSONObject().put("pronunciation", sound).put("pos", part)
        .put("definition", meaning).put("clue", clue).put("example", example)
        .put("translation", translation).put("other", other)

    companion object {
        fun parse(raw: String): Definition {
            val body = raw.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
            require(body.startsWith('{') && body.endsWith('}'))
            val data = JSONObject(body)
            fun field(key: String): String {
                val value = data.opt(key)
                require(value is String && value.trim() != "null")
                return value.trim()
            }
            require(data.length() == 7)
            return Definition(field("pronunciation"), field("pos"), field("definition"),
                field("example"), field("translation"), field("clue"), field("other")).also {
                require(it.meaning.isNotBlank() && it.example.isNotBlank() && it.part.isNotBlank())
            }
        }
    }
}

internal data class SavedWord(
    val language: String, val model: String, val context: String, val definition: Definition
) {
    fun json(): JSONObject = JSONObject().put("language", language).put("model", model)
        .put("context", context).put("definition", definition.json())

    fun matches(query: String) = with(definition) {
        listOf(language, context, sound, part, meaning, clue, example, translation, other)
            .any { it.contains(query, ignoreCase = true) }
    }

    companion object {
        fun parse(data: JSONObject) = SavedWord(data.getString("language"), data.getString("model"),
            data.getString("context"), Definition.parse(data.getJSONObject("definition").toString()))
    }
}

internal data class WordQuery(val term: String, val language: String, val context: String)

// Anchor by source offset, including when the same word occurs several times.
// Only include nearby prose, never the whole section or the reader's notes.
internal fun wordContext(blocks: List<Piece>, focus: Mark): String {
    val first = focus.pieces.first()
    val last = focus.pieces.last()
    fun index(piece: Piece) = blocks.indexOfFirst {
        it.section == piece.section && piece.start >= it.start &&
            it.text.startsWith(piece.text, piece.start - it.start)
    }
    val a = index(first)
    val b = index(last)
    val selected = "⟦" + focus.quote.trim() + "⟧"
    if (a < 0 || b < a) return selected
    val limit = 240
    val start = first.start - blocks[a].start
    val end = last.start - blocks[b].start + last.text.length
    var left = blocks[a].text.substring(maxOf(0, start - limit), start)
    var right = blocks[b].text.substring(end, minOf(end + limit, blocks[b].text.length))
    for (i in a - 1 downTo maxOf(0, a - 3)) {
        if (left.length >= limit) break
        left = (blocks[i].text.takeLast(limit) + "\n" + left).takeLast(limit)
    }
    for (i in b + 1..minOf(blocks.lastIndex, b + 3)) {
        if (right.length >= limit) break
        right = (right + "\n" + blocks[i].text.take(limit)).take(limit)
    }
    if (left.firstOrNull()?.isLowSurrogate() == true) left = left.drop(1)
    if (right.lastOrNull()?.isHighSurrogate() == true) right = right.dropLast(1)
    return (left + selected + right).trim()
}

internal suspend fun lookup(api: ReadingService, query: WordQuery): Definition {
    val prompt = """你在为读者编写简明双语词条。释义语言为 ${query.language}。
        |只解释书摘中 ⟦ ⟧ 标记的这一次用法。先根据原句、搭配、语法和上下文判定语义，注意习语、隐喻、专名和词形。
        |严格按以下结构输出一个 JSON 对象。恰好七个键，所有值是单行字符串，无内容用空字符串。禁止数组、null、编号、标题、Markdown 和额外说明。
        |{"pronunciation":"","pos":"","definition":"","clue":"","example":"","translation":"","other":""}
        |pronunciation：该用法的音标（英语用 /IPA/）、带声调拼音或其他读音，不确定留空。
        |pos：该用法的简短词性或短语类型，必填。
        |definition：仅写此处最贴切的一个意思，一句简明自然的释义，勿重复词头或罗列义项。语境不足则明确写出可能性。
        |clue：用一句短话指出原句中支持这个意思的具体线索，不重复释义。缺乏线索就留空，不编造语境。
        |example：另造一个简短的原语言例句，使用相同义项，必填。
        |translation：例句译文，原语言与释义语言相同时留空。
        |other：仅在容易混淆时补充一个不同的常用义项，否则留空。
        |词性、释义、语境线索、译文和其他义项均使用指定释义语言。""".trimMargin()
    val raw = api.ask(prompt, query.context, query.term, dictionary = true)
    return try { Definition.parse(raw) }
    catch (_: Exception) { throw ReadingService.Failure("词典格式不完整，请重试或切换模型。") }
}
