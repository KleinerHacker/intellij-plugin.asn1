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
    private val VALUE = Regex("""[ \t]*(?::[ \t]*)?&?([A-Za-z](?:-?[A-Za-z0-9])*)""")

    private val REF_CONTEXT = Regex(
        """(?<![A-Za-z0-9_.])@ref(?:[ \t]*:[ \t]*|[ \t]+)&?([A-Za-z0-9-]*)$""",
        RegexOption.IGNORE_CASE,
    )
    private val FIELD_CONTEXT = Regex(
        """^$LINE_PREFIX@field(?:[ \t]*:[ \t]*|[ \t]+)&?([A-Za-z0-9-]*)$""",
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

        /** The name behind `@field`. */
        FIELD,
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
     * comment. A tag stands at the start of a line, only `@ref` is also read in the middle of a text.
     */
    fun tagsOf(text: CharSequence): List<AsnDocCommentTag> {
        if (!isDocComment(text)) return emptyList()
        val blockTags = BLOCK_TAG.findAll(text).mapNotNull { match ->
            val range = match.groups[1]?.range ?: return@mapNotNull null
            tagAt(text, range, match.groupValues[2], inline = false)
        }.toList()
        val starts = blockTags.map { it.tagRange.startOffset }.toSet()
        val inlineTags = INLINE_REF.findAll(text)
            .filter { it.range.first !in starts }
            .map { tagAt(text, it.range, it.value.drop(1), inline = true) }
        return (blockTags + inlineTags).sortedBy { it.tagRange.startOffset }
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
            ?: matchOf(TAG_CONTEXT, line, CompletionKind.TAG)
            ?: matchOf(INLINE_CONTEXT, line, CompletionKind.INLINE_TAG)
    }

    private fun matchOf(pattern: Regex, line: String, kind: CompletionKind): CompletionContext? =
        pattern.find(line)?.let { CompletionContext(kind, it.groupValues[1]) }

    private fun tagAt(text: CharSequence, range: IntRange, word: String, inline: Boolean): AsnDocCommentTag {
        val tag = AsnDocTag.ofWord(word)
        val value = if (tag == AsnDocTag.REF || tag == AsnDocTag.FIELD) {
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
