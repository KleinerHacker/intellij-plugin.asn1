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

import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDocCommentSectionSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDocCommentSupport
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocCommentContent
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocCommentSection
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocCommentTag
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocTag
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocTagText

/**
 * Turns the text of a documentation comment into Markdown: the ends of the comment and the leading asterisks are taken
 * away, the text is split at its tags and every `@ref` in a running text becomes a link. Everything else is kept as it
 * is written, so all of Markdown may be used. Works on any text.
 */
object AsnDocCommentMarkdown {
    /**
     * The content of the documentation comment [text], empty if [text] is none. [linkOf] gives the address of the
     * definition a `@ref` in a running text names, `null` if there is no such definition.
     */
    fun contentOf(text: CharSequence, linkOf: (String) -> String?): AsnDocCommentContent {
        if (!AsnDocCommentSupport.isDocComment(text)) return AsnDocCommentContent("", "", "", emptyList())
        val source = text.toString()
        val tags = AsnDocCommentSupport.tagsOf(text)
        val sections = AsnDocCommentSectionSupport.sectionsOf(text)

        val brief = ArrayList<String>()
        val description = arrayListOf(joined(linesOf(source, sections.first(), tags, linkOf)))
        val details = ArrayList<String>()
        val others = ArrayList<AsnDocTagText>()
        for (section in sections.drop(1)) {
            val tag = section.tag ?: continue
            val written = linesOf(source, section, tags, linkOf)
            when (tag.tag) {
                AsnDocTag.BRIEF -> {
                    // As in Doxygen the short description ends at the first empty line.
                    val lines = written.dropWhile(String::isBlank)
                    val end = lines.indexOfFirst(String::isBlank).let { if (it < 0) lines.size else it }
                    brief += joined(lines.take(end))
                    description += joined(lines.drop(end))
                }

                AsnDocTag.DETAILS -> details += joined(written)
                else -> others += AsnDocTagText(tag.tag, tag.word, tag.value, joined(written))
            }
        }
        return AsnDocCommentContent(blocks(brief), blocks(description), blocks(details), others)
    }

    /** The lines of [section] without the blanks of their layout, with links in place of the running `@ref`. */
    private fun linesOf(
        source: String,
        section: AsnDocCommentSection,
        tags: List<AsnDocCommentTag>,
        linkOf: (String) -> String?,
    ): List<String> = section.lines.mapIndexed { index, range ->
        val layout = if (index == 0) {
            0
        } else {
            minOf(section.indent, AsnDocCommentSectionSupport.indentOf(range.substring(source)))
        }
        withLinks(source, range.startOffset + layout, range.endOffset, tags, linkOf)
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

    /** The lines without empty ones around them and without the blank in front of the end of the comment. */
    private fun joined(lines: List<String>): String =
        lines.dropWhile(String::isBlank).dropLastWhile(String::isBlank).joinToString("\n").trimEnd()

    private fun blocks(parts: List<String>): String = parts.filter(String::isNotBlank).joinToString("\n\n")
}
