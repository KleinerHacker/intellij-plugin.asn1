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
 * Tests for the completion of type assignments: the names of the type assignments of the module are offered at every
 * place the builtin types are offered, and the values, items, components and keywords of a type reached through a
 * chain of type assignments (up to five levels) are offered as for a written out type.
 */
class AsnTypeAssignmentCompletionTest : BasePlatformTestCase() {
    private val types = "Level ::= INTEGER Color ::= ENUMERATED { red, green } "

    private fun complete(body: String): List<String> {
        myFixture.configureByText("test.asn", "M DEFINITIONS ::= BEGIN $body END")
        myFixture.completeBasic()
        return myFixture.lookupElementStrings ?: emptyList()
    }

    /**
     * Use case: completion directly behind `::=` of a type assignment.
     * Expected: builtin types and the names of the other type assignments are offered, not the one being written.
     */
    fun testBehindAssignOfTypeAssignment() {
        val items = complete("${types}Mark ::= <caret>")
        assertContainsElements(items, "INTEGER", "SEQUENCE", "Level", "Color")
        assertDoesntContain(items, "Mark")
    }

    /**
     * Use case: completion at the type of a value assignment.
     * Expected: the names of the type assignments are offered next to the builtin types.
     */
    fun testTypeOfValueAssignment() {
        assertContainsElements(complete("${types}x <caret> ::= 1"), "INTEGER", "Level", "Color")
    }

    /**
     * Use case: completion at the type of a component (behind its name), behind a tag, behind `OF` and at the
     * named element type.
     * Expected: the names of the type assignments are offered everywhere a builtin type is.
     */
    fun testEveryTypePosition() {
        for (body in listOf(
            "${types}P ::= SEQUENCE { a <caret> }",
            "${types}P ::= SEQUENCE { a INTEGER, b <caret> }",
            "${types}P ::= CHOICE { a <caret> }",
            "${types}x SET { a <caret> } ::= { }",
            "${types}P ::= [0] <caret>",
            "${types}P ::= SEQUENCE { a [1] <caret> }",
            "${types}P ::= SEQUENCE OF <caret>",
            "${types}P ::= SET OF e <caret>",
        )) {
            assertContainsElements(complete(body), "INTEGER", "Level", "Color")
        }
    }

    /**
     * Use case: a prefix of a type name is typed.
     * Expected: only matching names are offered.
     */
    fun testPrefixFilters() {
        val items = complete("${types}Lexical ::= BOOLEAN x Le<caret> ::= 1")
        assertContainsElements(items, "Level", "Lexical")
        assertDoesntContain(items, "Color")
    }

    /**
     * Use case: the value of a value assignment whose type is a chain of five type assignments over an enumeration.
     * Expected: the enumeration items are offered as for the written out enumeration.
     */
    fun testEnumerationItemsThroughFiveLevels() {
        val items = complete(
            "A ::= ENUMERATED { red, green } B ::= A C ::= B D ::= C E ::= D x E ::= <caret>",
        )
        assertContainsElements(items, "red", "green")
    }

    /**
     * Use case: the value of a type that names a structure, the component names are typed.
     * Expected: the component names of the structure are offered.
     */
    fun testComponentNamesThroughReference() {
        val items = complete("P ::= SEQUENCE { name UTF8String, age INTEGER } Q ::= P x Q ::= { <caret> }")
        assertContainsElements(items, "name", "age")
    }

    /**
     * Use case: the value of a type that names a choice.
     * Expected: the alternatives are offered.
     */
    fun testChoiceAlternativesThroughReference() {
        val items = complete("K ::= CHOICE { text UTF8String, number INTEGER } L ::= K x L ::= <caret>")
        assertContainsElements(items, "text", "number")
    }

    /**
     * Use case: the value of a type that names a boolean or a bit string.
     * Expected: the literals `TRUE`/`FALSE` resp. the named bits are offered.
     */
    fun testLiteralsAndBitsThroughReference() {
        assertContainsElements(complete("B ::= BOOLEAN C ::= B x C ::= <caret>"), "TRUE", "FALSE")
        assertContainsElements(complete("F ::= BIT STRING { read(0), write(1) } G ::= F x G ::= { <caret> }"), "read", "write")
    }

    /**
     * Use case: value assignments are looked for by a `DEFAULT` of an integer type that names a type assignment.
     * Expected: the value assignments of type integer are offered, also if their type is a chain.
     */
    fun testDefaultOffersValuesOfReferencedType() {
        val items = complete("Level ::= INTEGER Mark ::= Level max Mark ::= 3 P ::= SEQUENCE { a Level DEFAULT <caret> }")
        assertContainsElements(items, "max")
    }

    /**
     * Use case: the user is behind a component with a type name and may add `OPTIONAL` or `DEFAULT`.
     * Expected: both keywords are offered.
     */
    fun testOptionalAndDefaultBehindReferenceComponent() {
        assertContainsElements(complete("${types}P ::= SEQUENCE { a Level <caret> }"), "OPTIONAL", "DEFAULT")
    }

    /**
     * Use case: completion in broken text with type assignments around.
     * Expected: no exception for any caret position of a small module.
     */
    fun testCompletionInIncompleteText() {
        val text = "M DEFINITIONS ::= BEGIN Level ::= INTEGER P ::= SEQUENCE { a Level, b SEQUENCE OF Le } END"
        for (offset in text.indices step 4) {
            myFixture.configureByText("test.asn", text.substring(0, offset) + "<caret>" + text.substring(offset))
            myFixture.completeBasic()
        }
    }
}
