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

package org.pcsoft.intellij.plugin.asn1.language.feature.editor

import com.intellij.openapi.util.TextRange
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDocMarkdownSupport
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocCommentLine
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocListKind
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocMarkdownEdit
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocMarkdownFormat

/** The marker of a list item at the start of the text of a line. */
private val LIST_MARKER = Regex("""^(?:[-*+]|\d+\.)[ \t]+""")

private const val LINK_ADDRESS = "url"

/**
 * Writes Markdown into a documentation comment. The offsets are those in the text of the comment; the leading asterisks,
 * the ends of the comment and the tags with their names are never enclosed or changed.
 *
 * Block comments of ASN.1 nest, so an asterisk is never written next to a slash: that would open or close a comment.
 */
object AsnDocMarkdownEditing {
    /**
     * Writes or removes [format] around the selection from [start] to [end] of the comment [text], line by line. Without
     * a selection ([start] equals [end]) an empty pair is written with the caret in its middle, or the empty pair around
     * the caret is removed. `null` if there is nothing to do.
     */
    fun toggle(text: String, start: Int, end: Int, format: AsnDocMarkdownFormat): AsnDocMarkdownEdit? {
        val lines = AsnDocMarkdownSupport.linesOf(text)
        if (lines.isEmpty()) return null
        if (start == end) return toggleAtCaret(text, lines, start, format)
        return toggleSelection(text, lines, start, end, format)
    }

    /**
     * Makes the lines from [start] to [end] items of a list of [kind], or removes the list if all of them are items of
     * it already. Lines with a tag stay as they are. `null` if there is no line to change.
     */
    fun toggleList(text: String, start: Int, end: Int, kind: AsnDocListKind): AsnDocMarkdownEdit? {
        val lines = AsnDocMarkdownSupport.linesOf(text)
        if (lines.isEmpty()) return null
        val first = lineIndexAt(lines, start)
        val last = lineIndexAt(lines, if (end > start) end - 1 else end)
        val targets = lines.subList(first, maxOf(first, last) + 1).filter { line ->
            // An empty line gets a marker only where the caret stands, and never in front of the end of the comment.
            val blank = line.content.substring(text).isBlank()
            val closing = line.lineStart > 0 && text.startsWith("*/", line.content.startOffset)
            !line.tagged && (!blank || (start == end && !closing))
        }
        if (targets.isEmpty()) return null

        val markers = targets.map { LIST_MARKER.find(it.content.substring(text))?.value }
        val remove = markers.all { it != null && it.first().isDigit() == (kind == AsnDocListKind.NUMBERED) }
        val result = StringBuilder(text)
        var delta = 0
        var caret = end
        var selectionStart = 0
        var selectionEnd = 0
        for ((index, line) in targets.withIndex()) {
            val old = markers[index].orEmpty()
            val marker = when {
                remove -> ""
                kind == AsnDocListKind.BULLET -> "- "
                else -> "${index + 1}. "
            }
            val contentStart = line.content.startOffset
            val space = if (marker.isNotEmpty() && text.getOrNull(contentStart - 1) == '*') " " else ""
            result.replace(contentStart + delta, contentStart + delta + old.length, space + marker)
            if (index == 0) selectionStart = contentStart + delta + space.length
            if (start == end) {
                val added = space.length + marker.length
                caret = if (end >= contentStart + old.length) end + added - old.length else contentStart + added
            }
            delta += space.length + marker.length - old.length
            selectionEnd = line.content.endOffset + delta
        }
        return if (start == end) {
            AsnDocMarkdownEdit(result.toString(), caret, caret)
        } else {
            AsnDocMarkdownEdit(result.toString(), selectionStart, maxOf(selectionStart, selectionEnd))
        }
    }

    /**
     * Writes a link: the selection from [start] to [end] becomes its text and the address to replace is selected;
     * without a selection an empty link is written with the caret in the brackets of its text. `null` if the selection
     * has no text or goes over several lines.
     */
    fun link(text: String, start: Int, end: Int): AsnDocMarkdownEdit? {
        val lines = AsnDocMarkdownSupport.linesOf(text)
        if (lines.isEmpty()) return null
        if (start == end) {
            val line = lines[lineIndexAt(lines, start)]
            return insert(text, line, start, "[", "]($LINK_ADDRESS)")
        }
        val segment = segmentsOf(text, lines, start, end, "").singleOrNull()?.first ?: return null
        val label = segment.substring(text)
        val result = text.substring(0, segment.startOffset) + "[$label]($LINK_ADDRESS)" + text.substring(segment.endOffset)
        val address = segment.startOffset + label.length + 3
        return AsnDocMarkdownEdit(result, address, address + LINK_ADDRESS.length)
    }

