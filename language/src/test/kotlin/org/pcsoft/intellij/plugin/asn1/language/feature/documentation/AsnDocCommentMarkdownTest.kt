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

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocCommentContent
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocTag
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocTagText

/**
 * Tests for [AsnDocCommentMarkdown]: turning the text of a documentation comment into Markdown.
 */
class AsnDocCommentMarkdownTest : BasePlatformTestCase() {
    private fun content(text: String): AsnDocCommentContent =
        AsnDocCommentMarkdown.contentOf(text) { if (it == "Speed") "psi_element://Speed" else null }

    /**
     * Use case: a comment over several lines with leading asterisks, an empty line and an indented block.
     * Expected: the ends and the asterisks are gone, the indentation behind them stays.
     */
    fun testAsterisksAreTakenAway() {
        val content = content("/**\n * First line\n * second line\n *\n *     code\n */")

        assertEquals("First line\nsecond line\n\n    code", content.description)
        assertEquals("", content.brief)
        assertEquals("", content.details)
        assertEmpty(content.tags)
    }

    /**
     * Use case: a comment without leading asterisks, indented as a whole.
     * Expected: the common indentation is gone, the indentation of a nested list stays.
     */
    fun testWithoutAsterisks() {
        val content = content("/**\n    # Title\n\n    - a\n      - b\n    */")

        assertEquals("# Title\n\n- a\n  - b", content.description)
    }

    /**
     * Use case: a short and a long description and further tags, one of them unknown.
     * Expected: the short description ends at the first empty line, the rest of it is running text.
     */
    fun testBriefDetailsAndTags() {
        val content = content(
            "/**\n * @brief Short\n * still short\n *\n * Long text.\n * @details More\n * @note: careful\n" +
                " * @unit m/s\n */",
        )

        assertEquals("Short\nstill short", content.brief)
        assertEquals("Long text.", content.description)
        assertEquals("More", content.details)
        assertEquals(
            listOf(
                AsnDocTagText(AsnDocTag.NOTE, "note", null, "careful"),
                AsnDocTagText(null, "unit", null, "m/s"),
            ),
            content.tags,
        )
    }

    /**
     * Use case: tags with a name, one of them over two lines, one without a description.
     * Expected: the name is kept apart from the description, the indentation of the second line is not part of it.
     */
    fun testNamesBehindTags() {
        val content = content("/** @field value: the speed\n *   in metres\n * @param confidence\n * @ref Speed for details */")

        assertEquals(
            listOf(
                AsnDocTagText(AsnDocTag.FIELD, "field", "value", "the speed\nin metres"),
                AsnDocTagText(AsnDocTag.PARAM, "param", "confidence", ""),
                AsnDocTagText(AsnDocTag.REF, "ref", "Speed", "for details"),
            ),
            content.tags,
        )
    }

    /**
     * Use case: `@ref` in a running text, with and without braces, to a definition which exists and to a missing one,
     * and once inside of code.
     * Expected: a link for the existing one, the plain name for the missing one, code stays as it is.
     */
    fun testReferenceInARunningText() {
        val content = content("/** See @ref Speed, {@ref Speed} and @ref Missing; `@ref Speed` stays. */")

        assertEquals(
            "See [Speed](psi_element://Speed), [Speed](psi_element://Speed) and Missing; `@ref Speed` stays.",
            content.description,
        )
        assertEmpty(content.tags)
    }

    /**
     * Use case: tag words inside of a fenced block of code.
     * Expected: they are code, not tags.
     */
    fun testTagsInCodeBlocks() {
        val content = content("/**\n * ```\n * @note code\n * ```\n */")

        assertEquals("```\n@note code\n```", content.description)
        assertEmpty(content.tags)
    }

    /**
     * Use case: comments that are unfinished, empty or no documentation comment.
     * Expected: no failure; only the text which is there.
     */
    fun testIncompleteComments() {
        val empty = AsnDocCommentContent("", "", "", emptyList())

        assertEquals(empty, content("/* @note x */"))
        assertEquals(empty, content("/**/"))
        assertEquals(empty, content("/**"))
        assertEquals("**bold**", content("/** **bold** **/").description)
        assertEquals("open **bold", content("/** open **bold").description)
        assertEquals("", content("/** @ref").description)
    }

    /**
     * Use case: `@see` with a definition, a missing one, free text and web addresses.
     * Expected: the definition and the addresses become links, the punctuation stays outside, everything else is kept.
     */
    fun testLinksBehindSee() {
        val content = content(
            "/**\n * @see Speed, the type\n * @see Missing\n * @see ITU-T X.680\n" +
                " * @see https://example.org/a_(b).\n * @see [here](https://example.org) Speed\n */",
        )

        assertEquals(
            listOf(
                "[Speed](psi_element://Speed), the type", "Missing", "ITU-T X.680",
                "<https://example.org/a_(b)>.", "[here](https://example.org) Speed",
            ),
            content.tags.map { it.text },
        )
    }
}
