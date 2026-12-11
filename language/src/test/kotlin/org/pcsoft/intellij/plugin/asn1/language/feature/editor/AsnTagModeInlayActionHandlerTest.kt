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

import com.intellij.codeInsight.hints.declarative.InlayActionPayload
import com.intellij.codeInsight.hints.declarative.PsiPointerInlayActionPayload
import com.intellij.codeInsight.hints.declarative.StringInlayActionPayload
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
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnToggleTagModeIntention
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTagSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes
import java.awt.Point

/**
 * Tests for [AsnTagModeInlayActionHandler]: a click on the hint of a tag or of a module header offers the available
 * intentions and runs the chosen one. Every tag default crossed with every kind of tag and every popup choice, and
 * every entry of the module popup crossed with every answer of the tag default dialog. The popup is answered by
 * [AsnTagModeInlayActionHandler.chooseInTests], the dialog by [AsnTagDefaultChangeDialog.answerInTests].
 */
class AsnTagModeInlayActionHandlerTest : BasePlatformTestCase() {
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

    private fun reset() {
        offered = null
        asked = null
    }

    private fun clickAt(element: PsiElement) {
        click(PsiPointerInlayActionPayload(SmartPointerManager.createPointer(element)))
    }

    private fun click(payload: InlayActionPayload) {
        AsnTagModeInlayActionHandler.click(myFixture.editor, payload, RelativePoint(myFixture.editor.contentComponent, Point(0, 0)))
    }

    private fun firstTag(): PsiElement =
        checkNotNull(PsiTreeUtil.collectElements(myFixture.file) { it.node?.elementType == AsnTypes.TAG }.firstOrNull())

    private fun closingOfFirstTag(): PsiElement =
        checkNotNull(firstTag().node?.findChildByType(AsnTypes.RBRACKET)?.psi)

    private fun definitions(): PsiElement {
        val module = checkNotNull(AsnTagSupport.moduleOf(checkNotNull(myFixture.file.findElementAt(0))))
        return checkNotNull(AsnTagSupport.tagDefaultAnchorOf(module))
    }

    /**
     * Use case: the user clicks the mode hint behind the `]` of the first tag, for every tag default, every kind of
     * tag (plain, in front of an untagged `CHOICE`, the outer one of two tags) and both popup choices (the offered
     * intention, closing the popup).
     * Expected: the opposite of the implied mode is offered and written when chosen; nothing changes when the popup is
     * closed. In front of an untagged `CHOICE` the implied mode is `EXPLICIT` and `IMPLICIT` is forbidden, so no popup
     * opens and nothing changes.
     */
    fun testTagHintCrossedWithTagDefaultsKindsAndChoices() {
        val defaults = mapOf("" to "IMPLICIT", "EXPLICIT TAGS " to "IMPLICIT", "IMPLICIT TAGS " to "EXPLICIT", "AUTOMATIC TAGS " to "EXPLICIT")
        val kinds = listOf("x [0] INTEGER ::= 1", "x [0] CHOICE { a INTEGER } ::= a: 1", "x [0] [1] INTEGER ::= 1")
        for ((header, opposite) in defaults) {
            for (kind in kinds) {
                for (choose in listOf(true, false)) {
                    val text = "M DEFINITIONS $header::= BEGIN\n    $kind\nEND\n"
                    myFixture.configureByText(AsnFileType, text)
                    reset()
                    pick = { actions -> if (choose) actions.first() else null }
                    clickAt(closingOfFirstTag())
                    val case = "$header| $kind | choose=$choose"
                    if (kind.contains("CHOICE")) {
                        assertNull(case, offered)
                        assertEquals(case, text, myFixture.editor.document.text)
                    } else {
                        assertEquals(case, listOf(AsnBundle.message("intention.tag.toggle-mode", opposite)), offered)
                        val expected = if (choose) text.replaceFirst("[0]", "[0] $opposite") else text
                        assertEquals(case, expected, myFixture.editor.document.text)
                    }
                    assertNull(case, asked)
                }
            }
        }
    }

