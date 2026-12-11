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

import com.intellij.openapi.ui.DialogWrapper
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTagSupport
import org.pcsoft.intellij.plugin.asn1.language.types.AsnTagDefault

/**
 * Tests for [AsnTagDefaultChangeDialog]: its text, and every button crossed with the checkbox state, with and
 * without modes that become redundant. The dialog is created but not shown, its buttons are pressed through the
 * methods they call.
 */
class AsnTagDefaultChangeDialogTest : BasePlatformTestCase() {
    override fun setUp() {
        super.setUp()
        AsnTagDefaultChangeDialog.rememberedRemoveRedundant = false
    }

    override fun tearDown() {
        try {
            AsnTagDefaultChangeDialog.rememberedRemoveRedundant = false
        } catch (e: Throwable) {
            addSuppressedException(e)
        } finally {
            super.tearDown()
        }
    }

    private fun analysis(header: String, body: String, target: AsnTagDefault?): AsnTagDefaultAnalysis {
        val file = myFixture.configureByText("test.asn", "M DEFINITIONS $header::= BEGIN $body END")
        val module = AsnTagSupport.moduleOf(file.findElementAt(0)!!)!!
        return AsnTagDefaultRewriter.analyze(module, target)
    }

    /** `IMPLICIT TAGS` from none: two tags change, one `IMPLICIT` becomes redundant. */
    private fun withRedundant() =
        analysis("", "a [0] INTEGER ::= 1 b [1] [2] IMPLICIT INTEGER ::= 2", AsnTagDefault.IMPLICIT)

    /** `IMPLICIT TAGS` from none: one tag changes, no mode becomes redundant. */
    private fun withoutRedundant() = analysis("", "a [0] INTEGER ::= 1", AsnTagDefault.IMPLICIT)

    /**
     * Use case: the text of the dialog for a change of tags, of lists losing and of lists gaining automatic tags,
     * with one and with several of each, and for the removal of the tag default.
     * Expected: the new tag default and the first change in one line, one more line per further kind of change, in
     * singular or plural with the number in bold.
     */
    fun testMessageLines() {
        assertEquals(
            listOf("The module will use IMPLICIT TAGS. <b>1 tag</b> without IMPLICIT or EXPLICIT would change its meaning."),
            AsnTagDefaultChangeDialog.messageLinesOf(withoutRedundant()),
        )
        assertEquals(
            listOf(
                "The module will have no tag default, EXPLICIT TAGS applies. " +
                    "<b>2 tags</b> without IMPLICIT or EXPLICIT would change their meaning.",
                "<b>2 component lists</b> would lose their automatic tags.",
            ),
            AsnTagDefaultChangeDialog.messageLinesOf(
                analysis(
                    "AUTOMATIC TAGS ",
                    "a [0] INTEGER ::= 1 b [1] INTEGER ::= 2 c SEQUENCE { x INTEGER } ::= { x 1 } " +
                        "d SET { y INTEGER } ::= { y 1 }",
                    null,
                ),
            ),
        )
        assertEquals(
            listOf("The module will use EXPLICIT TAGS. <b>1 component list</b> would lose its automatic tags."),
            AsnTagDefaultChangeDialog.messageLinesOf(
                analysis("AUTOMATIC TAGS ", "c SEQUENCE { x [0] IMPLICIT INTEGER } ::= { x 1 } " +
                    "d SEQUENCE { y INTEGER } ::= { y 1 }", AsnTagDefault.EXPLICIT),
            ),
        )
        assertEquals(
            listOf(
                "The module will use AUTOMATIC TAGS. " +
                    "<b>1 component list</b> without tags will be tagged automatically; this cannot be avoided.",
            ),
            AsnTagDefaultChangeDialog.messageLinesOf(
                analysis("IMPLICIT TAGS ", "c SEQUENCE { x INTEGER } ::= { x 1 }", AsnTagDefault.AUTOMATIC),
            ),
        )
        assertEquals(
            listOf(
                "The module will use AUTOMATIC TAGS. " +
                    "<b>2 component lists</b> without tags will be tagged automatically; this cannot be avoided.",
            ),
            AsnTagDefaultChangeDialog.messageLinesOf(
                analysis(
                    "IMPLICIT TAGS ",
                    "c SEQUENCE { x INTEGER } ::= { x 1 } d CHOICE { y INTEGER } ::= y: 1",
                    AsnTagDefault.AUTOMATIC,
                ),
            ),
        )
    }

    /**
     * Use case: the checkbox to remove redundant modes, with one and with several such modes, and without any.
     * Expected: its text counts the modes; it is part of the dialog only if there are some.
     */
    fun testCheckBox() {
        val single = AsnTagDefaultChangeDialog(project, withRedundant())
        assertEquals("Remove the IMPLICIT or EXPLICIT that becomes redundant", single.removeRedundantCheckBox.text)
        assertNotNull(single.removeRedundantCheckBox.parent)
        single.doCancelAction()

        val several = AsnTagDefaultChangeDialog(
            project,
            analysis("", "a [0] IMPLICIT INTEGER ::= 1 b [1] IMPLICIT INTEGER ::= 2", AsnTagDefault.IMPLICIT),
        )
        assertEquals("Remove the 2 IMPLICIT or EXPLICIT that become redundant", several.removeRedundantCheckBox.text)
        several.doCancelAction()

        val without = AsnTagDefaultChangeDialog(project, withoutRedundant())
        assertNull(without.removeRedundantCheckBox.parent)
        without.doCancelAction()
    }

