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

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.feature.documentation.AsnDocCommentMarkdown

/**
 * Tests for [AsnDocCommentFormatting]: the layout of a documentation comment.
 */
class AsnDocCommentFormattingTest : BasePlatformTestCase() {
    /**
     * Asserts that [written] is laid out as [expected], that a second run changes nothing and that the quick
     * documentation shows the same before and after.
     */
    private fun assertLaidOut(written: String, expected: String, indent: String = "") {
        assertEquals(expected, AsnDocCommentFormatting.formatted(written, indent))
        assertEquals(expected, AsnDocCommentFormatting.formatted(expected, indent))
        assertEquals(
            AsnDocCommentMarkdown.contentOf(written) { null },
            AsnDocCommentMarkdown.contentOf(expected) { null },
        )
    }

    /**
     * Use case: the tags stand in any way behind the text, with colons, empty lines and a description over two lines.
     * Expected: the text on top, an empty line, the tags as a table whose texts start in the same column.
     */
    fun testTagsBecomeATable() = assertLaidOut(
        """
        /**
         * The speed of a vehicle.
         * @field value: the measured speed
         *
         * @param confidence how reliable it is,
         * in percent
         * @category Kinematics
         *   @note:   rounded
         */
        """.trimIndent(),
        """
        /**
         * The speed of a vehicle.
         *
         * @field value       the measured speed
         * @param confidence  how reliable it is,
         *                    in percent
         * @category          Kinematics
         * @note              rounded
         */
        """.trimIndent(),
    )

    /**
     * Use case: the comment stands in front of an indented declaration.
     * Expected: every line behind the first one gets the indent of the declaration.
     */
    fun testIndentOfTheDeclarationIsKept() {
        val result = AsnDocCommentFormatting.formatted("/**\n* Text\n*\n*\n* @note x\n*/", "    ")

        assertEquals("/**\n     * Text\n     *\n     * @note  x\n     */", result)
    }

    /**
     * Use case: `@brief` and `@details` stand between other tags.
     * Expected: they are running text and move on top, the other tags keep their order in the table.
     */
    fun testBriefAndDetailsStandOnTop() = assertLaidOut(
        """
        /**
         * @see X.680
         * @brief A person.
         * @details More about
         *          them.
         * @note x
         */
        """.trimIndent(),
        """
        /**
         * @brief A person.
         *
         * @details More about
         * them.
         *
         * @see   X.680
         * @note  x
         */
        """.trimIndent(),
    )

    /**
     * Use case: a reference at the start of a line and a field of a class with its ampersand.
     * Expected: the name belongs to the left column, the ampersand stays.
     */
    fun testNamesBelongToTheLeftColumn() = assertLaidOut(
        """
        /**
         * @ref activeBit stands here
         * @field &code: the code
         */
        """.trimIndent(),
        """
        /**
         * @ref activeBit  stands here
         * @field &code    the code
         */
        """.trimIndent(),
    )

    /**
     * Use case: the running text has a heading, a nested list and a block of code.
     * Expected: nothing of the Markdown changes.
     */
    fun testMarkdownOfTheTextStays() {
        val written = """
            /**
             * # Title
             *
             * - a
             *     - nested
             *
             * ```
             * @note is code
             *     indented
             * ```
             */
        """.trimIndent()

        assertLaidOut(written, written)
    }

    /**
     * Use case: a tag has a nested list below its first line.
     * Expected: the list moves into the column of the texts and keeps its own indent.
     */
    fun testFollowingLinesKeepTheirOwnIndent() = assertLaidOut(
        """
        /**
         * @note Steps:
         *       - one
         *         - two
         * @see X
         */
        """.trimIndent(),
        """
        /**
         * @note  Steps:
         *        - one
         *          - two
         * @see   X
         */
        """.trimIndent(),
    )

    /**
     * Use case: a list starts behind its tag, its sub item is indented by two blanks only.
     * Expected: it stays a sub item and moves into the column of the texts.
     */
    fun testListStartingBehindATagKeepsItsSubItems() = assertLaidOut(
        """
        /**
         * @note - a
         *   - b
         */
        """.trimIndent(),
        """
        /**
         * @note  - a
         *          - b
         */
        """.trimIndent(),
    )

    /**
     * Use case: a tag has code which is indented behind an empty line.
     * Expected: it stays indented by four blanks within the column, so it stays code.
     */
    fun testIndentedCodeStays() = assertLaidOut(
        """
        /**
         * @note Example:
         *
         *     code
         */
        """.trimIndent(),
        """
        /**
         * @note  Example:
         *
         *            code
         */
        """.trimIndent(),
    )

    /**
     * Use case: text sticks to the name behind a tag.
     * Expected: it stays there, only the other tags are aligned.
     */
    fun testTextStickingToTheNameStays() = assertLaidOut(
        """
        /**
         * @field name's value
         * @note x
         */
        """.trimIndent(),
        """
        /**
         * @field name's value
         * @note        x
         */
        """.trimIndent(),
    )

    /**
     * Use case: a tag has no text in its line, one only names a member.
     * Expected: no blanks at the end of these lines, the text of the next line stands in the column.
     */
    fun testTagsWithoutTextInTheirLine() = assertLaidOut(
        """
        /**
         * @field members
         * @note
         * on the next line
         */
        """.trimIndent(),
        """
        /**
         * @field members
         * @note
         *                 on the next line
         */
        """.trimIndent(),
    )

    /**
     * Use case: a comment without asterisks, with a tag the plugin does not know.
     * Expected: every line gets an asterisk, the indentation between the lines stays, the unknown tag is in the table.
     */
    fun testCommentWithoutAsterisksGetsThem() = assertLaidOut(
        "/**\n  First line\n    indented\n  @unit:  metres\n*/",
        "/**\n * First line\n *   indented\n *\n * @unit  metres\n */",
    )

    /**
     * Use case: text stands on the line which opens the comment and on the one which closes it.
     * Expected: both ends of the comment get their own lines.
     */
    fun testEndsOfTheCommentGetTheirOwnLines() = assertLaidOut(
        "/** Head\n * more */",
        "/**\n * Head\n * more\n */",
    )

    /**
     * Use case: the comment is framed with further asterisks.
     * Expected: the frame stays.
     */
    fun testStarsOfTheFrameStay() = assertLaidOut("/***\n * Title\n **/", "/***\n * Title\n **/")

    /**
     * Use case: comments which are no documentation, are written in one line, are not closed or have no text.
     * Expected: they stay as they are.
     */
    fun testCommentsWhichStayAsTheyAre() {
        val comments = listOf(
            "/** one line */", "/* no documentation\n */", "/**\n * not closed", "/** /* inner\n */", "/**\n */",
            "/**\n *\n */",
        )

        for (comment in comments) {
            assertNull(comment, AsnDocCommentFormatting.formatted(comment, ""))
        }
    }

    /**
     * Use case: a block of code which is not closed belongs to `@details` behind another tag.
     * Expected: moving it on top would turn the other tag into code, so the comment stays as it is.
     */
    fun testUnclosedCodeWhichWouldSwallowATag() {
        assertNull(AsnDocCommentFormatting.formatted("/**\n * @note x\n * @details see\n * ```\n * code\n */", ""))
    }
}
