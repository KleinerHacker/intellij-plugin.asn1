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

package org.pcsoft.intellij.plugin.asn1.language.feature.reference

import com.intellij.psi.PsiElement
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Tests for the references of information object sets: the class of a set, an element that names an object or another
 * set, and the rename of the class, the object and the set.
 */
class AsnObjectSetReferenceTest : BasePlatformTestCase() {
    private val head = "OP ::= CLASS { &code INTEGER } WITH SYNTAX { CODE &code } one OP ::= { CODE 1 } two OP ::= { CODE 2 }"

    private fun module(body: String) = "M DEFINITIONS ::= BEGIN $head $body END"

    private fun resolveAtCaret(body: String): PsiElement? {
        myFixture.configureByText("test.asn", module(body))
        return myFixture.getReferenceAtCaretPositionWithAssertion().resolve()
    }

    /**
     * Use case: Ctrl+click on the class of a set.
     * Expected: it resolves to the class assignment of that name.
     */
    fun testClassResolves() {
        assertEquals(AsnTypes.CLASS_ASSIGNMENT, resolveAtCaret("S <caret>OP ::= { one }")?.node?.elementType)
    }

    /**
     * Use case: Ctrl+click on an element that names an object, and on one that names another set.
     * Expected: the first resolves to the object assignment, the second to the set assignment.
     */
    fun testElementsResolve() {
        assertEquals(AsnTypes.OBJECT_ASSIGNMENT, resolveAtCaret("S OP ::= { <caret>one | two }")?.node?.elementType)
        assertEquals(AsnTypes.OBJECT_SET_ASSIGNMENT, resolveAtCaret("A OP ::= { one } S OP ::= { <caret>A | two }")?.node?.elementType)
    }

    /**
     * Use case: Ctrl+click on an element that nothing declares.
     * Expected: no target.
     */
    fun testUnknownElementDoesNotResolve() {
        assertNull(resolveAtCaret("S OP ::= { <caret>missing }"))
    }

    /**
     * Use case: an object that is an element of a set is renamed.
     * Expected: the object and its use in the set are renamed together.
     */
    fun testRenameObject() {
        myFixture.configureByText("test.asn", module("S OP ::= { <caret>one | two }"))
        myFixture.renameElementAtCaret("first")

        assertTrue(myFixture.file.text.contains("first OP ::= {"))
        assertTrue(myFixture.file.text.contains("S OP ::= { first | two }"))
    }

    /**
     * Use case: a set that is an element of another set is renamed.
     * Expected: the set and its use are renamed together.
     */
    fun testRenameSet() {
        myFixture.configureByText("test.asn", module("A OP ::= { one } S OP ::= { <caret>A | two }"))
        myFixture.renameElementAtCaret("Base")

        assertTrue(myFixture.file.text.contains("Base OP ::= { one }"))
        assertTrue(myFixture.file.text.contains("S OP ::= { Base | two }"))
    }

    /**
     * Use case: the class of a set is renamed.
     * Expected: the class assignment and the class of the set are renamed together.
     */
    fun testRenameClass() {
        myFixture.configureByText("test.asn", module("S <caret>OP ::= { one }"))
        myFixture.renameElementAtCaret("OPERATION")

        assertTrue(myFixture.file.text.contains("OPERATION ::= CLASS"))
        assertTrue(myFixture.file.text.contains("S OPERATION ::= {"))
    }
}
