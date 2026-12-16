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
import com.intellij.testFramework.fixtures.BasePlatformTestCase

/**
 * Tests for the replacement of the same type by the new one when a type is extracted, with the answer of the
 * [AsnExtractTypeDialog] given by the hook of the tests: the extraction from a value assignment and from a type
 * assignment, every choice of the dialog, through the intention and through the quickfix, and the cancelling.
 */
class AsnExtractTypeReplaceTest : BasePlatformTestCase() {
    /**
     * Lets the in place rename stay open, as in the editor; without it the test mode finishes every template at once.
     */
    override fun setUp() {
        super.setUp()
        TemplateManagerImpl.setTemplateTesting(testRootDisposable)
    }

    private fun module(body: String) = "M DEFINITIONS ::= BEGIN $body END"

    private fun normalized(): String = myFixture.file.text.replace(Regex("\\s+"), " ")

    private fun errors() = myFixture.doHighlighting().filter { it.severity == HighlightSeverity.ERROR }

    /** The numbers of places the dialog was asked about, in the order of the questions. */
    private val asked = mutableListOf<Pair<Int, Int>>()

    private fun answer(choice: AsnExtractTypeChoice?) {
        asked.clear()
        AsnExtractTypeDialog.answerInTests(testRootDisposable) { identical, complete ->
            asked += identical to complete
            choice
        }
    }

    private fun elementAtCaret(): PsiElement {
        val offset = myFixture.caretOffset
        val at = myFixture.file.findElementAt(offset)
        val element = if (at is PsiWhiteSpace && offset > 0) myFixture.file.findElementAt(offset - 1) else at
        return element!!
    }

    /**
     * Extracts the type at the caret of [text] with the answer [choice] of the dialog, through the intention or, if
     * [viaFix], through the quickfix, and ends the in place rename.
     */
    private fun extract(text: String, choice: AsnExtractTypeChoice?, viaFix: Boolean) {
        myFixture.configureByText("test.asn", text)
        answer(choice)
        val element = elementAtCaret()
        if (viaFix) {
            val assignment = AsnExtractTypeSupport.assignmentAt(element)!!
            AsnExtractTypeFix(assignment).invoke(project, myFixture.editor, myFixture.file)
        } else {
            val intention = AsnExtractTypeIntention()
            assertTrue(intention.isAvailable(project, myFixture.editor, element))
            intention.invoke(project, myFixture.editor, element)
        }
        TemplateManagerImpl.getTemplateState(myFixture.editor)?.gotoEnd(false)
        assertNull(InplaceRefactoring.getActiveInplaceRenamer(myFixture.editor))
    }

    private val none = AsnExtractTypeChoice(replaceIdentical = false, replaceComplete = false)
    private val identicalOnly = AsnExtractTypeChoice(replaceIdentical = true, replaceComplete = false)
    private val completeOnly = AsnExtractTypeChoice(replaceIdentical = false, replaceComplete = true)
    private val both = AsnExtractTypeChoice(replaceIdentical = true, replaceComplete = true)

    private val valueSource =
        "x <caret>INTEGER ::= 1 y INTEGER ::= 2 z INTEGER (1..9) ::= 3 w [0] INTEGER ::= 4"

    /**
     * Use case: a value assignment's type `INTEGER` is extracted; the module writes `INTEGER` once more, with a
     * constraint and with a tag; every choice of the dialog, through the intention and through the quickfix.
     * Expected: the dialog is asked once with the numbers 1 and 2; exactly the chosen places are replaced, the
     * constraint and the tag around the complete type stay; the replaced text has no error.
     */
    fun testValueAssignmentEveryChoice() {
        val expected = mapOf(
            none to "X ::= INTEGER x X ::= 1 y INTEGER ::= 2 z INTEGER (1..9) ::= 3 w [0] INTEGER ::= 4",
            identicalOnly to "X ::= INTEGER x X ::= 1 y X ::= 2 z INTEGER (1..9) ::= 3 w [0] INTEGER ::= 4",
            completeOnly to "X ::= INTEGER x X ::= 1 y INTEGER ::= 2 z X (1..9) ::= 3 w [0] X ::= 4",
            both to "X ::= INTEGER x X ::= 1 y X ::= 2 z X (1..9) ::= 3 w [0] X ::= 4",
        )
        for (viaFix in listOf(false, true)) {
            for ((choice, text) in expected) {
                extract(module(valueSource), choice, viaFix)
                assertEquals("$choice fix=$viaFix", module(text), normalized())
                assertEquals(listOf(1 to 2), asked)
                assertTrue("$choice fix=$viaFix", errors().isEmpty())
            }
        }
    }

