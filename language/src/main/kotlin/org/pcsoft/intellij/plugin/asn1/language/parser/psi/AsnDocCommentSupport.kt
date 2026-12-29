/*
 * Copyright (c) KleinerHacker alias Pfeiffer C Soft 2026.
 * This work is licensed under the Apache License, Version 2.0.
 * You may not use this file except in compliance with the License.
 * You may obtain a copy of the License at:
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, this software is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and limitations.
 */

package org.pcsoft.intellij.plugin.asn1.language.parser.psi

import com.intellij.openapi.util.TextRange
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocCommentTag
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocTag

private const val DOC_COMMENT_PREFIX = "/**"
private const val EMPTY_BLOCK_COMMENT = "/**/"

/** What may stand in front of a tag at the start of a line: blanks, the opening of the comment or asterisks. */
private const val LINE_PREFIX = """[ \t]*(?:/\*\*+|\*+)?[ \t]*"""

/**
 * Reads the text of a documentation comment. Works on any text, also on a comment that is still being typed.
 */
object AsnDocCommentSupport {
    private val BLOCK_TAG = Regex("""(?m)^$LINE_PREFIX(@([A-Za-z][A-Za-z0-9-]*))""")
    private val INLINE_REF = Regex("""(?<![A-Za-z0-9_.])@ref(?![A-Za-z0-9_-])""", RegexOption.IGNORE_CASE)
    private val RUNNING_TAG = Regex("""(?<![A-Za-z0-9_./])@([A-Za-z][A-Za-z0-9-]*)""")
    private val VALUE = Regex("""[ \t]*(?::[ \t]*)?&?([A-Za-z](?:-?[A-Za-z0-9])*)""")

    /** The first word behind `@see`, if it is a name which stands for itself, e.g. not the start of an address. */
    private val SEE_NAME =
        Regex("""[ \t]*(?::[ \t]*)?([A-Za-z](?:-?[A-Za-z0-9])*)(?=[,;:.!?)]*(?:\s|\*/|$))""")

    /** The first line of a fenced block of code; behind backticks no further one may follow in the line. */
    private val FENCE = Regex("""^$LINE_PREFIX(```(?=[^`]*$)|~~~)""")
    private val INLINE_CODE = Regex("""`[^`]+`""")

    private val REF_CONTEXT = Regex(
        """(?<![A-Za-z0-9_.])@ref(?:[ \t]*:[ \t]*|[ \t]+)&?([A-Za-z0-9-]*)$""",
        RegexOption.IGNORE_CASE,
    )
    private val FIELD_CONTEXT = Regex(
        """^$LINE_PREFIX@(?:field|param)(?:[ \t]*:[ \t]*|[ \t]+)&?([A-Za-z0-9-]*)$""",
        RegexOption.IGNORE_CASE,
    )
    private val SEE_CONTEXT = Regex(
        """^$LINE_PREFIX@see(?:[ \t]*:[ \t]*|[ \t]+)([A-Za-z0-9-]*)$""",
        RegexOption.IGNORE_CASE,
    )
    private val TAG_CONTEXT = Regex("""^$LINE_PREFIX@([A-Za-z-]*)$""")
    private val INLINE_CONTEXT = Regex("""(?<![A-Za-z0-9_.])@([A-Za-z-]*)$""")

    /** The kind of thing that may be written at a position of a documentation comment. */
    enum class CompletionKind {
        /** A tag at the start of a line. */
        TAG,

        /** A tag in the middle of a text. */
        INLINE_TAG,

        /** The name behind `@ref`. */
        REF,

        /** The name behind `@field` or `@param`. */
        FIELD,

        /** A name as the first word behind `@see`. */
        SEE,
    }

    /**
     * What may be completed at a position.
     *
     * @property kind what is written there
     * @property prefix the part of it that is typed already
     */
    data class CompletionContext(val kind: CompletionKind, val prefix: String)