    /**
     * Use case: the user clicks the `EXPLICIT TAGS` hint of a module header without tag default, picks each offered
     * tag default and answers the dialog about the meaning of the tags in every way, or closes the popup.
     * Expected: `EXPLICIT`, `IMPLICIT` and `AUTOMATIC TAGS` are offered. `EXPLICIT TAGS` changes no meaning and is set
     * without asking. `IMPLICIT` and `AUTOMATIC TAGS` ask; the answer decides whether the meaning is kept, redundant
     * modes are removed, only the default changes, or nothing happens. Closing the popup changes nothing.
     */
    fun testModuleHintCrossedWithEntriesAndDialogAnswers() {
        val body = "    a [0] INTEGER ::= 1\n    b [1] IMPLICIT INTEGER ::= 2\n    f SEQUENCE { g INTEGER } ::= { g 3 }\nEND\n"
        val original = "M DEFINITIONS ::= BEGIN\n$body"
        val kept = "    a [0] EXPLICIT INTEGER ::= 1\n    b [1] IMPLICIT INTEGER ::= 2\n    f SEQUENCE { g INTEGER } ::= { g 3 }\nEND\n"
        val keptClean = "    a [0] EXPLICIT INTEGER ::= 1\n    b [1] INTEGER ::= 2\n    f SEQUENCE { g INTEGER } ::= { g 3 }\nEND\n"
        val entries = listOf("EXPLICIT TAGS", "IMPLICIT TAGS", "AUTOMATIC TAGS")
        val expected = mapOf(
            "EXPLICIT TAGS" to AsnTagDefaultChoice.entries.associateWith { "M DEFINITIONS EXPLICIT TAGS ::= BEGIN\n$body" },
            "IMPLICIT TAGS" to mapOf(
                AsnTagDefaultChoice.KEEP_MEANING to "M DEFINITIONS IMPLICIT TAGS ::= BEGIN\n$kept",
                AsnTagDefaultChoice.KEEP_MEANING_AND_REMOVE_REDUNDANT to "M DEFINITIONS IMPLICIT TAGS ::= BEGIN\n$keptClean",
                AsnTagDefaultChoice.DEFAULT_ONLY to "M DEFINITIONS IMPLICIT TAGS ::= BEGIN\n$body",
                AsnTagDefaultChoice.CANCEL to original,
            ),
            "AUTOMATIC TAGS" to mapOf(
                AsnTagDefaultChoice.KEEP_MEANING to "M DEFINITIONS AUTOMATIC TAGS ::= BEGIN\n$kept",
                AsnTagDefaultChoice.KEEP_MEANING_AND_REMOVE_REDUNDANT to "M DEFINITIONS AUTOMATIC TAGS ::= BEGIN\n$keptClean",
                AsnTagDefaultChoice.DEFAULT_ONLY to "M DEFINITIONS AUTOMATIC TAGS ::= BEGIN\n$body",
                AsnTagDefaultChoice.CANCEL to original,
            ),
        )
        val offeredTexts = entries.map { AsnBundle.message("intention.tag-default.set", it) }
        for ((index, entry) in entries.withIndex()) {
            for (choice in AsnTagDefaultChoice.entries) {
                myFixture.configureByText(AsnFileType, original)
                reset()
                answer = choice
                pick = { actions -> actions[index] }
                clickAt(definitions())
                val case = "$entry | $choice"
                assertEquals(case, offeredTexts, offered)
                assertEquals(case, entry != "EXPLICIT TAGS", asked != null)
                assertEquals(case, expected.getValue(entry).getValue(choice), myFixture.editor.document.text)
            }
        }
        myFixture.configureByText(AsnFileType, original)
        reset()
        pick = { null }
        clickAt(definitions())
        assertEquals(offeredTexts, offered)
        assertNull(asked)
        assertEquals(original, myFixture.editor.document.text)
    }

    /**
     * Use case: a click with a payload that points to no element of a tag or module header, or to an element whose
     * intention is no longer available when it runs.
     * Expected: no popup opens and nothing changes.
     */
    fun testClickWithoutAvailableIntention() {
        val text = "M DEFINITIONS ::= BEGIN\n    x [0] IMPLICIT INTEGER ::= 1\nEND\n"
        myFixture.configureByText(AsnFileType, text)
        reset()
        pick = { actions -> actions.first() }
        click(StringInlayActionPayload("x"))
        assertNull(offered)
        clickAt(checkNotNull(myFixture.file.findElementAt(text.indexOf("INTEGER"))))
        assertNull(offered)
        assertEmpty(AsnTagModeInlayActionHandler.actionsFor(project, myFixture.editor, checkNotNull(myFixture.file.findElementAt(text.indexOf("x [0]")))))

        AsnTagModeInlayActionHandler.run(project, myFixture.editor, definitions(), AsnToggleTagModeIntention())
        assertEquals(text, myFixture.editor.document.text)
    }
}
