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

import com.intellij.codeInsight.CodeInsightSettings
import com.intellij.testFramework.fixtures.BasePlatformTestCase

/**
 * Tests for [org.pcsoft.intellij.plugin.asn1.language.feature.structure.AsnQuoteHandler]: typing a `"`/`'` either inserts its matching partner or, with text selected,
 * surrounds the selection with the pair - both platform features the quote handler enables.
 */
class AsnQuoteHandlerTest : BasePlatformTestCase() {
    /**
     * Use case: `"` typed where a cstring value is expected (X.680 clause 41), with "Insert pair quote" on.
     * Expected: the matching closing `"` is inserted automatically, caret left between both.
     */
    fun testTypingOpeningStringQuoteInsertsClosingQuote() {
        withPairQuoteSetting {
            myFixture.configureByText("test.asn", "M DEFINITIONS ::= BEGIN x UTF8String ::= <caret> END")
            myFixture.type('"')
            myFixture.checkResult("M DEFINITIONS ::= BEGIN x UTF8String ::= \"<caret>\" END")
        }
    }

    /**
     * Use case: `'` typed where a bit/octet string value is expected (X.680 clauses 22/23).
     * Expected: the matching closing `'` is inserted automatically, caret left between both.
     */
    fun testTypingOpeningBinaryQuoteInsertsClosingQuote() {
        withPairQuoteSetting {
            myFixture.configureByText("test.asn", "M DEFINITIONS ::= BEGIN x BIT STRING ::= <caret> END")
            myFixture.type('\'')
            myFixture.checkResult("M DEFINITIONS ::= BEGIN x BIT STRING ::= '<caret>' END")
        }
    }

    /**
     * Use case: the caret stands right in front of an already typed closing `"`, and that same character is
     * typed again.
     * Expected: no second `"` is inserted, the caret simply moves behind the existing one.
     */
    fun testTypingClosingStringQuoteMovesOverExistingOne() {
        withPairQuoteSetting {
            myFixture.configureByText("test.asn", "M DEFINITIONS ::= BEGIN x UTF8String ::= \"abc<caret>\" END")
            myFixture.type('"')
            myFixture.checkResult("M DEFINITIONS ::= BEGIN x UTF8String ::= \"abc\"<caret> END")
        }
    }

    /**
     * Use case: the caret stands right in front of an already typed closing `'B` (X.680's `B` suffix follows the
     * closing quote, not a bare `'B'` with the suffix inside), and `'` is typed again.
     * Expected: no second `'` is inserted, the caret simply moves behind the existing closing quote's own
     * character, landing in front of the `B` suffix (the quote is the first, not the last, character of that
     * token, unlike a plain closing `"`).
     */
    fun testTypingClosingBinaryQuoteMovesOverExistingOne() {
        withPairQuoteSetting {
            myFixture.configureByText("test.asn", "M DEFINITIONS ::= BEGIN x BIT STRING ::= '101<caret>'B END")
            myFixture.type('\'')
            myFixture.checkResult("M DEFINITIONS ::= BEGIN x BIT STRING ::= '101'<caret>B END")
        }
    }

    /**
     * Use case: `"` typed where a cstring value is expected, with another, already complete `UTF8String` value
     * assignment further down in the same file, on a later line. The lexer has no notion of a value assignment's
     * own boundaries, so a scan unbounded by line could run straight through this unrelated, later content and
     * mistake its own closing `"` for the terminator of the one just opened.
     * Expected: the matching closing `"` is still inserted automatically for the one just opened, regardless of
     * the unrelated, already closed string later in the file.
     */
    fun testTypingOpeningStringQuoteInsertsClosingQuoteDespiteLaterUnrelatedString() {
        withPairQuoteSetting {
            myFixture.configureByText(
                "test.asn",
                "M DEFINITIONS ::= BEGIN x UTF8String ::= <caret>\ny UTF8String ::= \"later\" END",
            )
            myFixture.type('"')
            myFixture.checkResult(
                "M DEFINITIONS ::= BEGIN x UTF8String ::= \"<caret>\"\ny UTF8String ::= \"later\" END",
            )
        }
    }

    /**
     * Use case: a selected word has `"` typed over it, with "Surround selection on typing quote or brace" on.
     * Expected: the selection is wrapped in a pair of `"` instead of being replaced by a single one.
     */
    fun testTypingStringQuoteOverSelectionSurroundsIt() {
        withSurroundSelectionSetting {
            myFixture.configureByText("test.asn", "M DEFINITIONS ::= BEGIN x UTF8String ::= <selection>abc</selection> END")
            myFixture.type('"')
            myFixture.checkResult("M DEFINITIONS ::= BEGIN x UTF8String ::= \"abc\" END")
        }
    }

    /**
     * Use case: a selected literal has `'` typed over it, with "Surround selection on typing quote or brace" on.
     * Expected: the selection is wrapped in a pair of `'` instead of being replaced by a single one.
     */
    fun testTypingBinaryQuoteOverSelectionSurroundsIt() {
        withSurroundSelectionSetting {
            myFixture.configureByText("test.asn", "M DEFINITIONS ::= BEGIN x BIT STRING ::= <selection>101B</selection> END")
            myFixture.type('\'')
            myFixture.checkResult("M DEFINITIONS ::= BEGIN x BIT STRING ::= '101B' END")
        }
    }

    private fun withPairQuoteSetting(action: () -> Unit) {
        val settings = CodeInsightSettings.getInstance()
        val original = settings.AUTOINSERT_PAIR_QUOTE
        settings.AUTOINSERT_PAIR_QUOTE = true
        try {
            action()
        } finally {
            settings.AUTOINSERT_PAIR_QUOTE = original
        }
    }

    private fun withSurroundSelectionSetting(action: () -> Unit) {
        val settings = CodeInsightSettings.getInstance()
        val original = settings.SURROUND_SELECTION_ON_QUOTE_TYPED
        settings.SURROUND_SELECTION_ON_QUOTE_TYPED = true
        try {
            action()
        } finally {
            settings.SURROUND_SELECTION_ON_QUOTE_TYPED = original
        }
    }
}
