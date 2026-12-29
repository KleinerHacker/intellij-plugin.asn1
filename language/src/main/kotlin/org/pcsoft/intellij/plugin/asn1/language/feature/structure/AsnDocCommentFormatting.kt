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

package org.pcsoft.intellij.plugin.asn1.language.feature.structure

import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDocCommentSectionSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDocCommentSupport
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocCommentSection
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocCommentTag
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocTag

/**
 * Lays out a documentation comment: the running text on top, `@brief` and `@details` included, then an empty line and
 * the other tags as a table whose texts all start in the same column. Every line starts with an asterisk. Only the
 * layout changes: the Markdown of the text and the order of the other tags stay as written.
 */
object AsnDocCommentFormatting {
    private val OPENING = Regex("""^/\*+""")

    /** The blanks between the longest tag with its name and the column of the texts. */
    private const val GAP = 2

    /** A first line with this many blanks or more is code in Markdown, they stay. */
    private const val CODE_INDENT = 4

    /**
     * The documentation comment [comment] laid out, [indent] being the blanks in front of its first line. `null` if it
     * stays as it is: no documentation comment, written in one line, not closed, without any text, or its tags would not
     * be read the same way afterwards.
     */
    fun formatted(comment: String, indent: String): String? {
        if (!AsnDocCommentSupport.isDocComment(comment) || '\n' !in comment || !isClosed(comment)) return null
        val opening = OPENING.find(comment)?.value ?: return null
        val sections = AsnDocCommentSectionSupport.sectionsOf(comment)
        if (sections.isEmpty()) return null
        val (running, table) = sections.drop(1).partition {
            it.tag?.tag == AsnDocTag.BRIEF || it.tag?.tag == AsnDocTag.DETAILS
        }

        val blocks = (listOf(openingBlockOf(comment, sections.first())) + running.map { runningBlockOf(comment, it) })
            .map(::trimmed)
            .filter { it.isNotEmpty() }
        val column = (table.mapNotNull { it.tag }.maxOfOrNull { headOf(comment, it).length } ?: 0) + GAP
        val rows = table.flatMap { trimmed(rowsOf(comment, it, column)) }

        val text = ArrayList<String>()
        for (block in blocks) {
            if (text.isNotEmpty()) text += ""
            text += block
        }
        if (text.isNotEmpty() && rows.isNotEmpty()) text += ""
        text += rows
        if (text.isEmpty()) return null

        val result = buildString {
            append(opening)
            for (line in text) {
                append('\n').append(indent).append(if (line.isEmpty()) " *" else " * $line")
            }
            append('\n').append(indent).append(' ')
            append(comment, AsnDocCommentSectionSupport.textEndOf(comment), comment.length)
        }
        // A block of code which is not closed could swallow a tag behind it, once the text is moved on top.
        return result.takeIf { tagsOf(it) == tagsOf(comment) }
    }

    /** Whether the comment and every comment inside it is closed. */
    private fun isClosed(comment: String): Boolean {
        var depth = 0
        var offset = 0
        while (offset < comment.length) {
            when {
                comment.startsWith("/*", offset) -> {
                    depth++
                    offset += 2
                }

                comment.startsWith("*/", offset) -> {
                    depth--
                    offset += 2
                }

                else -> offset++
            }
        }
        return depth == 0 && comment.endsWith("*/")
    }

    private fun tagsOf(comment: String): List<String> =
        AsnDocCommentSupport.tagsOf(comment).map { "${it.word} ${it.value}" }.sorted()

    /** The lines of [section] without the blanks of their layout. */
    private fun linesOf(comment: String, section: AsnDocCommentSection): List<String> =
        section.lines.mapIndexed { index, range ->
            val line = range.substring(comment)
            when {
                line.isBlank() -> ""
                index == 0 -> line
                else -> line.substring(minOf(section.indent, AsnDocCommentSectionSupport.indentOf(line)))
            }
        }

    /** The text in front of the first tag; blanks behind the opening of the comment are no indentation. */
    private fun openingBlockOf(comment: String, section: AsnDocCommentSection): List<String> =
        linesOf(comment, section).mapIndexed { index, line ->
            if (index == 0 && AsnDocCommentSectionSupport.indentOf(line) < CODE_INDENT) line.trimStart() else line
        }

    /** `@brief` or `@details` with its text, which is not indented. */
    private fun runningBlockOf(comment: String, section: AsnDocCommentSection): List<String> {
        val tag = section.tag ?: return emptyList()
        val lines = linesOf(comment, section)
        return listOf(joinedHead(comment, section, tag, headOf(comment, tag).length + 1)) + lines.drop(1)
    }

    /** A tag of the table with its text in [column]. */
    private fun rowsOf(comment: String, section: AsnDocCommentSection, column: Int): List<String> {
        val tag = section.tag ?: return emptyList()
        val continuation = linesOf(comment, section).drop(1)
            .map { if (it.isEmpty()) it else " ".repeat(column) + it }
        return listOf(joinedHead(comment, section, tag, column)) + continuation
    }

    /** The first line of a tag: the tag, its name and the text behind it, which starts in [column]. */
    private fun joinedHead(comment: String, section: AsnDocCommentSection, tag: AsnDocCommentTag, column: Int): String {
        val head = headOf(comment, tag)
        val first = linesOf(comment, section).first()
        val glued = section.lines.first().startOffset == (tag.valueRange?.endOffset ?: tag.tagRange.endOffset)
        return when {
            first.isEmpty() -> head
            // Text which sticks to the tag or the name stays there.
            glued -> head + first
            else -> head.padEnd(column) + first
        }
    }

    /** The tag as written and the name it describes, without colon and further blanks. */
    private fun headOf(comment: String, tag: AsnDocCommentTag): String {
        val word = tag.tagRange.substring(comment)
        val range = tag.valueRange ?: return word
        val field = if (comment[range.startOffset - 1] == '&') "&" else ""
        return "$word $field${range.substring(comment)}"
    }

    /** [lines] without empty ones around them and without blanks at the end. */
    private fun trimmed(lines: List<String>): List<String> {
        val kept = lines.dropWhile(String::isBlank).dropLastWhile(String::isBlank)
        return if (kept.isEmpty()) kept else kept.dropLast(1) + kept.last().trimEnd()
    }
}
