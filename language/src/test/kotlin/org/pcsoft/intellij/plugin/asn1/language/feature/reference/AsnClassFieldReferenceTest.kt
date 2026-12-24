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
 * Tests for [AsnClassFieldReference]: a field written in the `WITH SYNTAX` list of a class resolves to the field of the
 * same name of its own class (with and without ampersand, for value fields and type fields, in nested groups), and the
 * rename of the field and of the reference keeps both sides consistent.
 */
class AsnClassFieldReferenceTest : BasePlatformTestCase() {
    private fun module(body: String) = "M DEFINITIONS ::= BEGIN $body END"

    private fun resolveAtCaret(body: String): PsiElement? {
        myFixture.configureByText("test.asn", module(body))
        return myFixture.getReferenceAtCaretPositionWithAssertion().resolve()
    }

    private val head = "OP ::= CLASS { &code INTEGER, &Arg } WITH SYNTAX"

    /**
     * Use case: Ctrl+click on a value field and on a type field in the `WITH SYNTAX` list.
     * Expected: the reference resolves to the `classField` of that name.
     */
    fun testResolveToField() {
        val value = resolveAtCaret("$head { CODE &<caret>code }")
        assertEquals(AsnTypes.CLASS_FIELD, value?.node?.elementType)
        assertEquals("code", AsnClassSupport.nameOf(value!!))
        val type = resolveAtCaret("$head { ARG &<caret>Arg }")
        assertEquals("Arg", AsnClassSupport.nameOf(type!!))
    }

    /**
     * Use case: the field is written without ampersand (an error, but the reference works as well), and inside a nested group.
     * Expected: it resolves just the same.
     */
    fun testResolveWithoutAmpersandAndInGroup() {
        assertEquals("code", AsnClassSupport.nameOf(resolveAtCaret("$head { CODE <caret>code }")!!))
        assertEquals("Arg", AsnClassSupport.nameOf(resolveAtCaret("$head { X [Y [Z &<caret>Arg]] }")!!))
    }

    /**
     * Use case: a field that the class does not declare, and a field of another class.
     * Expected: no target for both; the list refers to its own class only.
     */
    fun testUnresolved() {
        assertNull(resolveAtCaret("$head { X &<caret>missing }"))
        assertNull(
            resolveAtCaret("A ::= CLASS { &one INTEGER } B ::= CLASS { &two INTEGER } WITH SYNTAX { T &<caret>one }"),
        )
    }

    /**
     * Use case: two classes declare a field of the same name.
     * Expected: every reference resolves inside its own class.
     */
    fun testSameNameInTwoClasses() {
        myFixture.configureByText(
            "test.asn",
            module("A ::= CLASS { &x INTEGER } WITH SYNTAX { X &x } B ::= CLASS { &x BOOLEAN } WITH SYNTAX { X &<caret>x }"),
        )
        val target = myFixture.getReferenceAtCaretPositionWithAssertion().resolve()!!
        assertEquals("B", AsnClassSupport.ownerClassOf(target)?.node?.findChildByType(AsnTypes.UPPER_REFERENCE)?.text)
    }

    /**
     * Use case: the reference of a field is asked for its completion variants.
     * Expected: none, the completion contributor offers the fields (with their ampersand handling), see `AsnClassCompletionTest`.
     */
    fun testNoVariantsOfTheReference() {
        myFixture.configureByText("test.asn", module("$head { CODE &<caret>code }"))
        assertEquals(0, myFixture.getReferenceAtCaretPositionWithAssertion().variants.size)
    }

    /**
     * Use case: the field is renamed at its declaration.
     * Expected: the declaration and every use in the `WITH SYNTAX` list change, the ampersands stay.
     */
    fun testRenameFieldChangesReferences() {
        myFixture.configureByText("test.asn", module("OP ::= CLASS { &co<caret>de INTEGER } WITH SYNTAX { CODE &code [AGAIN &code] }"))
        myFixture.renameElementAtCaret("number")
        assertEquals(
            module("OP ::= CLASS { &number INTEGER } WITH SYNTAX { CODE &number [AGAIN &number] }"),
            myFixture.file.text,
        )
    }

    /**
     * Use case: the field is renamed from a use in the `WITH SYNTAX` list, a type field in a group.
     * Expected: the declaration and all uses change.
     */
    fun testRenameFromReference() {
        myFixture.configureByText("test.asn", module("OP ::= CLASS { &Arg } WITH SYNTAX { ARG [&<caret>Arg] }"))
        myFixture.renameElementAtCaret("Argument")
        assertEquals(module("OP ::= CLASS { &Argument } WITH SYNTAX { ARG [&Argument] }"), myFixture.file.text)
    }

    /**
     * Use case: a field of another class has the same name as the renamed one.
     * Expected: only the class of the renamed field changes.
     */
    fun testRenameLeavesOtherClassAlone() {
        myFixture.configureByText(
            "test.asn",
            module("A ::= CLASS { &x<caret> INTEGER } WITH SYNTAX { X &x } B ::= CLASS { &x INTEGER } WITH SYNTAX { X &x }"),
        )
        myFixture.renameElementAtCaret("y")
        assertEquals(
            module("A ::= CLASS { &y INTEGER } WITH SYNTAX { X &y } B ::= CLASS { &x INTEGER } WITH SYNTAX { X &x }"),
            myFixture.file.text,
        )
    }
}