    /**
     * Use case: the type of a type assignment is extracted (`Person ::= INTEGER`); the module writes `INTEGER` in a
     * value assignment, as a list element and as the type of another type assignment with a constraint.
     * Expected: the type assignment names the new type in every case; the chosen places are replaced as well, the
     * constraint stays behind the new name.
     */
    fun testTypeAssignmentEveryChoice() {
        val source = "Person ::= <caret>INTEGER a INTEGER ::= 1 b SEQUENCE OF INTEGER ::= { 1 } Small ::= INTEGER (1..9)"
        val expected = mapOf(
            none to "PersonType ::= INTEGER Person ::= PersonType a INTEGER ::= 1 " +
                "b SEQUENCE OF INTEGER ::= { 1 } Small ::= INTEGER (1..9)",
            identicalOnly to "PersonType ::= INTEGER Person ::= PersonType a PersonType ::= 1 " +
                "b SEQUENCE OF PersonType ::= { 1 } Small ::= INTEGER (1..9)",
            completeOnly to "PersonType ::= INTEGER Person ::= PersonType a INTEGER ::= 1 " +
                "b SEQUENCE OF INTEGER ::= { 1 } Small ::= PersonType (1..9)",
            both to "PersonType ::= INTEGER Person ::= PersonType a PersonType ::= 1 " +
                "b SEQUENCE OF PersonType ::= { 1 } Small ::= PersonType (1..9)",
        )
        for (viaFix in listOf(false, true)) {
            for ((choice, text) in expected) {
                extract(module(source), choice, viaFix)
                assertEquals("$choice fix=$viaFix", module(text), normalized())
                assertEquals(listOf(2 to 1), asked)
                assertTrue("$choice fix=$viaFix", errors().isEmpty())
            }
        }
    }

    /**
     * Use case: a structure written out in a value assignment is extracted through the quickfix of the warning; the
     * module writes the same structure as a component and in another value assignment, and one that differs.
     * Expected: the dialog is asked with the number 2 and 0; the identical structures are replaced by the new name,
     * the different one stays.
     */
    fun testStructureIsReplacedWhereItIsTheSame() {
        extract(
            module(
                "p <caret>SEQUENCE { a INTEGER, b UTF8String } ::= { a 1, b \"x\" } " +
                    "O ::= SEQUENCE { c SEQUENCE { a INTEGER, b UTF8String } } " +
                    "q SEQUENCE { a INTEGER, b UTF8String } ::= { a 2, b \"y\" } " +
                    "r SEQUENCE { a INTEGER, d UTF8String } ::= { a 3, d \"z\" }",
            ),
            identicalOnly,
            viaFix = true,
        )
        assertEquals(
            module(
                "P ::= SEQUENCE { a INTEGER, b UTF8String } p P ::= { a 1, b \"x\" } " +
                    "O ::= SEQUENCE { c P } q P ::= { a 2, b \"y\" } " +
                    "r SEQUENCE { a INTEGER, d UTF8String } ::= { a 3, d \"z\" }",
            ),
            normalized(),
        )
        assertEquals(listOf(2 to 0), asked)
    }

    /**
     * Use case: the dialog is cancelled, through the intention and through the quickfix.
     * Expected: the text does not change at all, and no in place rename is started.
     */
    fun testCancelChangesNothing() {
        for (viaFix in listOf(false, true)) {
            val text = module(valueSource)
            extract(text, null, viaFix)
            assertEquals(module(valueSource.replace("<caret>", "")), myFixture.file.text)
            assertNull(TemplateManagerImpl.getTemplateState(myFixture.editor))
            assertEquals(listOf(1 to 2), asked)
        }
    }

    /**
     * Use case: the extracted type is written nowhere else in the module.
     * Expected: the dialog is not asked and the type is extracted at once.
     */
    fun testNoQuestionWithoutPlaces() {
        extract(module("x <caret>INTEGER ::= 1 y BOOLEAN ::= TRUE"), null, viaFix = false)
        assertEquals(module("X ::= INTEGER x X ::= 1 y BOOLEAN ::= TRUE"), normalized())
        assertTrue(asked.isEmpty())
    }

    /**
     * Use case: another module of the file writes the same type.
     * Expected: it is neither counted nor replaced, only the module of the extracted type is searched.
     */
    fun testOtherModuleIsNotTouched() {
        extract(
            "M1 DEFINITIONS ::= BEGIN x <caret>INTEGER ::= 1 y INTEGER ::= 2 END " +
                "M2 DEFINITIONS ::= BEGIN z INTEGER ::= 3 END",
            both,
            viaFix = false,
        )
        assertEquals(
            "M1 DEFINITIONS ::= BEGIN X ::= INTEGER x X ::= 1 y X ::= 2 END " +
                "M2 DEFINITIONS ::= BEGIN z INTEGER ::= 3 END",
            normalized(),
        )
        assertEquals(listOf(1 to 0), asked)
    }

    /**
     * Use case: a place in front of the extracted assignment and one behind it are replaced in one go.
     * Expected: both are replaced and the new type assignment stands directly in front of the extracted assignment,
     * not in front of the earlier place.
     */
    fun testPlacesBeforeAndBehindAreReplaced() {
        extract(
            module("a INTEGER ::= 1 b <caret>INTEGER ::= 2 c INTEGER ::= 3"),
            identicalOnly,
            viaFix = false,
        )
        assertEquals(module("a B ::= 1 B ::= INTEGER b B ::= 2 c B ::= 3"), normalized())
    }
}
