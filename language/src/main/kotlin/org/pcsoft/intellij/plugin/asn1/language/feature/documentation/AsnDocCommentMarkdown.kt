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

package org.pcsoft.intellij.plugin.asn1.language.feature.documentation

import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDocCommentSupport
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocCommentContent
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocCommentTag
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocTag
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocTagText

/**
 * Turns the text of a documentation comment into Markdown: the ends of the comment and the leading asterisks are taken
 * away, the text is split at its tags and every `@ref` in a running text becomes a link. Everything else is kept as it
 * is written, so all of Markdown may be used. Works on any text.
 */
object AsnDocCommentMarkdown {
    private val OPENING = Regex("""^[ \t]*/\*\*+[ \t]?""")
    private val ASTERISK = Regex("""^[ \t]*\*(?=[ \t@]|$)[ \t]?""")
    private val CLOSING_ASTERISKS = Regex("""(?<=[ \t\n])\*+$""")

    /** One line of the comment; [prefix] is the length of the opening or of the asterisk, `null` without either. */
    private class Line(val start: Int, val end: Int, val prefix: Int?)

    /** The lines of one tag, or of the text in front of the first tag. */
    private class Segment(val tag: AsnDocCommentTag?) {
        val lines = ArrayList<String>()
    }

    /**
     * The content of the documentation comment [text], empty if [text] is none. [linkOf] gives the address of the
     * definition a `@ref` in a running text names, `null` if there is no such definition.
     */
    fun contentOf(text: CharSequence, linkOf: (String) -> String?): AsnDocCommentContent {
        if (!AsnDocCommentSupport.isDocComment(text)) return AsnDocCommentContent("", "", "", emptyList())
        var body = text.toString()
        if (body.endsWith("*/")) body = body.dropLast(2).replace(CLOSING_ASTERISKS, "")
        val tags = AsnDocCommentSupport.tagsOf(text)
        val segments = segmentsOf(body, tags, linkOf)

        val brief = ArrayList<String>()
        val description = arrayListOf(joined(segments.first().lines))
        val details = ArrayList<String>()
        val others = ArrayList<AsnDocTagText>()
        for (segment in segments.drop(1)) {
            val tag = segment.tag ?: continue
            when (tag.tag) {
                AsnDocTag.BRIEF -> {
                    // As in Doxygen the short description ends at the first empty line.
                    val lines = segment.lines.dropWhile(String::isBlank)
                    val end = lines.indexOfFirst(String::isBlank).let { if (it < 0) lines.size else it }
                    brief += joined(lines.take(end))
                    description += joined(lines.drop(end))
                }

                AsnDocTag.DETAILS -> details += joined(segment.lines)
                else -> others += AsnDocTagText(tag.tag, tag.word, tag.value, joined(segment.lines))
            }
        }
        return AsnDocCommentContent(blocks(brief), blocks(description), blocks(details), others)
    }

    private fun segmentsOf(
        body: String,
        tags: List<AsnDocCommentTag>,
        linkOf: (String) -> String?,
    ): List<Segment> {
        val lines = linesOf(body)
        // Without asterisks the common indentation belongs to the comment, not to the Markdown.
        val indent = lines.filter { it.prefix == null }
            .map { body.substring(it.start, it.end) }
            .filter { it.isNotBlank() }
            .minOfOrNull(::indentOf) ?: 0

        val segments = arrayListOf(Segment(null))
        for (line in lines) {
            val tag = tags.firstOrNull { !it.inline && it.tagRange.startOffset in line.start until line.end }
            val start = if (tag != null) {
                var behind = tag.valueRange?.endOffset ?: tag.tagRange.endOffset
                while (behind < line.end && body[behind] in ": \t") behind++
                segments += Segment(tag)
                behind
            } else {
                line.start + (line.prefix ?: minOf(indent, indentOf(body.substring(line.start, line.end))))
            }
            segments.last().lines += withLinks(body, start, line.end, tags, linkOf)
        }
        return segments
    }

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

    /** The part of [body] from [start] to [end] with a link in place of every `@ref` of a running text. */
    private fun withLinks(
        body: String,
        start: Int,
        end: Int,
        tags: List<AsnDocCommentTag>,
        linkOf: (String) -> String?,
    ): String {
        val result = StringBuilder(body.substring(start, end))
        // From the right, so the offsets in front stay valid.
        for (tag in tags.asReversed()) {
            val name = tag.value ?: continue
            val range = tag.valueRange ?: continue
            var from = tag.tagRange.startOffset
            var to = range.endOffset
            if (!tag.inline || from < start || to > end) continue
            if (from > start && body[from - 1] == '{' && body.getOrNull(to) == '}') {
                from--
                to++
            }
            result.replace(from - start, to - start, linkOf(name)?.let { "[$name]($it)" } ?: name)
        }
        return result.toString()
    }

    private fun indentOf(line: String): Int = line.takeWhile { it == ' ' || it == '\t' }.length

    /** The lines without empty ones around them and without the blank in front of the end of the comment. */
    private fun joined(lines: List<String>): String =
        lines.dropWhile(String::isBlank).dropLastWhile(String::isBlank).joinToString("\n").trimEnd()

    private fun blocks(parts: List<String>): String = parts.filter(String::isNotBlank).joinToString("\n\n")
}