    /**
     * Use case: every button (keep meaning, change default only, cancel) crossed with the remembered and the selected
     * state of the checkbox, with and without modes that become redundant - all 24 combinations.
     * Expected: the checkbox starts in the remembered state; keep meaning removes the redundant modes only if the
     * checkbox is shown and selected and then remembers its state; the other buttons neither use nor remember it;
     * each button closes the dialog with its exit code.
     */
    fun testEveryButtonCrossedWithCheckBox() {
        data class Case(
            val redundant: Boolean,
            val remembered: Boolean,
            val selected: Boolean,
            val button: String,
            val choice: AsnTagDefaultChoice,
            val exitCode: Int,
            val rememberedAfter: Boolean,
        )
        val keep = "keep"
        val defaultOnly = "default only"
        val cancel = "cancel"
        val ok = DialogWrapper.OK_EXIT_CODE
        val next = DialogWrapper.NEXT_USER_EXIT_CODE
        val abort = DialogWrapper.CANCEL_EXIT_CODE
        val cases = listOf(
            Case(true, false, false, keep, AsnTagDefaultChoice.KEEP_MEANING, ok, false),
            Case(true, false, true, keep, AsnTagDefaultChoice.KEEP_MEANING_AND_REMOVE_REDUNDANT, ok, true),
            Case(true, true, false, keep, AsnTagDefaultChoice.KEEP_MEANING, ok, false),
            Case(true, true, true, keep, AsnTagDefaultChoice.KEEP_MEANING_AND_REMOVE_REDUNDANT, ok, true),
            Case(true, false, false, defaultOnly, AsnTagDefaultChoice.DEFAULT_ONLY, next, false),
            Case(true, false, true, defaultOnly, AsnTagDefaultChoice.DEFAULT_ONLY, next, false),
            Case(true, true, false, defaultOnly, AsnTagDefaultChoice.DEFAULT_ONLY, next, true),
            Case(true, true, true, defaultOnly, AsnTagDefaultChoice.DEFAULT_ONLY, next, true),
            Case(true, false, false, cancel, AsnTagDefaultChoice.CANCEL, abort, false),
            Case(true, false, true, cancel, AsnTagDefaultChoice.CANCEL, abort, false),
            Case(true, true, false, cancel, AsnTagDefaultChoice.CANCEL, abort, true),
            Case(true, true, true, cancel, AsnTagDefaultChoice.CANCEL, abort, true),
            Case(false, false, false, keep, AsnTagDefaultChoice.KEEP_MEANING, ok, false),
            Case(false, false, true, keep, AsnTagDefaultChoice.KEEP_MEANING, ok, false),
            Case(false, true, false, keep, AsnTagDefaultChoice.KEEP_MEANING, ok, true),
            Case(false, true, true, keep, AsnTagDefaultChoice.KEEP_MEANING, ok, true),
            Case(false, false, false, defaultOnly, AsnTagDefaultChoice.DEFAULT_ONLY, next, false),
            Case(false, false, true, defaultOnly, AsnTagDefaultChoice.DEFAULT_ONLY, next, false),
            Case(false, true, false, defaultOnly, AsnTagDefaultChoice.DEFAULT_ONLY, next, true),
            Case(false, true, true, defaultOnly, AsnTagDefaultChoice.DEFAULT_ONLY, next, true),
            Case(false, false, false, cancel, AsnTagDefaultChoice.CANCEL, abort, false),
            Case(false, false, true, cancel, AsnTagDefaultChoice.CANCEL, abort, false),
            Case(false, true, false, cancel, AsnTagDefaultChoice.CANCEL, abort, true),
            Case(false, true, true, cancel, AsnTagDefaultChoice.CANCEL, abort, true),
        )
        assertEquals(24, cases.distinctBy { listOf(it.redundant, it.remembered, it.selected, it.button) }.size)
        for (case in cases) {
            AsnTagDefaultChangeDialog.rememberedRemoveRedundant = case.remembered
            val dialog = AsnTagDefaultChangeDialog(project, if (case.redundant) withRedundant() else withoutRedundant())
            assertEquals(case.toString(), case.remembered, dialog.removeRedundantCheckBox.isSelected)
            assertEquals(case.toString(), AsnTagDefaultChoice.CANCEL, dialog.choice)
            dialog.removeRedundantCheckBox.isSelected = case.selected
            when (case.button) {
                keep -> dialog.chooseKeepMeaning()
                defaultOnly -> dialog.chooseDefaultOnly()
                else -> dialog.doCancelAction()
            }
            assertEquals(case.toString(), case.choice, dialog.choice)
            assertEquals(case.toString(), case.exitCode, dialog.exitCode)
            assertEquals(case.toString(), case.rememberedAfter, AsnTagDefaultChangeDialog.rememberedRemoveRedundant)
        }
    }
}