    private fun toggleAtCaret(
        text: String,
        lines: List<AsnDocCommentLine>,
        offset: Int,
        format: AsnDocMarkdownFormat,
    ): AsnDocMarkdownEdit {
        val line = lines[lineIndexAt(lines, offset)]
        val caret = offset.coerceIn(line.content.startOffset, line.content.endOffset)
        val marker = format.marker
        var left = caret
        while (left > line.content.startOffset && text[left - 1] == marker[0]) left--
        var right = caret
        while (right < line.content.endOffset && text[right] == marker[0]) right++

        if (matches(format, caret - left) && matches(format, right - caret)) {
            val result = text.removeRange(caret - marker.length, caret + marker.length).toString()
            return AsnDocMarkdownEdit(result, caret - marker.length, caret - marker.length)
        }
        return insert(text, line, caret, marker, marker)
    }

    /** Writes [opening] and [closing] at [offset] of [line], with the caret between them. */
    private fun insert(
        text: String,
        line: AsnDocCommentLine,
        offset: Int,
        opening: String,
        closing: String,
    ): AsnDocMarkdownEdit {
        val at = offset.coerceIn(line.content.startOffset, line.content.endOffset)
        val previous = text.getOrNull(at - 1)
        val before = if (opening.startsWith('*') &&
            (previous == '/' || (previous == '*' && at == line.content.startOffset))
        ) " " else ""
        val after = if (text.startsWith("*/", at) || (closing.endsWith('*') && text.getOrNull(at) == '/')) " " else ""
        val result = text.substring(0, at) + before + opening + closing + after + text.substring(at)
        val caret = at + before.length + opening.length
        return AsnDocMarkdownEdit(result, caret, caret)
    }

    private fun toggleSelection(
        text: String,
        lines: List<AsnDocCommentLine>,
        start: Int,
        end: Int,
        format: AsnDocMarkdownFormat,
    ): AsnDocMarkdownEdit? {
        val marker = format.marker
        val skipped = if (marker.startsWith('*')) "/" else ""
        val segments = segmentsOf(text, lines, start, end, skipped).map { (segment, line) ->
            // The marker characters at both edges, inside of the selection and around it.
            var left = segment.startOffset
            while (left > line.content.startOffset && text[left - 1] == marker[0]) left--
            var innerStart = segment.startOffset
            while (innerStart < segment.endOffset && text[innerStart] == marker[0]) innerStart++
            var innerEnd = segment.endOffset
            while (innerEnd > innerStart && text[innerEnd - 1] == marker[0]) innerEnd--
            var right = segment.endOffset
            while (right < line.content.endOffset && text[right] == marker[0]) right++
            val formatted = innerStart < innerEnd &&
                    matches(format, innerStart - left) && matches(format, right - innerEnd)
            Segment(segment, TextRange(innerStart, maxOf(innerStart, innerEnd)), formatted)
        }
        if (segments.isEmpty()) return null

        val remove = segments.all { it.formatted }
        val result = StringBuilder(text)
        var delta = 0
        var selectionStart = -1
        var selectionEnd = -1
        for (segment in segments) {
            val from: Int
            val to: Int
            if (remove) {
                from = segment.inner.startOffset + delta - marker.length
                result.delete(from, from + marker.length)
                to = segment.inner.endOffset + delta - marker.length
                result.delete(to, to + marker.length)
                delta -= 2 * marker.length
            } else if (segment.formatted) {
                from = segment.inner.startOffset + delta
                to = segment.inner.endOffset + delta
            } else {
                val range = segment.range
                val before = if (marker.startsWith('*') && text.getOrNull(range.startOffset - 1) == '/') " " else ""
                val after = if (marker.endsWith('*') && text.getOrNull(range.endOffset) == '/') " " else ""
                result.insert(range.startOffset + delta, before + marker)
                from = range.startOffset + delta + before.length + marker.length
                delta += before.length + marker.length
                to = range.endOffset + delta
                result.insert(to, marker + after)
                delta += marker.length + after.length
            }
            if (selectionStart < 0) selectionStart = from
            selectionEnd = to
        }
        return AsnDocMarkdownEdit(result.toString(), selectionStart, selectionEnd)
    }

    /** The part of every line the selection covers, without blanks and the characters of [skipped] at its edges. */
    private fun segmentsOf(
        text: String,
        lines: List<AsnDocCommentLine>,
        start: Int,
        end: Int,
        skipped: String,
    ): List<Pair<TextRange, AsnDocCommentLine>> = lines.mapNotNull { line ->
        var from = maxOf(start, line.content.startOffset)
        var to = minOf(end, line.content.endOffset)
        while (from < to && (text[from].isWhitespace() || text[from] in skipped)) from++
        while (to > from && (text[to - 1].isWhitespace() || text[to - 1] in skipped)) to--
        if (from < to) TextRange(from, to) to line else null
    }

    /** Whether a run of [length] marker characters holds [format]: three asterisks are bold and italic. */
    private fun matches(format: AsnDocMarkdownFormat, length: Int): Boolean =
        if (format == AsnDocMarkdownFormat.ITALIC) length % 2 == 1 else length >= format.marker.length

    private fun lineIndexAt(lines: List<AsnDocCommentLine>, offset: Int): Int =
        maxOf(0, lines.indexOfLast { it.lineStart <= offset })

    private class Segment(val range: TextRange, val inner: TextRange, val formatted: Boolean)
}
