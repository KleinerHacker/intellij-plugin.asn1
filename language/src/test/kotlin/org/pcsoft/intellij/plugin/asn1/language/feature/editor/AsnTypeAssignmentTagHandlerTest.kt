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

package org.pcsoft.intellij.plugin.asn1.language.feature.editor

import com.intellij.codeInsight.hints.declarative.PsiPointerInlayActionPayload
import com.intellij.codeInsight.intention.PsiElementBaseIntentionAction
import com.intellij.psi.PsiElement
import com.intellij.psi.SmartPointerManager
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.ui.awt.RelativePoint
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnTagDefaultAnalysis
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnTagDefaultChangeDialog
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnTagDefaultChoice
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTagSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes
import java.awt.Point

/**
 * Tests for the clicks on the tag mode hints in type assignments (`Name ::= [0] Type`): the hint of a tag offers the
 * opposite mode, and a change of the tag default of the module rewrites the tags of type assignments like the ones of
 * value assignments, with every answer of the dialog.
 */
class AsnTypeAssignmentTagHandlerTest : BasePlatformTestCase() {
    private var pick: (List<PsiElementBaseIntentionAction>) -> PsiElementBaseIntentionAction? = { null }

    private var offered: List<String>? = null

    private var answer: AsnTagDefaultChoice = AsnTagDefaultChoice.CANCEL

    private var asked: AsnTagDefaultAnalysis? = null

    override fun setUp() {
        super.setUp()
        AsnTagModeInlayActionHandler.chooseInTests(testRootDisposable) { actions ->
            offered = actions.map { it.text }
            pick(actions)
        }
        AsnTagDefaultChangeDialog.answerInTests(testRootDisposable) { analysis ->
            asked = analysis
            answer
        }
    }

    private fun clickAt(element: PsiElement) {
        AsnTagModeInlayActionHandler.click(
            myFixture.editor,
            PsiPointerInlayActionPayload(SmartPointerManager.createPointer(element)),
            RelativePoint(myFixture.editor.contentComponent, Point(0, 0)),
        )
    }

    private fun closingOfFirstTag(): PsiElement {
        val tag = checkNotNull(PsiTreeUtil.collectElements(myFixture.file) { it.node?.elementType == AsnTypes.TAG }.firstOrNull())
        return checkNotNull(tag.node?.findChildByType(AsnTypes.RBRACKET)?.psi)
    }

    private fun definitions(): PsiElement {
        val module = checkNotNull(AsnTagSupport.moduleOf(checkNotNull(myFixture.file.findElementAt(0))))
        return checkNotNull(AsnTagSupport.tagDefaultAnchorOf(module))
    }

    /**
     * Use case: the user clicks the mode hint of the tag of a type assignment, in every tag default, and picks the
     * offered intention or closes the popup.
     * Expected: the opposite of the implied mode is offered and written when chosen, nothing changes otherwise; the
     * result equals the one for the same tag in a value assignment.
     */
    fun testTagHintOfTypeAssignmentActsLikeValueAssignment() {
        val defaults = mapOf("" to "IMPLICIT", "EXPLICIT TAGS " to "IMPLICIT", "IMPLICIT TAGS " to "EXPLICIT", "AUTOMATIC TAGS " to "EXPLICIT")
        for ((header, opposite) in defaults) {
            for (choose in listOf(true, false)) {
                val text = "M DEFINITIONS $header::= BEGIN\n    T ::= [0] INTEGER\nEND\n"
                myFixture.configureByText(AsnFileType, text)
                offered = null
                pick = { actions -> if (choose) actions.first() else null }
                clickAt(closingOfFirstTag())
                val case = "$header | choose=$choose"
                assertEquals(case, listOf(AsnBundle.message("intention.tag.toggle-mode", opposite)), offered)
                val expected = if (choose) text.replaceFirst("[0]", "[0] $opposite") else text
                assertEquals(case, expected, myFixture.editor.document.text)
            }
        }
    }

    /**
     * Use case: the tag default of a module is changed to `IMPLICIT TAGS`, the module has tags in type assignments, in a
     * value assignment and behind a reference, and every answer of the dialog is tried.
     * Expected: the tags of the type assignments are rewritten like the ones of the value assignment: the meaning is
     * kept by writing `EXPLICIT`, redundant `IMPLICIT` is removed on request, only the default changes, or nothing.
     */
    fun testDefaultChangeRewritesTagsOfTypeAssignments() {
        val body = "    T ::= [0] INTEGER\n    U ::= [1] IMPLICIT T\n    x [2] INTEGER ::= 1\nEND\n"
        val original = "M DEFINITIONS ::= BEGIN\n$body"
        val kept = "    T ::= [0] EXPLICIT INTEGER\n    U ::= [1] IMPLICIT T\n    x [2] EXPLICIT INTEGER ::= 1\nEND\n"
        val keptClean = "    T ::= [0] EXPLICIT INTEGER\n    U ::= [1] T\n    x [2] EXPLICIT INTEGER ::= 1\nEND\n"
        val expected = mapOf(
            AsnTagDefaultChoice.KEEP_MEANING to "M DEFINITIONS IMPLICIT TAGS ::= BEGIN\n$kept",
            AsnTagDefaultChoice.KEEP_MEANING_AND_REMOVE_REDUNDANT to "M DEFINITIONS IMPLICIT TAGS ::= BEGIN\n$keptClean",
            AsnTagDefaultChoice.DEFAULT_ONLY to "M DEFINITIONS IMPLICIT TAGS ::= BEGIN\n$body",
            AsnTagDefaultChoice.CANCEL to original,
        )
        for (choice in AsnTagDefaultChoice.entries) {
            myFixture.configureByText(AsnFileType, original)
            asked = null
            answer = choice
            pick = { actions -> actions[1] }
            clickAt(definitions())
            assertNotNull(choice.toString(), asked)
            assertEquals(choice.toString(), expected.getValue(choice), myFixture.editor.document.text)
        }
    }
}
