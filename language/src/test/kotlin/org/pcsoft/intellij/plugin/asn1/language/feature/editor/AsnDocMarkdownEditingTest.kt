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

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocListKind
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocMarkdownEdit
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocMarkdownFormat

/**
 * Tests for [AsnDocMarkdownEditing]. In the texts of these tests one `|` marks the caret and two of them mark the
 * selection.
 */
class AsnDocMarkdownEditingTest : BasePlatformTestCase() {
    private fun edit(marked: String, change: (String, Int, Int) -> AsnDocMarkdownEdit?): String? {
        val start = marked.indexOf('|')
        val second = marked.indexOf('|', start + 1)
        val end = if (second < 0) start else second - 1
        val edit = change(marked.replace("|", ""), start, end) ?: return null
        val result = StringBuilder(edit.text).insert(edit.selectionEnd, '|')
        if (edit.selectionStart != edit.selectionEnd) result.insert(edit.selectionStart, '|')
        return result.toString()
    }

    private fun format(format: AsnDocMarkdownFormat, marked: String) =
        edit(marked) { text, start, end -> AsnDocMarkdownEditing.toggle(text, start, end, format) }

    private fun bold(marked: String) = format(AsnDocMarkdownFormat.BOLD, marked)

    private fun italic(marked: String) = format(AsnDocMarkdownFormat.ITALIC, marked)

    private fun list(kind: AsnDocListKind, marked: String) =
        edit(marked) { text, start, end -> AsnDocMarkdownEditing.toggleList(text, start, end, kind) }

    private fun link(marked: String) = edit(marked, AsnDocMarkdownEditing::link)

    /**
     * Use case: a format is chosen without a selection, and chosen again.
     * Expected: an empty pair with the caret in its middle, which the second use removes.
     */
    fun testEmptyPair() {
        assertEquals("/** a **|** */", bold("/** a | */"))
        assertEquals("/** a | */", bold("/** a **|** */"))
        assertEquals("/** a `|` */", format(AsnDocMarkdownFormat.CODE, "/** a | */"))
        assertEquals("/** a ~~|~~ */", format(AsnDocMarkdownFormat.STRIKETHROUGH, "/** a | */"))
        assertEquals("/**\n * *|*\n */", italic("/**\n * |\n */"))
        assertEquals("/** ***|*** */", italic("/** **|** */"))
        assertEquals("/** **|** */", italic("/** ***|*** */"))
    }

    /**
     * Use case: a format is chosen next to the start of a line, the end of the comment or a slash.
     * Expected: the leading asterisk stays apart and no comment is opened or closed.
     */
    fun testEmptyPairKeepsTheComment() {
        assertEquals("/** a **|** */", bold("/** a |*/"))
        assertEquals("/** **|** */", bold("/** | */"))
        assertEquals("/** a/ **|** */", bold("/** a/| */"))
        assertEquals("/**\n * **|**text\n */", bold("/**\n |* text\n */"))
        assertEquals("/**\n * **|**\n */", bold("/**\n *|\n */"))
        assertEquals("/** / **|x|** / */", bold("/** |/x/| */"))
    }

    /**
     * Use case: a selected word is formatted and formatted again, with and without the characters selected.
     * Expected: the characters are written around the word, then removed; the word stays selected.
     */
    fun testSelection() {
        assertEquals("/** a **|word|** b */", bold("/** a |word| b */"))
        assertEquals("/** a |word| b */", bold("/** a **|word|** b */"))
        assertEquals("/** a |word| b */", bold("/** a |**word**| b */"))
        assertEquals("/** ***|x|*** */", italic("/** **|x|** */"))
        assertEquals("/** **|x|** */", italic("/** ***|x|*** */"))
        assertEquals("/** **|word|**  x */", bold("/** |word | x */"))
    }

    /**
     * Use case: several lines are selected, one of them with a tag.
     * Expected: every line is formatted on its own, the asterisks and the tag stay outside.
     */
    fun testSeveralLines() {
        assertEquals(
            "/**\n * **|one**\n * @note **two|**\n */",
            bold("/**\n * |one\n * @note two|\n */"),
        )
        assertEquals(
            "/**\n * |one\n * @note two|\n */",
            bold("/**\n * **|one**\n * @note **two|**\n */"),
        )
    }

    /**
     * Use case: a format is chosen for a selection without text, or for a comment which documents nothing.
     * Expected: nothing is changed.
     */
    fun testNothingToFormat() {
        assertNull(bold("/**\n * |@note| x\n */"))
        assertNull(bold("/* |a| */"))
        assertNull(list(AsnDocListKind.BULLET, "/* |a */"))
        assertNull(link("/* |a */"))
    }

    /**
     * Use case: lines are made a list, the list is changed and removed.
     * Expected: every line gets its marker, numbers count up, the second use removes them.
     */
    fun testLists() {
        assertEquals("/**\n * |- one\n * - two|\n */", list(AsnDocListKind.BULLET, "/**\n * |one\n * two|\n */"))
        assertEquals("/**\n * |one\n * two|\n */", list(AsnDocListKind.BULLET, "/**\n * |- one\n * - two|\n */"))
        assertEquals(
            "/**\n * |1. one\n * 2. two|\n */",
            list(AsnDocListKind.NUMBERED, "/**\n * |- one\n * - two|\n */"),
        )
    }

    /**
     * Use case: a list is chosen without a selection, also in an empty line, a line with a tag and the last line.
     * Expected: the line of the caret changes; a tag and the end of the comment get no marker.
     */
    fun testListAtTheCaret() {
        assertEquals("/**\n * - o|ne\n */", list(AsnDocListKind.BULLET, "/**\n * o|ne\n */"))
        assertEquals("/**\n * o|ne\n */", list(AsnDocListKind.BULLET, "/**\n * - o|ne\n */"))
        assertEquals("/**\n * - |\n */", list(AsnDocListKind.BULLET, "/**\n * |\n */"))
        assertNull(list(AsnDocListKind.BULLET, "/**\n * a\n |*/"))
        assertNull(list(AsnDocListKind.BULLET, "/**\n * @note |x\n */"))
    }

    /**
     * Use case: a link is written with and without a selection, and over two lines.
     * Expected: the selection becomes the text and the address is selected; without one the caret stands in the text.
     */
    fun testLinks() {
        assertEquals("/** see [here](|url|) */", link("/** see |here| */"))
        assertEquals("/** [|](url) */", link("/** | */"))
        assertNull(link("/**\n * |a\n * b|\n */"))
    }
}
