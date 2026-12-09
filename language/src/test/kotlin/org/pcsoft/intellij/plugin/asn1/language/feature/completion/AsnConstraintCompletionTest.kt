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
 * Tests for the completion inside and around constraints.
 */
class AsnConstraintCompletionTest : BasePlatformTestCase() {
    private fun complete(body: String): List<String> {
        myFixture.configureByText("test.asn", "M DEFINITIONS ::= BEGIN $body END")
        myFixture.completeBasic()
        return myFixture.lookupElementStrings.orEmpty()
    }

    private fun assertOffered(body: String, vararg expected: String) {
        val offered = complete(body)
        assertTrue("$body: $offered", offered.containsAll(expected.toList()))
    }

    private fun assertNotOffered(body: String, vararg unexpected: String) {
        val offered = complete(body)
        assertTrue("$body: $offered", unexpected.none { it in offered })
    }

    /**
     * Use case: completion at the start of a constraint of a string and of an integer type.
     * Expected: only the keywords fitting the type.
     */
    fun testKeywordsFitTheType() {
        assertOffered("x UTF8String (<caret>) ::= \"\"", "SIZE", "FROM", "PATTERN", "INCLUDES", "CONSTRAINED BY")
        assertNotOffered("x UTF8String (<caret>) ::= \"\"", "MIN", "WITH COMPONENTS", "CONTAINING")
        assertOffered("x INTEGER (<caret>) ::= 1", "MIN", "ALL EXCEPT")
        assertNotOffered("x INTEGER (<caret>) ::= 1", "SIZE", "FROM")
        assertOffered("x OCTET STRING (<caret>) ::= ''H", "SIZE", "CONTAINING", "ENCODED BY")
        assertOffered("x SEQUENCE (<caret>) OF INTEGER ::= { }", "SIZE", "WITH COMPONENT")
    }

    /**
     * Use case: completion behind `SEQUENCE`, behind an element, behind `..` and behind the multi word keywords.
     * Expected: the keyword that may follow.
     */
    fun testFollowingKeywords() {
        assertOffered("x SEQUENCE <caret>", "SIZE")
        assertOffered("x INTEGER (1 <caret>) ::= 1", "UNION", "INTERSECTION", "EXCEPT")
        assertOffered("x INTEGER (1..<caret>) ::= 1", "MAX")
        assertOffered("x SEQUENCE OF INTEGER (WITH <caret>) ::= { }", "COMPONENT", "COMPONENTS")
        assertOffered("x INTEGER (INCLUDES <caret>) ::= 1", "INTEGER")
        assertOffered("x OCTET STRING (CONTAINING <caret>) ::= ''H", "BOOLEAN")
    }

    /**
     * Use case: completion inside `WITH COMPONENTS`.
     * Expected: the component names, then the presence constraints.
     */
    fun testWithComponents() {
        val type = "x SEQUENCE { alpha INTEGER, beta INTEGER OPTIONAL }"
        assertOffered("$type (WITH COMPONENTS { <caret> }) ::= { }", "alpha", "beta")
        assertOffered("$type (WITH COMPONENTS { ..., <caret> }) ::= { }", "alpha", "beta")
        assertOffered("$type (WITH COMPONENTS { beta <caret> }) ::= { }", "PRESENT", "ABSENT", "OPTIONAL")
    }

    /**
     * Use case: completion of values inside constraints.
     * Expected: values of the type the constraint requires.
     */
    fun testValuesInsideConstraints() {
        val values = "low INTEGER ::= 1 high INTEGER ::= 2 name UTF8String ::= \"\""
        assertOffered("$values x UTF8String (SIZE (<caret>)) ::= \"\"", "low", "high")
        assertOffered("$values x INTEGER (low..<caret>) ::= 1", "high")
        assertOffered("$values x UTF8String (<caret>) ::= \"\"", "name")
        assertOffered("x ENUMERATED { off, on } (<caret>) ::= off", "off", "on")
        assertOffered("x BOOLEAN (<caret>) ::= TRUE", "TRUE", "FALSE")
        assertOffered("x REAL ::= <caret>", "PLUS-INFINITY", "MINUS-INFINITY", "NOT-A-NUMBER")
    }

    /**
     * Use case: completion behind a component whose type is constrained, and behind the constrained type of a value.
     * Expected: `OPTIONAL`/`DEFAULT` for the component, values for the assignment and the `DEFAULT`.
     */
    fun testBehindConstraints() {
        assertOffered("x SEQUENCE { a INTEGER (0..9) <caret> } ::= { }", "OPTIONAL", "DEFAULT")
        assertOffered("x BOOLEAN (TRUE) ::= <caret>", "TRUE")
        assertOffered("x SEQUENCE { a BOOLEAN (TRUE) DEFAULT <caret> } ::= { }", "TRUE")
        assertOffered("x SEQUENCE SIZE (1) OF BOOLEAN ::= { <caret> }", "TRUE", "FALSE")
        assertOffered("x SEQUENCE { a INTEGER (1, ..., 2), b BOOLEAN } ::= { <caret> }", "a", "b")
    }

    /**
     * Use case: completion behind the `(` of a named bit, which is no constraint.
     * Expected: the integer values, no constraint keyword.
     */
    fun testNamedBitPositionIsNoConstraint() {
        val body = "low INTEGER ::= 1 high INTEGER ::= 2 x BIT STRING { a(<caret>) } ::= { }"
        assertOffered(body, "low", "high")
        assertNotOffered(body, "SIZE", "MIN")
    }
}