    /**
     * Whether [text] is a documentation comment: a block comment opened the JavaDoc way, with a second asterisk. The
     * empty comment `/**/` is none.
     */
    fun isDocComment(text: CharSequence): Boolean =
        text.startsWith(DOC_COMMENT_PREFIX) && !text.startsWith(EMPTY_BLOCK_COMMENT)

    /**
     * The tags of the documentation comment [text] in the order they are written, empty if [text] is no documentation
     * comment. A tag stands at the start of a line, only `@ref` is also read in the middle of a text. Nothing in code is
     * a tag.
     */
    fun tagsOf(text: CharSequence): List<AsnDocCommentTag> {
        if (!isDocComment(text)) return emptyList()
        val code = codeRangesOf(text)
        val blockTags = BLOCK_TAG.findAll(text).mapNotNull { match ->
            val range = match.groups[1]?.range ?: return@mapNotNull null
            if (code.any { range.first in it }) return@mapNotNull null
            tagAt(text, range, match.groupValues[2], inline = false)
        }.toList()
        val starts = blockTags.map { it.tagRange.startOffset }.toSet()
        val inlineTags = INLINE_REF.findAll(text)
            .filter { match -> match.range.first !in starts && code.none { match.range.first in it } }
            .map { tagAt(text, it.range, it.value.drop(1), inline = true) }
        return (blockTags + inlineTags).sortedBy { it.tagRange.startOffset }
    }

    /**
     * The `@see` tags of the documentation comment [text] whose first word may name a definition, with that word as
     * [AsnDocCommentTag.value]. Whether it does is decided by who reads it, otherwise it is just text; therefore
     * [tagsOf] gives `@see` no value.
     */
    fun seeNamesOf(text: CharSequence): List<AsnDocCommentTag> =
        tagsOf(text).filter { it.tag == AsnDocTag.SEE }.mapNotNull { tag ->
            val name = SEE_NAME.matchAt(text, tag.tagRange.endOffset)?.groups?.get(1) ?: return@mapNotNull null
            tag.copy(value = name.value, valueRange = TextRange(name.range.first, name.range.last + 1))
        }

    /**
     * The known tags of the documentation comment [text] which are written in the middle of a text, where they are not
     * read: all of them but `@ref`. Nothing in code is a tag.
     */
    fun misplacedTagsOf(text: CharSequence): List<AsnDocCommentTag> {
        if (!isDocComment(text)) return emptyList()
        val read = tagsOf(text).map { it.tagRange.startOffset }.toSet()
        val code = codeRangesOf(text)
        return RUNNING_TAG.findAll(text)
            .filter { match -> match.range.first !in read && code.none { match.range.first in it } }
            .mapNotNull { match ->
                val word = match.groupValues[1]
                val tag = AsnDocTag.ofWord(word)?.takeIf { it != AsnDocTag.REF } ?: return@mapNotNull null
                val range = TextRange(match.range.first, match.range.last + 1)
                AsnDocCommentTag(tag, word, range, inline = true, value = null, valueRange = null)
            }
            .toList()
    }

    /**
     * The documentation comment [text] without [tag]: the tag, its name and its description, which reaches up to the
     * next tag at the start of a line or to the end of the comment.
     */
    fun withoutTag(text: CharSequence, tag: AsnDocCommentTag): String {
        val source = text.toString()
        val start = tag.tagRange.startOffset
        val lineStart = source.lastIndexOf('\n', start) + 1
        var closing = if (source.endsWith("*/")) source.length - 2 else source.length
        while (closing < source.length && closing > start && source[closing - 1] == '*') closing--

        val next = tagsOf(source).firstOrNull { !it.inline && it.tagRange.startOffset > start }
        val closingLine = source.lastIndexOf('\n', closing) + 1
        val onOwnLine = next != null || (closingLine > lineStart && source.substring(closingLine, closing).isBlank())
        val rest = when {
            next != null -> source.substring(source.lastIndexOf('\n', next.tagRange.startOffset) + 1)
            onOwnLine -> source.substring(closingLine)
            else -> source.substring(closing)
        }
        // A tag on the opening line leaves the opening behind, every other one goes with its whole line.
        val kept = source.substring(0, if (lineStart == 0) start else lineStart).trimEnd()
        val separator = if (onOwnLine) "\n" else " "
        return if (rest.isEmpty()) kept else kept + separator + rest
    }

    /**
     * What may be written at the end of [beforeCaret], the text of a comment from its start to the caret; `null` if it
     * is no documentation comment or nothing is offered there.
     */
    fun completionContextAt(beforeCaret: CharSequence): CompletionContext? {
        if (!isDocComment(beforeCaret)) return null
        val line = beforeCaret.substring(beforeCaret.lastIndexOf('\n') + 1)
        return matchOf(REF_CONTEXT, line, CompletionKind.REF)
            ?: matchOf(FIELD_CONTEXT, line, CompletionKind.FIELD)
            ?: matchOf(SEE_CONTEXT, line, CompletionKind.SEE)
            ?: matchOf(TAG_CONTEXT, line, CompletionKind.TAG)
            ?: matchOf(INLINE_CONTEXT, line, CompletionKind.INLINE_TAG)
    }

    /** The parts of [text] which are code: fenced blocks, up to the end if unclosed, and code within a line. */
    private fun codeRangesOf(text: CharSequence): List<IntRange> {
        val ranges = ArrayList<IntRange>()
        var fenceStart = -1
        var fence = ""
        var lineStart = 0
        while (lineStart <= text.length) {
            val lineEnd = text.indexOf('\n', lineStart).let { if (it < 0) text.length else it }
            val line = text.substring(lineStart, lineEnd)
            val marker = FENCE.find(line)?.groupValues?.get(1)
            when {
                fenceStart < 0 && marker != null -> {
                    fenceStart = lineStart
                    fence = marker
                }

                fenceStart < 0 -> INLINE_CODE.findAll(line).forEach {
                    ranges += lineStart + it.range.first..lineStart + it.range.last
                }

                marker == fence -> {
                    ranges += fenceStart until lineEnd
                    fenceStart = -1
                }
            }
            lineStart = lineEnd + 1
        }
        if (fenceStart >= 0) ranges += fenceStart until text.length
        return ranges
    }

    private fun matchOf(pattern: Regex, line: String, kind: CompletionKind): CompletionContext? =
        pattern.find(line)?.let { CompletionContext(kind, it.groupValues[1]) }

    private fun tagAt(text: CharSequence, range: IntRange, word: String, inline: Boolean): AsnDocCommentTag {
        val tag = AsnDocTag.ofWord(word)
        val value = if (tag == AsnDocTag.REF || tag?.describesMember == true) {
            VALUE.matchAt(text, range.last + 1)?.groups?.get(1)
        } else {
            null
        }
        return AsnDocCommentTag(
            tag,
            word,
            TextRange(range.first, range.last + 1),
            inline,
            value?.value,
            value?.let { TextRange(it.range.first, it.range.last + 1) },
        )
    }
}
