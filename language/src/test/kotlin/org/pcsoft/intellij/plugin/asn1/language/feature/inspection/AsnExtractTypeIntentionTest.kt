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

package org.pcsoft.intellij.plugin.asn1.language.feature.inspection

import com.intellij.codeInsight.template.impl.TemplateManagerImpl
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiWhiteSpace
import com.intellij.refactoring.rename.inplace.InplaceRefactoring
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Tests for [AsnExtractTypeIntention] and [AsnExtractTypeSupport]: the type of a value assignment or of a type
 * assignment is moved into a type assignment of its own, with everything that belongs to it, the caret stands in the
 * new name with the in place rename started. The intention is called directly, so every case is checked on its own;
 * [testIntentionIsRegistered] covers the registration in the descriptor through the intention list of the platform.
 */
class AsnExtractTypeIntentionTest : BasePlatformTestCase() {
    /**
     * Lets the in place rename stay open, as in the editor; without it the test mode finishes every template at once.
     */
    override fun setUp() {
        super.setUp()
        TemplateManagerImpl.setTemplateTesting(testRootDisposable)
    }

    private val extract = AsnBundle.message("intention.type.extract")

    private fun module(body: String) = "M DEFINITIONS ::= BEGIN $body END"

    private fun configure(text: String) {
        myFixture.configureByText("test.asn", text)
    }

    /**
     * The leaf at the caret, the one in front of it if the caret stands between a word and a blank.
     */
    private fun elementAtCaret(): PsiElement? {
        val offset = myFixture.caretOffset
        val at = myFixture.file.findElementAt(offset)
        return if (at is PsiWhiteSpace && offset > 0) myFixture.file.findElementAt(offset - 1) else at
    }

    private fun isOffered(text: String): Boolean {
        configure(text)
        val element = elementAtCaret() ?: return false
        return AsnExtractTypeIntention().isAvailable(project, myFixture.editor, element)
    }

    /**
     * Ends the in place rename the extraction started, the way Enter does, lets the events it queues run (the rename
     * is cleaned up asynchronously, and the next extraction must not meet its remains), and checks that nothing of it
     * stays open.
     */
    private fun finishRename() {
        val editor = myFixture.editor
        val state = TemplateManagerImpl.getTemplateState(editor)
        val diagnosis = "template=${state != null} renamer=${InplaceRefactoring.getActiveInplaceRenamer(editor)} " +
            "caret=${editor.caretModel.offset} text=${myFixture.file.text}"
        state?.gotoEnd(false)
        PlatformTestUtil.waitWithEventsDispatching(
            "The in place rename is still running: $diagnosis",
            { InplaceRefactoring.getActiveInplaceRenamer(editor) == null },
            5,
        )
        assertNull(InplaceRefactoring.getActiveInplaceRenamer(editor))
        // The daemon runs all the time in the editor; without it the next in place rename of the test does not start.
        myFixture.doHighlighting()
    }

    /**
     * Runs the intention at the caret of the current file, which has to offer it; the in place rename that it starts is
     * finished unless [finish] is `false`.
     */
    private fun applyAtCaret(finish: Boolean = true) {
        val element = elementAtCaret()
        assertNotNull("No element at the caret", element)
        val intention = AsnExtractTypeIntention()
        assertTrue("Not offered in: " + myFixture.file.text, intention.isAvailable(project, myFixture.editor, element!!))
        intention.invoke(project, myFixture.editor, element)
        if (finish) finishRename()
    }

    private fun apply(text: String, finish: Boolean = true) {
        configure(text)
        applyAtCaret(finish)
    }

    /**
     * The text of the file with every run of whitespace reduced to one blank, so the layout the formatter chose does
     * not matter.
     */
    private fun normalized(): String = myFixture.file.text.replace(Regex("\\s+"), " ")

    private fun errors() = myFixture.doHighlighting().filter { it.severity == HighlightSeverity.ERROR }

