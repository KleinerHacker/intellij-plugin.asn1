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

package org.pcsoft.intellij.plugin.asn1.language.feature.inspection

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.AsnBundle

/**
 * Tests for [AsnJoinMultiLineStringFix]: a character string over several lines is written in one line, with the
 * value of the string unchanged (X.680 clause 11.14.1: a line break and the spacing around it are no part of it).
 */
class AsnJoinMultiLineStringFixTest : BasePlatformTestCase() {
    private fun joinFixes() = myFixture.getAllQuickFixes()
        .filter { it.text == AsnBundle.message("quickfix.string.join-lines") }

    private fun applyFirstFix(text: String): String {
        myFixture.configureByText("test.asn", text)
        myFixture.doHighlighting()
        myFixture.launchAction(joinFixes().first())
        return myFixture.file.text
    }

    /**
     * Use case: a string over two lines, the second one indented.
     * Expected: the line break and the indent are removed, so the words are joined as the value already had them.
     */
    fun testLineBreakAndIndentAreRemoved() {
        val result = applyFirstFix("M DEFINITIONS ::= BEGIN a UTF8String ::= \"first line\n        second line\" END")

        assertEquals("M DEFINITIONS ::= BEGIN a UTF8String ::= \"first linesecond line\" END", result)
    }

    /**
     * Use case: spaces and tabs in front of and behind the line break, and spaces elsewhere in the string.
     * Expected: only the spacing around the line break is removed, the spaces inside a line stay.
     */
    fun testOnlySpacingAroundTheLineBreakIsRemoved() {
        val result = applyFirstFix("M DEFINITIONS ::= BEGIN a UTF8String ::= \"a  b \t\n \t c  d\" END")

        assertEquals("M DEFINITIONS ::= BEGIN a UTF8String ::= \"a  bc  d\" END", result)
    }

    /**
     * Use case: a string with a doubled quote on each side of a line break and several line breaks.
     * Expected: the doubled quotes stay, every line break is removed.
     */
    fun testDoubledQuotesAndSeveralLineBreaks() {
        val result = applyFirstFix("M DEFINITIONS ::= BEGIN a UTF8String ::= \"say \"\"hi\"\"\n  to\n\n  you\" END")

        assertEquals("M DEFINITIONS ::= BEGIN a UTF8String ::= \"say \"\"hi\"\"toyou\" END", result)
    }

    /**
     * Use case: two multi-line strings, the first fix is applied.
     * Expected: the first string is written in one line, the second one is left as it is.
     */
    fun testOnlyOneStringIsChanged() {
        val result = applyFirstFix(
            "M DEFINITIONS ::= BEGIN a UTF8String ::= \"one\ntwo\" b UTF8String ::= \"three\nfour\" END",
        )

        assertEquals(
            "M DEFINITIONS ::= BEGIN a UTF8String ::= \"onetwo\" b UTF8String ::= \"three\nfour\" END",
            result,
        )
    }

    /**
     * Use case: the fix is applied, then the text is checked again.
     * Expected: the string is in one line, so the warning and its fix are gone.
     */
    fun testFixIsGoneAfterwards() {
        applyFirstFix("M DEFINITIONS ::= BEGIN a UTF8String ::= \"one\ntwo\" END")
        myFixture.doHighlighting()

        assertTrue(joinFixes().isEmpty())
    }

    /**
     * Use case: a string in one line.
     * Expected: the fix is not offered at all.
     */
    fun testFixIsNotOfferedForASingleLineString() {
        myFixture.configureByText("test.asn", "M DEFINITIONS ::= BEGIN a UTF8String ::= \"one line\" END")
        myFixture.doHighlighting()

        assertTrue(joinFixes().isEmpty())
    }
}
