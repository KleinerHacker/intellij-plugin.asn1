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

import com.intellij.codeInsight.lookup.Lookup
import com.intellij.testFramework.fixtures.BasePlatformTestCase

/**
 * Tests for the completion of information objects: the classes behind the name of an object, and in its body the fields
 * of the raw notation (with ampersand) and the words of the `WITH SYNTAX` notation, the values of a field and the types
 * of a type field.
 */
class AsnObjectCompletionTest : BasePlatformTestCase() {
    private val head = "OP ::= CLASS { &code INTEGER, &flag BOOLEAN OPTIONAL, &Arg } WITH SYNTAX { CODE &code [FLAG &flag] ARG &Arg }"

    private fun complete(body: String): List<String> {
        myFixture.configureByText("test.asn", "M DEFINITIONS ::= BEGIN $head $body END")
        myFixture.completeBasic()
        return myFixture.lookupElementStrings ?: emptyList()
    }

    /**
     * Use case: completion behind the name of an assignment.
     * Expected: the class of the module is offered next to the types.
     */
    fun testClassBehindName() {
        assertContainsElements(complete("a <caret>"), "OP", "INTEGER")
    }

    /**
     * Use case: completion in the empty body of an object.
     * Expected: the fields of the raw notation and the words of the `WITH SYNTAX` notation are offered.
     */
    fun testEmptyBodyOffersBothNotations() {
        val items = complete("a OP ::= { <caret> }")

        assertContainsElements(items, "code", "flag", "Arg", "CODE", "FLAG", "ARG")
    }

    /**
     * Use case: completion after the first setting in each notation.
     * Expected: only the notation in use is offered, and a field that is set stays in the list (shown in red letters, see
     * [AsnUsedItemsCompletionTest]).
     */
    fun testNotationStaysFixed() {
        val raw = complete("a OP ::= { &code 1, <caret> }")
        assertContainsElements(raw, "code", "flag", "Arg")
        assertDoesntContain(raw, "CODE", "FLAG", "ARG")
        val syntax = complete("a OP ::= { CODE 1 <caret> }")
        assertContainsElements(syntax, "CODE", "FLAG", "ARG")
        assertDoesntContain(syntax, "code", "flag", "Arg")
    }

    /**
     * Use case: completion behind the ampersand.
     * Expected: all fields of the class, also the one that is set already.
     */
    fun testFieldsBehindAmpersand() {
        val items = complete("a OP ::= { &code 1, &<caret> }")

        assertContainsElements(items, "code", "flag", "Arg")
    }

    /**
     * Use case: a field is typed without ampersand and completed.
     * Expected: the field is inserted with its ampersand.
     */
    fun testAmpersandIsInserted() {
        myFixture.configureByText("test.asn", "M DEFINITIONS ::= BEGIN $head a OP ::= { Ar<caret> } END")
        myFixture.completeBasic()
        val lookup = myFixture.lookup
        if (lookup != null) {
            lookup.currentItem = myFixture.lookupElements!!.first { it.lookupString == "Arg" }
            myFixture.finishLookup(Lookup.NORMAL_SELECT_CHAR)
        }

        assertTrue(myFixture.file.text.contains("{ &Arg"))
    }

    /**
     * Use case: completion behind a type field and behind a value field of the type `BOOLEAN`.
     * Expected: types for the type field, `TRUE` and `FALSE` for the value field.
     */
    fun testValuesAndTypes() {
        assertContainsElements(complete("a OP ::= { CODE 1 ARG <caret> }"), "INTEGER", "OCTET STRING")
        assertContainsElements(complete("a OP ::= { &flag <caret> }"), "TRUE", "FALSE")
        assertDoesntContain(complete("a OP ::= { &flag <caret> }"), "INTEGER")
    }

    /**
     * Use case: completion behind a type field, in the raw and in the `WITH SYNTAX` notation, where the type may also
     * be started as an `objectClassFieldType` (X.681 clause 14, e.g. `OP.&Arg`).
     * Expected: the classes of the module are offered next to the builtin types, same as at any other type position.
     */
    fun testClassOfferedForTypeField() {
        assertContainsElements(complete("a OP ::= { CODE 1 ARG <caret> }"), "OP")
        assertContainsElements(complete("a OP ::= { &Arg <caret> }"), "OP")
    }
}