    /**
     * Use case: the intention is looked up through the intention list of the platform, at the type of a value
     * assignment, at the type of a type assignment, and at a structure written out in a value assignment.
     * Expected: it is listed, with its text, at the first two and executes; at the structure it is not listed.
     */
    fun testIntentionIsRegistered() {
        // The lists first: executing an intention starts an in place rename, which the list of the next text would meet.
        configure(module("T ::= <caret>INTEGER"))
        assertContainsElements(myFixture.availableIntentions.map { it.text }, extract)

        configure(module("x <caret>SEQUENCE { a INTEGER } ::= { a 1 }"))
        assertDoesntContain(myFixture.availableIntentions.map { it.text }, extract)

        configure(module("x <caret>INTEGER ::= 5"))
        assertContainsElements(myFixture.availableIntentions.map { it.text }, extract)
        myFixture.launchAction(myFixture.findSingleIntention(extract))
        assertEquals(module("X ::= INTEGER x X ::= 5"), normalized())
        finishRename()
    }

    /**
     * Use case: the type of a value assignment is extracted, for every kind of type: a builtin type, with constraint,
     * with tags, `ENUMERATED`, `BIT STRING`, `SEQUENCE OF`, `SET OF`, `OBJECT IDENTIFIER` and the reference to another
     * type assignment; the caret stands in the first word of the type.
     * Expected: the whole type, with tags and constraints, is the new type assignment `X`, the value assignment is
     * typed with `X`, and nothing else of the text changes.
     */
    fun testEveryKindOfTypeIsExtracted() {
        val cases = listOf(
            Triple("", "INTEGER", "5"),
            Triple("", "INTEGER (1..9)", "5"),
            Triple("", "[APPLICATION 1] IMPLICIT INTEGER", "5"),
            Triple("", "ENUMERATED { a, b }", "a"),
            Triple("", "BIT STRING { f(0) }", "{ f }"),
            Triple("", "SEQUENCE OF INTEGER", "{ 1, 2 }"),
            Triple("", "SET OF UTF8String", "{ \"a\" }"),
            Triple("", "OBJECT IDENTIFIER", "{ 1 2 3 }"),
            Triple("Other ::= INTEGER ", "Other", "5"),
        )
        for ((declaration, type, value) in cases) {
            apply(module(declaration + "x <caret>$type ::= $value"))
            assertEquals(type, module(declaration + "X ::= $type x X ::= $value"), normalized())
        }
    }

    /**
     * Use case: the caret stands anywhere in the type of the value assignment, also in a nested type or between two
     * of its words.
     * Expected: the intention is offered and always extracts the whole type, not the nested part.
     */
    fun testCaretAnywhereInTheType() {
        apply(module("x INTEGER (1<caret>..9) ::= 5"))
        assertEquals(module("X ::= INTEGER (1..9) x X ::= 5"), normalized())
        apply(module("x SEQUENCE OF INT<caret>EGER ::= { 1 }"))
        assertEquals(module("X ::= SEQUENCE OF INTEGER x X ::= { 1 }"), normalized())
        apply(module("x BIT<caret> STRING ::= '1'B"))
        assertEquals(module("X ::= BIT STRING x X ::= '1'B"), normalized())
    }

    /**
     * Use case: the type of a type assignment is extracted, for every kind of type, also for a structure written out
     * (a type assignment gets no warning for it), with tags and constraints, and for a plain reference to another
     * type; the caret stands in the first word of the type.
     * Expected: the whole type is moved into a new type assignment in front of the type assignment, named with the
     * suffix `Type`, and the type assignment now names the new one.
     */
    fun testTypeAssignmentIsExtracted() {
        val cases = listOf(
            "" to "INTEGER",
            "" to "INTEGER (1..9)",
            "" to "[APPLICATION 1] IMPLICIT INTEGER",
            "" to "SEQUENCE { a INTEGER, b BOOLEAN }",
            "" to "SET { a INTEGER }",
            "" to "CHOICE { a INTEGER, b BOOLEAN }",
            "" to "ENUMERATED { a, b }",
            "" to "SEQUENCE OF INTEGER",
            "Other ::= INTEGER " to "Other",
        )
        for ((declaration, type) in cases) {
            apply(module(declaration + "T ::= <caret>$type"))
            assertEquals(type, module(declaration + "TType ::= $type T ::= TType"), normalized())
        }
    }

