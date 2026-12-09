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

package org.pcsoft.intellij.plugin.asn1.language.feature.completion

import com.intellij.testFramework.fixtures.BasePlatformTestCase

/**
 * Tests for the completion at value positions inside `DEFAULT` and nested values, and of value references.
 */
class AsnValueCompletionTest : BasePlatformTestCase() {
    private fun module(body: String) = "M DEFINITIONS ::= BEGIN $body END"

    private fun complete(body: String): List<String> {
        myFixture.configureByText("test.asn", module(body))
        myFixture.completeBasic()
        return myFixture.lookupElementStrings.orEmpty()
    }

    private fun assertOffered(body: String, vararg expected: String) =
        assertEquals(body, expected.sorted(), complete(body).sorted())

    /**
     * Use case: completion of an enumeration item as `DEFAULT` and as the value of a component, as the first and a
     * following entry.
     * Expected: exactly the items of that component's own enumeration.
     */
    fun testEnumerationItemsInNestedPositions() {
        assertOffered("x SEQUENCE { m ENUMERATED { off, on } DEFAULT <caret> } ::= { }", "off", "on")
        assertOffered("x SEQUENCE { s ENUMERATED { idle, busy } } ::= { s <caret> }", "idle", "busy")
        assertOffered(
            "x SEQUENCE { n INTEGER, s ENUMERATED { idle, busy } } ::= { n 1, s <caret> }",
            "idle",
            "busy",
        )
    }

    /**
     * Use case: completion inside the braces of a named bit value as `DEFAULT` and nested in a value.
     * Expected: exactly the named bits of that component.
     */
    fun testNamedBitsInNestedPositions() {
        assertOffered("x SEQUENCE { f BIT STRING { r(0), w(1) } DEFAULT { <caret> } } ::= { }", "r", "w")
        assertOffered("x SEQUENCE { f BIT STRING { r(0), w(1) } } ::= { f { r, <caret> } }", "r", "w")
    }

    /**
     * Use case: completion of a `BOOLEAN` component value and of a `CHOICE` component's alternative.
     * Expected: the literals respectively the alternative names.
     */
    fun testLiteralsAndAlternativesInNestedPositions() {
        assertOffered("x SEQUENCE { b BOOLEAN } ::= { b <caret> }", "TRUE", "FALSE")
        assertOffered("x SEQUENCE { c CHOICE { mail IA5String, fax IA5String } } ::= { c <caret> }", "mail", "fax")
        assertOffered("x CHOICE { c BOOLEAN } ::= c: <caret>", "TRUE", "FALSE")
    }

    /**
     * Use case: completion of a value naming another value, behind `::=`, as `DEFAULT` and inside a value.
     * Expected: only the values of a fitting type, never the one being written.
     */
    fun testValueReferences() {
        val constants = "low INTEGER ::= 1 high INTEGER ::= 9 flag BOOLEAN ::= TRUE "
        assertOffered("${constants}x INTEGER ::= <caret>", "low", "high")
        assertOffered("${constants}x SEQUENCE { n INTEGER DEFAULT <caret> } ::= { }", "low", "high")
        assertOffered("${constants}x SEQUENCE { n INTEGER } ::= { n <caret> }", "low", "high")
    }

    /**
     * Use case: values of character string types and of enumerations are offered as value references.
     * Expected: any string type fits a string type, an enumeration only one declaring the same items.
     */
    fun testValueReferenceTypeCompatibility() {
        assertOffered(
            "a IA5String ::= \"a\" b UTF8String ::= \"b\" n INTEGER ::= 1 x PrintableString ::= <caret>",
            "a",
            "b",
        )
        assertOffered(
            "same ENUMERATED { off, on } ::= off other ENUMERATED { red } ::= red x ENUMERATED { off, on } ::= <caret>",
            "off",
            "on",
            "same",
        )
    }

    /**
     * Use case: a typed prefix matches a single value.
     * Expected: it is completed.
     */
    fun testPrefixIsCompleted() {
        myFixture.configureByText("test.asn", module("maximum INTEGER ::= 1 x INTEGER ::= max<caret>"))
        if (myFixture.completeBasic() != null) myFixture.type('\n')
        myFixture.checkResult(module("maximum INTEGER ::= 1 x INTEGER ::= maximum"))
    }

    /**
     * Use case: completion with the caret inside an already written nested enumeration item.
     * Expected: every item is offered only once.
     */
    fun testNoDuplicatesInsideExistingName() {
        val items = complete("x SEQUENCE { s ENUMERATED { idle, ill } } ::= { s i<caret>dle }")
        assertEquals(items.distinct(), items)
    }

    /**
     * Use case: completion behind a component name inside a value, which looks like the position behind the name of
     * a value assignment.
     * Expected: no builtin type is offered.
     */
    fun testNoBuiltinTypeAtValuePosition() {
        assertFalse(complete("x SEQUENCE { s UTF8String } ::= { s <caret> }").contains("INTEGER"))
    }

    /**
     * Use case: completion in incomplete or unusual text around value positions.
     * Expected: nothing fails.
     */
    fun testIncompleteText() {
        for (body in listOf("{ <caret>", "a { <caret>", ": <caret>", "x ::= <caret>", "x SEQUENCE { ::= { a <caret>", ", <caret>")) {
            complete(body)
        }
    }
}
