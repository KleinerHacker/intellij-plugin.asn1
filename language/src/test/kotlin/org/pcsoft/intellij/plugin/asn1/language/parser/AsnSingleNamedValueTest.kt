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

import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.psi.PsiFile
import com.intellij.psi.tree.IElementType
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Tests for braces that look the same as a named value list and as an `OBJECT IDENTIFIER` value (`{ state busy }`,
 * `{ age 42 }`), where the declared type in front of the value decides.
 */
class AsnSingleNamedValueTest : BasePlatformTestCase() {
    private fun module(body: String) = "M DEFINITIONS ::= BEGIN $body END"

    private fun parse(body: String): PsiFile = myFixture.configureByText(AsnFileType, module(body))

    private fun count(file: PsiFile, type: IElementType): Int =
        PsiTreeUtil.collectElements(file) { it.node?.elementType == type }.size

    private fun assertNoErrors(body: String, namedValueLists: Int, objectIdentifiers: Int = 0) {
        val file = parse(body)
        val errors = myFixture.doHighlighting()
            .filter { it.severity >= HighlightSeverity.ERROR }
            .map { "${it.description}: ${it.text}" }
        assertEquals(body, emptyList<String>(), errors)
        assertEquals(body, namedValueLists, count(file, AsnTypes.NAMED_VALUE_LIST))
        assertEquals(body, objectIdentifiers, count(file, AsnTypes.OBJECT_IDENTIFIER_VALUE))
    }

    /**
     * Use case: a `SEQUENCE`/`SET` value with a single entry whose value is an enumeration item, a number or the name
     * of another value.
     * Expected: parsed as a named value list without error.
     */
    fun testSingleEntryOfSequenceAndSet() {
        assertNoErrors("x SEQUENCE { state ENUMERATED { idle, busy } } ::= { state busy }", 1)
        assertNoErrors("x SET { age INTEGER } ::= { age 42 }", 1)
        assertNoErrors("m INTEGER ::= 1 x SEQUENCE { limit INTEGER } ::= { limit m }", 1)
    }

    /**
     * Use case: such a single entry list as a `DEFAULT` value, as the value of a component, behind a `CHOICE`
     * alternative and several levels deep.
     * Expected: the type of the respective component decides, no error is reported.
     */
    fun testSingleEntryInNestedPositions() {
        assertNoErrors("x SEQUENCE { p SEQUENCE { n INTEGER } DEFAULT { n 1 } } ::= { }", 2)
        assertNoErrors("x SEQUENCE { a SEQUENCE { n INTEGER } } ::= { a { n 1 } }", 2)
        assertNoErrors("x CHOICE { c SEQUENCE { n INTEGER } } ::= c: { n 1 }", 1)
        assertNoErrors(
            "x SEQUENCE { o INTEGER, c CHOICE { s SEQUENCE { d SET { n INTEGER } } } } " +
                "::= { o 1, c s: /* comment */ { d { n -- comment\n 2 } } }",
            3,
        )
    }

    /**
     * Use case: braces of the same shape where an `OBJECT IDENTIFIER` is declared.
     * Expected: they stay an object identifier value.
     */
    fun testObjectIdentifierStaysObjectIdentifier() {
        assertNoErrors("x OBJECT IDENTIFIER ::= { iso standard }", 0, 1)
        assertNoErrors("x SEQUENCE { id OBJECT IDENTIFIER } ::= { id { iso standard } }", 1, 1)
        assertNoErrors("x SEQUENCE { id OBJECT IDENTIFIER DEFAULT { iso 3 } } ::= { }", 1, 1)
    }

    /**
     * Use case: the declared type is not a builtin type, so nothing can be known about it.
     * Expected: the braces are read as an object identifier value, as without type information.
     */
    fun testUnknownTypeKeepsObjectIdentifier() {
        val file = parse("x MyType ::= { a 1 }")
        assertEquals(1, count(file, AsnTypes.OBJECT_IDENTIFIER_VALUE))
        assertEquals(0, count(file, AsnTypes.NAMED_VALUE_LIST))
    }

    /**
     * Use case: the user types such values character by character, or the text in front of them is broken.
     * Expected: no exception and the tree always covers the whole text.
     */
    fun testIncompleteInput() {
        val text = module("x SEQUENCE { a SEQUENCE { n INTEGER } DEFAULT { n 1 } } ::= { a { n 2 } } /* c")
        for (length in 0..text.length) {
            assertEquals(text.substring(0, length), myFixture.configureByText(AsnFileType, text.substring(0, length)).text)
        }
        for (broken in listOf("{ a 1 }", "} ::= { a 1 }", ": { a 1 }", "x ::= { a 1 }", "x } DEFAULT { a 1", "a { b 1")) {
            assertEquals(module(broken), parse(broken).text)
        }
    }
}
