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
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocCommentSection
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocCommentTag
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocTag

/**
 * Splits a documentation comment at its tags, for the quick documentation and the formatter. Works on any text.
 */
object AsnDocCommentSectionSupport {
    private val OPENING = Regex("""^[ \t]*/\*\*+[ \t]?""")
    private val ASTERISK = Regex("""^[ \t]*\*(?=[ \t@]|$)[ \t]?""")
    private val CLOSING_ASTERISKS = Regex("""(?<=[ \t\n])\*+$""")
    private val LIST_ITEM = Regex("""^([-+*]|\d{1,9}[.)])[ \t]""")

    /** How far a line behind an empty one is indented to be code in Markdown. */
    private const val CODE_INDENT = 4

    /** One line of the comment; [prefix] is the length of the opening or of the asterisk, `null` without either. */
    private class Line(val start: Int, val end: Int, val prefix: Int?)

    /** A section while it is collected; [column] is where the text of its first line stands, `null` without one. */
    private class Draft(val tag: AsnDocCommentTag?, val column: Int?) {
        val lines = ArrayList<TextRange>()
    }

    /**
     * Where the text of the documentation comment [text] ends: in front of the end of the comment and the asterisks
     * which belong to it, at the end of [text] if the comment is not closed.
     */
    fun textEndOf(text: CharSequence): Int {
        if (!text.endsWith("*/")) return text.length
        val body = text.subSequence(0, text.length - 2)
        return body.length - (CLOSING_ASTERISKS.find(body)?.value?.length ?: 0)
    }

    /**
     * The sections of the documentation comment [text]: first the text in front of the first tag, then one for every tag
     * at the start of a line. Empty if [text] is no documentation comment.
     */
    fun sectionsOf(text: CharSequence): List<AsnDocCommentSection> {
        if (!AsnDocCommentSupport.isDocComment(text)) return emptyList()
        val body = text.subSequence(0, textEndOf(text)).toString()
        val lines = linesOf(body)
        // Without asterisks the common indentation belongs to the comment, not to its text.
        val common = lines.filter { it.prefix == null }
            .map { body.substring(it.start, it.end) }
            .filter { it.isNotBlank() }
            .minOfOrNull(::indentOf) ?: 0
        val tags = AsnDocCommentSupport.tagsOf(text).filterNot { it.inline }

        val drafts = arrayListOf(Draft(null, null))
        for (line in lines) {
            val contentStart = line.start + (line.prefix ?: minOf(common, indentOf(body.substring(line.start, line.end))))
            val tag = tags.firstOrNull { it.tagRange.startOffset in line.start until line.end }
            if (tag == null) {
                drafts.last().lines += TextRange(contentStart, line.end)
                continue
            }
            val nameEnd = tag.valueRange?.endOffset ?: tag.tagRange.endOffset
            var start = nameEnd
            while (start < line.end && body[start] in ": \t") start++
            // Text which sticks to the tag or the name has no column of its own.
            val column = (start - contentStart).takeIf { start < line.end && start > nameEnd }
            drafts += Draft(tag, column).apply { this.lines += TextRange(start, line.end) }
        }
        return drafts.map { AsnDocCommentSection(it.tag, it.lines, layoutIndentOf(body, it)) }
    }

    /** The number of blanks at the start of [line]. */
    fun indentOf(line: String): Int = line.takeWhile { it == ' ' || it == '\t' }.length

    private fun linesOf(body: String): List<Line> {
        val lines = ArrayList<Line>()
        var start = 0
        while (start <= body.length) {
            val end = body.indexOf('\n', start).let { if (it < 0) body.length else it }
            val opening = if (start == 0) OPENING else ASTERISK
            lines += Line(start, end, opening.find(body.substring(start, end))?.value?.length)
            start = end + 1
        }
        return lines
    }

    /**
     * The blanks of the following lines of [draft] which are layout: up to the column of the text of the first line if
     * all of them reach it, else what they have in common, but nothing if that would turn indented code into text or the
     * sub items of a list which starts behind the tag into items of their own. The text of `@brief` and `@details` has
     * no column unless it is such a list, the text in front of the tags is taken as it is.
     */
    private fun layoutIndentOf(body: String, draft: Draft): Int {
        val tag = draft.tag ?: return 0
        val lines = draft.lines.map { body.substring(it.startOffset, it.endOffset) }
        val common = lines.drop(1).filter(String::isNotBlank).minOfOrNull(::indentOf) ?: return 0
        val column = draft.column ?: return common
        val running = tag.tag == AsnDocTag.BRIEF || tag.tag == AsnDocTag.DETAILS
        val list = LIST_ITEM.containsMatchIn(lines.first())
        if (common >= column && (!running || list)) return column
        if (list) return 0
        val code = lines.zipWithNext().any { (previous, line) ->
            previous.isBlank() && line.isNotBlank() && indentOf(line) >= CODE_INDENT
        }
        return if (code) 0 else common
    }
}
