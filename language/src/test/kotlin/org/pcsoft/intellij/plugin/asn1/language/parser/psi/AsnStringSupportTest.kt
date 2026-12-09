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

import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase

/**
 * Tests for [AsnStringSupport]: which strings are multi-line and what a string looks like in one line.
 */
class AsnStringSupportTest : BasePlatformTestCase() {
    private fun stringValues(text: String) = PsiTreeUtil
        .collectElements(myFixture.configureByText("test.asn", text)) { it.node?.elementType == AsnTypes.STRING_VALUE }
        .toList()

    /**
     * Use case: a closed string with a line break, one without, and one that is not closed.
     * Expected: only the closed one with a line break is multi-line.
     */
    fun testIsMultiLine() {
        val strings = stringValues(
            "M DEFINITIONS ::= BEGIN a UTF8String ::= \"one\ntwo\" b UTF8String ::= \"one\" c UTF8String ::= \"open\nline",
        )

        assertEquals(listOf(true, false, false), strings.map { AsnStringSupport.isMultiLine(it) })
    }

    /**
     * Use case: a string text with a line break, spaces and tabs around it.
     * Expected: the line break and the spacing around it are gone, everything else stays.
     */
    fun testJoined() {
        assertEquals("\"a  bc  d\"", AsnStringSupport.joined("\"a  b \t\r\n \t c  d\""))
        assertEquals("\"abc\"", AsnStringSupport.joined("\"a\n\n\nb\r\nc\""))
        assertEquals("\"no break\"", AsnStringSupport.joined("\"no break\""))
        assertEquals("", AsnStringSupport.joined(""))
    }

    /**
     * Use case: a string over two lines, the second one indented, as the quickfix gets it.
     * Expected: the joined text is the string with the value it already had, the words are joined without a space.
     */
    fun testJoinedIsTheValueOfTheString() {
        val string = stringValues("M DEFINITIONS ::= BEGIN a UTF8String ::= \"first line\n        second line\" END").single()

        assertEquals("\"first linesecond line\"", AsnStringSupport.joined(string.text))
    }
}
