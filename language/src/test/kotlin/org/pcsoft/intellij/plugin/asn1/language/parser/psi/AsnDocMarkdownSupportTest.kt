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

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocMarkdownStyle.BOLD
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocMarkdownStyle.CODE
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocMarkdownStyle.ITALIC
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocMarkdownStyle.LINK
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocMarkdownStyle.STRIKETHROUGH

/**
 * Tests for [AsnDocMarkdownSupport]: reading the Markdown of a documentation comment.
 */
class AsnDocMarkdownSupportTest : BasePlatformTestCase() {
    private fun spans(text: String) =
        AsnDocMarkdownSupport.spansOf(text).map { it.style to it.range.substring(text) }

    /**
     * Use case: every supported format is written in one line.
     * Expected: each is found with its Markdown characters, in the order of the text.
     */
    fun testEveryFormat() {
        assertEquals(
            listOf(BOLD to "**a**", ITALIC to "*b*", ITALIC to "_c_", STRIKETHROUGH to "~~d~~", CODE to "`e`",
                LINK to "[f](g)"),
            spans("/** **a** *b* _c_ ~~d~~ `e` [f](g) */"),
        )
    }

    /**
     * Use case: Markdown characters stand inside of code, formats are combined and a line has no leading asterisk.
     * Expected: nothing is formatted inside of code; three asterisks are bold and italic.
     */
    fun testNestedFormats() {
        assertEquals(listOf(CODE to "`**x** _y_`"), spans("/** `**x** _y_` */"))
        assertEquals(listOf(BOLD, ITALIC), spans("/** ***x*** */").map { it.first })
        assertEquals(listOf(BOLD to "**bold**"), spans("/**\n**bold**\n*/"))
        assertEquals(listOf(ITALIC to "*x*"), spans("/** @note: *x* */"))
    }

    /**
     * Use case: asterisks and underscores are meant literally, a format is not closed or goes over two lines, and the
     * comment documents nothing.
     * Expected: nothing is formatted and nothing fails.
     */
    fun testNoFormat() {
        assertEquals(emptyList<Any>(), spans("/** 2 * 3 * 4, a_b_c, **open\n * * item\n * ~~ `\n */"))
        assertEquals(emptyList<Any>(), spans("/** **a\n * b** */"))
        assertEquals(emptyList<Any>(), spans("/* **a** */"))
        assertEquals(emptyList<Any>(), spans("/**"))
        assertEquals(emptyList<Any>(), spans("/** */"))
    }

    /**
     * Use case: the lines of a comment with a tag are read.
     * Expected: the text of a line stands behind the asterisk, the tag and its name.
     */
    fun testLines() {
        val text = "/**\n * @field a: text\n */"

        val lines = AsnDocMarkdownSupport.linesOf(text)

        assertEquals(listOf("", "text", ""), lines.map { it.content.substring(text) })
        assertEquals(listOf(false, true, false), lines.map { it.tagged })
    }
}
