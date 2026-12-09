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

package org.pcsoft.intellij.plugin.asn1.language.parser

import com.intellij.codeInsight.daemon.impl.HighlightInfo
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.AsnBundle

/**
 * Tests for [AsnMultiLineStringAnnotator]: the warning for a character string that spans several lines.
 */
class AsnMultiLineStringAnnotatorTest : BasePlatformTestCase() {
    private fun warnings(text: String): List<HighlightInfo> {
        myFixture.configureByText("test.asn", text)
        return myFixture.doHighlighting()
            .filter { it.severity == HighlightSeverity.WARNING && it.description == MESSAGE }
    }

    /**
     * Use case: a character string with a line break inside, in a value assignment.
     * Expected: one warning that covers the whole string, from its opening to its closing quote.
     */
    fun testMultiLineStringIsReported() {
        val text = "M DEFINITIONS ::= BEGIN a UTF8String ::= \"first line\n    second line\" END"

        val found = warnings(text)

        assertEquals(1, found.size)
        assertEquals("\"first line\n    second line\"", text.substring(found[0].startOffset, found[0].endOffset))
    }

    /**
     * Use case: two strings, one in one line and one over two lines.
     * Expected: only the multi-line one is reported.
     */
    fun testOnlyTheMultiLineStringIsReported() {
        val text = "M DEFINITIONS ::= BEGIN a UTF8String ::= \"one\" b UTF8String ::= \"two\nlines\" END"

        val found = warnings(text)

        assertEquals(1, found.size)
        assertEquals("\"two\nlines\"", text.substring(found[0].startOffset, found[0].endOffset))
    }

    /**
     * Use case: a string in one line, also an empty one and one with a doubled quote.
     * Expected: no warning.
     */
    fun testSingleLineStringIsNotReported() {
        assertTrue(warnings("M DEFINITIONS ::= BEGIN a UTF8String ::= \"one line\" END").isEmpty())
        assertTrue(warnings("M DEFINITIONS ::= BEGIN a UTF8String ::= \"\" END").isEmpty())
        assertTrue(warnings("M DEFINITIONS ::= BEGIN a UTF8String ::= \"say \"\"hi\"\"\" END").isEmpty())
    }

    /**
     * Use case: a bit string and an octet string over two lines; their whitespace has no meaning.
     * Expected: no warning.
     */
    fun testBitAndOctetStringsAreNotReported() {
        assertTrue(warnings("M DEFINITIONS ::= BEGIN a BIT STRING ::= '01\n10'B END").isEmpty())
        assertTrue(warnings("M DEFINITIONS ::= BEGIN a OCTET STRING ::= 'AB\nCD'H END").isEmpty())
    }

    /**
     * Use case: a string that is not closed yet, the user is still typing it.
     * Expected: no warning and no exception, the string is reported as incomplete anyway.
     */
    fun testUnterminatedStringIsNotReported() {
        assertTrue(warnings("M DEFINITIONS ::= BEGIN a UTF8String ::= \"open\nstill open").isEmpty())
    }

    /**
     * Use case: the warning of a multi-line string.
     * Expected: it has a quickfix that writes the string in one line.
     */
    fun testWarningOffersTheQuickfix() {
        myFixture.configureByText("test.asn", "M DEFINITIONS ::= BEGIN a UTF8String ::= \"first\n second\" END")
        myFixture.doHighlighting()

        assertTrue(myFixture.getAllQuickFixes().any { it.text == AsnBundle.message("quickfix.string.join-lines") })
    }

    private companion object {
        val MESSAGE: String = AsnBundle.message("annotator.string.multi-line")
    }
}