    /**
     * Use case: the caret stands inside of the type of a type assignment, in a component and between two words.
     * Expected: the whole type of the type assignment is extracted, not the nested part.
     */
    fun testCaretAnywhereInTheTypeOfATypeAssignment() {
        apply(module("T ::= SEQUENCE { a INT<caret>EGER }"))
        assertEquals(module("TType ::= SEQUENCE { a INTEGER } T ::= TType"), normalized())
        apply(module("T ::= BIT<caret> STRING"))
        assertEquals(module("TType ::= BIT STRING T ::= TType"), normalized())
    }

    /**
     * Use case: the type of a type assignment is extracted, and the new type is extracted again, in the same editor,
     * and once more from a text that already has such a chain.
     * Expected: every step moves the whole type one level down with a name that is free: `TType`, then `TTypeType`,
     * and the references in between stay in place.
     */
    fun testTypeAssignmentIsExtractedRecursively() {
        apply(module("T ::= <caret>SEQUENCE { a INTEGER }"))
        assertEquals(module("TType ::= SEQUENCE { a INTEGER } T ::= TType"), normalized())
        myFixture.editor.caretModel.moveToOffset(myFixture.file.text.indexOf("SEQUENCE"))
        applyAtCaret()
        assertEquals(module("TTypeType ::= SEQUENCE { a INTEGER } TType ::= TTypeType T ::= TType"), normalized())
        apply(module("A ::= INTEGER AType ::= A B ::= <caret>AType"))
        assertEquals(module("A ::= INTEGER AType ::= A BType ::= AType B ::= BType"), normalized())
        assertTrue(errors().isEmpty())
    }

    /**
     * Use case: the type assignment is extracted and values are typed with it, one of them violating the constraint.
     * Expected: the values are still checked through the chain of the new type; a conforming value gives no error, the
     * violating one is reported as before.
     */
    fun testValuesAreStillCheckedThroughTheExtractedTypeAssignment() {
        apply(module("T ::= <caret>INTEGER (1..9) x T ::= 5"))
        assertTrue(errors().isEmpty())
        apply(module("T ::= <caret>INTEGER (1..9) x T ::= 50"))
        assertFalse(errors().isEmpty())
    }

    /**
     * Use case: the caret stands where there is no type of an assignment: in the value, in the name of a value or type
     * assignment, in the module header, and in an empty file.
     * Expected: the intention is not offered.
     */
    fun testNotOfferedOutsideOfTheTypeOfAnAssignment() {
        val texts = listOf(
            module("x INTEGER ::= <caret>5"),
            module("<caret>x INTEGER ::= 5"),
            module("<caret>T ::= INTEGER"),
            "M <caret>DEFINITIONS ::= BEGIN x INTEGER ::= 5 END",
            "<caret>",
        )
        for (text in texts) {
            assertFalse(text, isOffered(text))
        }
    }

    /**
     * Use case: a structure (`SEQUENCE`, `SET`, `CHOICE`) is written out as the type of a value assignment, the caret
     * stands on its keyword and inside of its components.
     * Expected: the intention is not offered; the weak warning of the annotator offers the same action instead.
     */
    fun testNotOfferedAtAStructureWrittenOut() {
        val texts = listOf(
            module("x <caret>SEQUENCE { a INTEGER } ::= { a 1 }"),
            module("x SEQUENCE { a INT<caret>EGER } ::= { a 1 }"),
            module("x <caret>SET { a INTEGER } ::= { a 1 }"),
            module("x [0] <caret>CHOICE { a INTEGER } ::= a: 1"),
        )
        for (text in texts) {
            assertFalse(text, isOffered(text))
        }
    }

    /**
     * Use case: the type of an assignment is missing or the assignment is incomplete.
     * Expected: nothing is offered and nothing is thrown.
     */
    fun testIncompleteInputOffersNothing() {
        val texts = listOf(
            module("x <caret>::= 5"),
            module("x <caret>"),
            module("x INTEGER <caret>::="),
            module("T ::= <caret>"),
            module("T <caret>::="),
            "M DEFINITIONS ::= BEGIN x <caret>SEQUENCE {",
            "-- <caret>",
        )
        for (text in texts) {
            assertFalse(text, isOffered(text))
        }
    }

