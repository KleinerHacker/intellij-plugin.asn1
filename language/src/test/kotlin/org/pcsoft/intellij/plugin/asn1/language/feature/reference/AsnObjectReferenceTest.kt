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
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnClassSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Tests for the references of information objects: the class of an object, the field of a setting in the raw notation, the
 * field a word of the `WITH SYNTAX` notation introduces, and a value that names an object; with the rename of the class,
 * the field and the object.
 */
class AsnObjectReferenceTest : BasePlatformTestCase() {
    private val head = "OP ::= CLASS { &code INTEGER, &Arg } WITH SYNTAX { CODE &code ARG &Arg }"

    private fun module(body: String) = "M DEFINITIONS ::= BEGIN $head $body END"

    private fun resolveAtCaret(body: String): PsiElement? {
        myFixture.configureByText("test.asn", module(body))
        return myFixture.getReferenceAtCaretPositionWithAssertion().resolve()
    }

    /**
     * Use case: Ctrl+click on the class of an object.
     * Expected: it resolves to the class assignment of that name.
     */
    fun testClassResolves() {
        val target = resolveAtCaret("a <caret>OP ::= { &code 1, &Arg INTEGER }")

        assertEquals(AsnTypes.CLASS_ASSIGNMENT, target?.node?.elementType)
    }

    /**
     * Use case: Ctrl+click on a field written with an ampersand in the raw notation.
     * Expected: it resolves to the `classField` of that name, for a value field and a type field.
     */
    fun testRawFieldResolves() {
        assertEquals("code", AsnClassSupport.nameOf(resolveAtCaret("a OP ::= { &<caret>code 1, &Arg INTEGER }")!!))
        assertEquals("Arg", AsnClassSupport.nameOf(resolveAtCaret("a OP ::= { &code 1, &<caret>Arg INTEGER }")!!))
    }

    /**
     * Use case: Ctrl+click on a word of the `WITH SYNTAX` notation.
     * Expected: it resolves to the field the word introduces; a word that is no literal of the class resolves to nothing.
     */
    fun testSyntaxWordResolves() {
        myFixture.configureByText("test.asn", module("a OP ::= { <caret>CODE 1 ARG INTEGER }"))
        val target = myFixture.getReferenceAtCaretPositionWithAssertion().resolve()

        assertEquals("code", AsnClassSupport.nameOf(target!!))
    }

    /**
     * Use case: Ctrl+click on a field the class does not declare.
     * Expected: no target.
     */
    fun testUnknownFieldDoesNotResolve() {
        assertNull(resolveAtCaret("a OP ::= { &<caret>other 1 }"))
    }

    /**
     * Use case: the class is renamed.
     * Expected: the class assignment and the class of the object are renamed together.
     */
    fun testRenameClass() {
        myFixture.configureByText("test.asn", module("a <caret>OP ::= { &code 1, &Arg INTEGER }"))
        myFixture.renameElementAtCaret("OPERATION")

        assertTrue(myFixture.file.text.contains("OPERATION ::= CLASS"))
        assertTrue(myFixture.file.text.contains("a OPERATION ::= {"))
    }

    /**
     * Use case: the field is renamed.
     * Expected: the field and its setting in the raw notation are renamed, the ampersand stays.
     */
    fun testRenameField() {
        myFixture.configureByText("test.asn", module("a OP ::= { &<caret>code 1, &Arg INTEGER }"))
        myFixture.renameElementAtCaret("number")

        assertTrue(myFixture.file.text.contains("&number INTEGER"))
        assertTrue(myFixture.file.text.contains("&number 1"))
    }

    /**
     * Use case: an object is used as the value of a field of another object, and renamed.
     * Expected: the name resolves to the object and the use is renamed together with it.
     */
    fun testObjectAsValue() {
        val text = "P ::= CLASS { &o ANY } x OP ::= { &code 1, &Arg INTEGER } y P ::= { &o <caret>x }"
        myFixture.configureByText("test.asn", "M DEFINITIONS ::= BEGIN $head $text END")
        val target = myFixture.getReferenceAtCaretPositionWithAssertion().resolve()

        assertEquals(AsnTypes.OBJECT_ASSIGNMENT, target?.node?.elementType)
        myFixture.renameElementAtCaret("z")
        assertTrue(myFixture.file.text.contains("&o z"))
        assertTrue(myFixture.file.text.contains("z OP ::="))
    }
}
