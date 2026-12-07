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
 * Tests for the completion of the element type and of the element values of `SEQUENCE OF`/`SET OF`.
 */
class AsnCollectionCompletionTest : BasePlatformTestCase() {
    private fun module(body: String) = "M DEFINITIONS ::= BEGIN $body END"

    private fun complete(body: String): List<String> {
        myFixture.configureByText("test.asn", module(body))
        myFixture.completeBasic()
        return myFixture.lookupElementStrings.orEmpty()
    }

    private fun assertOffered(body: String, vararg expected: String) =
        assertEquals(body, expected.sorted(), complete(body).sorted())

    /**
     * Use case: completion of an element, as the first and a following one, also in a nested collection.
     * Expected: what fits the element type.
     */
    fun testElementValues() {
        assertOffered("x SEQUENCE OF BOOLEAN ::= { <caret> }", "TRUE", "FALSE")
        assertOffered("x SET OF BOOLEAN ::= { TRUE, <caret> }", "TRUE", "FALSE")
        assertOffered("x SEQUENCE OF SEQUENCE OF BOOLEAN ::= { { TRUE }, { <caret> } }", "TRUE", "FALSE")
        assertOffered("x SEQUENCE OF ENUMERATED { off, on } ::= { off, <caret> }", "off", "on")
        assertOffered("low INTEGER ::= 1 high INTEGER ::= 2 x SEQUENCE OF INTEGER ::= { <caret> }", "low", "high")
    }

    /**
     * Use case: completion inside the braces of a structured or bit string element.
     * Expected: the component names respectively the named bits of the element type, no object identifier arcs.
     */
    fun testStructuredElements() {
        assertOffered("x SEQUENCE OF SEQUENCE { a INTEGER, b INTEGER } ::= { { <caret> } }", "a", "b")
        assertOffered("x SEQUENCE OF SEQUENCE { s ENUMERATED { low, up } } ::= { { s <caret> } }", "low", "up")
        assertOffered("x SET OF BIT STRING { r(0), w(1) } ::= { { <caret> } }", "r", "w")
        assertOffered("x SET OF CHOICE { mail IA5String, fax IA5String } ::= { <caret> }", "mail", "fax")
    }

    /**
     * Use case: completion in a collection with a named element, in front of and behind the name.
     * Expected: the element name, then values of the element type.
     */
    fun testNamedElement() {
        myFixture.configureByText("test.asn", module("x SET OF port INTEGER ::= { <caret> }"))
        if (myFixture.completeBasic() != null) myFixture.type('\n')
        myFixture.checkResult(module("x SET OF port INTEGER ::= { port }"))

        assertOffered("a INTEGER ::= 1 b INTEGER ::= 2 x SET OF port INTEGER ::= { port <caret> }", "a", "b")
    }

    /**
     * Use case: completion of a reference to a whole collection value.
     * Expected: only values of a collection with a fitting element type.
     */
    fun testReferenceToCollectionValue() {
        assertOffered(
            "a SEQUENCE OF INTEGER ::= { } b SEQUENCE OF INTEGER ::= { } c SEQUENCE OF BOOLEAN ::= { } " +
                    "d SET OF INTEGER ::= { } x SEQUENCE OF INTEGER ::= <caret>",
            "a",
            "b",
        )
    }

    /**
     * Use case: completion where the element type is due and behind a component's collection type.
     * Expected: the builtin types, respectively `OPTIONAL`/`DEFAULT` among the offers.
     */
    fun testTypePositions() {
        assertTrue(complete("x SEQUENCE OF <caret>").contains("INTEGER"))
        assertTrue(complete("x SEQUENCE { a SET OF <caret> } ::= { }").contains("INTEGER"))
        for (type in listOf("SEQUENCE OF INTEGER", "SET OF port INTEGER")) {
            val items = complete("x SEQUENCE { a $type <caret> } ::= { }")
            assertTrue(type, items.containsAll(listOf("OPTIONAL", "DEFAULT")))
        }
    }
}