    /**
     * Use case: the proposed name of the new type is taken or reserved: a type of that name exists, one of the name
     * with `Type` as well, the name is a word of a builtin type.
     * Expected: `Type` is appended, then a number; a type in another module does not count.
     */
    fun testProposedNameIsFree() {
        apply(module("Limit ::= BOOLEAN limit <caret>INTEGER ::= 5"))
        assertEquals(module("Limit ::= BOOLEAN LimitType ::= INTEGER limit LimitType ::= 5"), normalized())
        apply(module("Limit ::= BOOLEAN LimitType ::= BOOLEAN limit <caret>INTEGER ::= 5"))
        assertEquals(
            module("Limit ::= BOOLEAN LimitType ::= BOOLEAN LimitType2 ::= INTEGER limit LimitType2 ::= 5"),
            normalized(),
        )
        apply(module("bOOLEAN <caret>INTEGER ::= 5"))
        assertEquals(module("BOOLEANType ::= INTEGER bOOLEAN BOOLEANType ::= 5"), normalized())
        apply(module("T ::= <caret>INTEGER TType ::= BOOLEAN"))
        assertEquals(module("TType2 ::= INTEGER T ::= TType2 TType ::= BOOLEAN"), normalized())
        apply(
            "M1 DEFINITIONS ::= BEGIN Limit ::= BOOLEAN END M2 DEFINITIONS ::= BEGIN limit <caret>INTEGER ::= 5 END",
        )
        assertEquals(
            "M1 DEFINITIONS ::= BEGIN Limit ::= BOOLEAN END M2 DEFINITIONS ::= BEGIN Limit ::= INTEGER limit Limit ::= 5 END",
            normalized(),
        )
    }

    /**
     * Use case: a value assignment on its own lines, indented, with a comment in front of it.
     * Expected: the new type assignment stands directly in front of the value assignment, after the comment, in the
     * same module, and the value assignment keeps its line.
     */
    fun testNewTypeAssignmentStandsInFrontOfTheValueAssignment() {
        apply("M DEFINITIONS ::= BEGIN\n    -- limit\n    limit <caret>INTEGER (1..9) ::= 5\nEND\n")
        val text = myFixture.file.text
        assertTrue(text, text.indexOf("-- limit") < text.indexOf("Limit ::= INTEGER (1..9)"))
        assertTrue(text, text.indexOf("Limit ::= INTEGER (1..9)") < text.indexOf("limit Limit ::= 5"))
        assertTrue(text, text.contains("\n    limit Limit ::= 5\n"))
    }

    /**
     * Use case: the type is extracted with the intention, from a value assignment and from a type assignment.
     * Expected: the in place rename is running, the caret stands in the name of the new type assignment, and typing a
     * new name renames the type assignment and its reference.
     */
    fun testNameCanBeTypedRightAway() {
        apply(module("limit <caret>INTEGER (1..9) ::= 5"), finish = false)
        val editor = myFixture.editor
        assertNotNull("The in place rename has to be running", TemplateManagerImpl.getTemplateState(editor))
        val atCaret = myFixture.file.findElementAt(editor.caretModel.offset)
        assertEquals(AsnTypes.UPPER_REFERENCE, atCaret?.node?.elementType)
        assertEquals(AsnTypes.TYPE_ASSIGNMENT, atCaret?.parent?.node?.elementType)
        myFixture.type("Bound")
        finishRename()
        assertEquals(module("Bound ::= INTEGER (1..9) limit Bound ::= 5"), normalized())

        apply(module("T ::= <caret>INTEGER (1..9)"), finish = false)
        assertNotNull("The in place rename has to be running", TemplateManagerImpl.getTemplateState(myFixture.editor))
        myFixture.type("Base")
        finishRename()
        assertEquals(module("Base ::= INTEGER (1..9) T ::= Base"), normalized())
    }

    /**
     * Use case: the extracted type of a value assignment with a value that is checked against the type.
     * Expected: the value is still checked through the new type assignment: a conforming value gives no error, a
     * violating one is reported as before.
     */
    fun testValueIsStillCheckedThroughTheNewType() {
        apply(module("limit <caret>INTEGER (1..9) ::= 5"))
        assertTrue(errors().isEmpty())
        apply(module("limit <caret>INTEGER (1..9) ::= 50"))
        assertFalse(errors().isEmpty())
    }
}
