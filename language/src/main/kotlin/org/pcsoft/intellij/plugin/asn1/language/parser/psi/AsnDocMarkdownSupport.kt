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
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocCommentLine
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocMarkdownSpan
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocMarkdownStyle

/** The sign in front of the text of a line, with the blanks before it: the opening or the leading asterisk. */
private val LINE_OPENING = Regex("""^[ \t]*(?:/\*\*+|\*(?=[ \t\r@]|$))?""")

/** Stands for a character which takes no further part in the search. */
private const val MASK = '\u0001'

/**
 * Reads the Markdown of a documentation comment, line by line. Works on any text, also on a comment that is still being
 * typed.
 */
object AsnDocMarkdownSupport {
    private val CODE = Regex("""`[^`]+`""")
    private val LINK = Regex("""\[[^\[\]]*](\([^()\s]*\))""")
    private val BOLD = Regex("""\*\*(?!\s)(.+?)(?<!\s)\*\*""")
    private val STRIKETHROUGH = Regex("""~~(?!\s)(.+?)(?<!\s)~~""")
    private val ITALIC_ASTERISK = Regex("""(?<![*\p{L}\p{N}])\*(?![\s*])(.+?)(?<![\s*])\*(?!\*)""")
    private val ITALIC_UNDERSCORE = Regex("""(?<![_\p{L}\p{N}])_(?![\s_])(.+?)(?<![\s_])_(?![_\p{L}\p{N}])""")

    /** The lines of the documentation comment [text] in their order, empty if [text] is no documentation comment. */
    fun linesOf(text: CharSequence): List<AsnDocCommentLine> {
        if (!AsnDocCommentSupport.isDocComment(text)) return emptyList()
        val tags = AsnDocCommentSupport.tagsOf(text).filterNot { it.inline }
        val closing = if (text.endsWith("*/")) text.length - 2 else text.length

        val lines = ArrayList<AsnDocCommentLine>()
        var lineStart = 0
        while (lineStart <= text.length) {
            val lineEnd = text.indexOf('\n', lineStart).let { if (it < 0) text.length else it }
            val end = maxOf(lineStart, minOf(lineEnd, closing))
            val sign = LINE_OPENING.find(text.subSequence(lineStart, end))?.value?.length ?: 0
            var start = lineStart + sign
            while (start < end && (text[start] == ' ' || text[start] == '\t')) start++
            // A line without text keeps the blanks behind the first one, so a caret between two of them stays there.
            if (start == end) start = minOf(end, lineStart + sign + 1)
            val tag = tags.firstOrNull { it.tagRange.startOffset == start }
            if (tag != null) {
                start = tag.valueRange?.endOffset ?: tag.tagRange.endOffset
                while (start < end && (text[start] == ':' || text[start] == ' ' || text[start] == '\t')) start++
            }
            lines += AsnDocCommentLine(lineStart, TextRange(start, maxOf(start, end)), tag != null)
            lineStart = lineEnd + 1
        }
        return lines
    }

    /** The formatted parts of the documentation comment [text]. */
    fun spansOf(text: CharSequence): List<AsnDocMarkdownSpan> = linesOf(text).flatMap { line ->
        val offset = line.content.startOffset
        spansOfLine(text.substring(offset, line.content.endOffset)).map {
            AsnDocMarkdownSpan(it.style, it.range.shiftRight(offset))
        }
    }

    private fun spansOfLine(content: String): List<AsnDocMarkdownSpan> {
        val masked = StringBuilder(content)
        val spans = ArrayList<AsnDocMarkdownSpan>()

        fun find(pattern: Regex, style: AsnDocMarkdownStyle, mask: (MatchResult) -> List<IntRange>) {
            for (match in pattern.findAll(masked.toString())) {
                spans += AsnDocMarkdownSpan(style, TextRange(match.range.first, match.range.last + 1))
                mask(match).forEach { range -> range.forEach { masked.setCharAt(it, MASK) } }
            }
        }

        fun delimiters(length: Int): (MatchResult) -> List<IntRange> = { match ->
            listOf(
                match.range.first until match.range.first + length,
                match.range.last - length + 1..match.range.last,
            )
        }

        // Code first: nothing inside of it is formatted. The address of a link is no formatting either.
        find(CODE, AsnDocMarkdownStyle.CODE) { listOf(it.range) }
        find(LINK, AsnDocMarkdownStyle.LINK) { listOfNotNull(it.groups[1]?.range) }
        find(BOLD, AsnDocMarkdownStyle.BOLD, delimiters(2))
        find(STRIKETHROUGH, AsnDocMarkdownStyle.STRIKETHROUGH, delimiters(2))
        find(ITALIC_ASTERISK, AsnDocMarkdownStyle.ITALIC, delimiters(1))
        find(ITALIC_UNDERSCORE, AsnDocMarkdownStyle.ITALIC, delimiters(1))
        return spans.sortedBy { it.range.startOffset }
    }
}
