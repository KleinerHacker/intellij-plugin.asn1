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

/**
 * Tests for [AsnExtractTypeDialog]: the text and the tooltip of its checkboxes, which of them are shown, every
 * combination of the remembered and the selected state, and the answer of [AsnExtractTypeDialog.ask] without a dialog.
 * The dialog is created but not shown, its buttons are pressed through the methods they call.
 */
class AsnExtractTypeDialogTest : BasePlatformTestCase() {
    override fun setUp() {
        super.setUp()
        AsnExtractTypeDialog.rememberedReplaceIdentical = true
        AsnExtractTypeDialog.rememberedReplaceComplete = false
    }

    override fun tearDown() {
        try {
            AsnExtractTypeDialog.rememberedReplaceIdentical = true
            AsnExtractTypeDialog.rememberedReplaceComplete = false
        } catch (e: Throwable) {
            addSuppressedException(e)
        } finally {
            super.tearDown()
        }
    }

    /**
     * Use case: the dialog for one identical place and for several, and for one complete type and several.
     * Expected: the texts name the numbers; the checkbox for complete types has a tooltip that names the example and
     * tells that tags and constraints stay.
     */
    fun testTextsAndTooltip() {
        val dialog = AsnExtractTypeDialog(project, 1, 3)
        assertEquals("Replace identical types (1)", dialog.identicalCheckBox.text)
        assertEquals("Replace complete types (3)", dialog.completeCheckBox.text)
        val tooltip = dialog.completeCheckBox.toolTipText
        assertTrue(tooltip, tooltip.contains("INTEGER (1..9)"))
        assertTrue(tooltip, tooltip.contains("PersonType (1..9)"))
        assertTrue(tooltip, tooltip.contains("stay"))
        assertNull(dialog.identicalCheckBox.toolTipText)
        dialog.doCancelAction()
    }

    /**
     * Use case: places of one kind only, of both kinds, and of none.
     * Expected: a checkbox is part of the dialog only if there are places of its kind.
     */
    fun testCheckBoxIsShownOnlyForExistingPlaces() {
        val both = AsnExtractTypeDialog(project, 2, 1)
        assertNotNull(both.identicalCheckBox.parent)
        assertNotNull(both.completeCheckBox.parent)
        both.doCancelAction()

        val identicalOnly = AsnExtractTypeDialog(project, 2, 0)
        assertNotNull(identicalOnly.identicalCheckBox.parent)
        assertNull(identicalOnly.completeCheckBox.parent)
        identicalOnly.doCancelAction()

        val completeOnly = AsnExtractTypeDialog(project, 0, 2)
        assertNull(completeOnly.identicalCheckBox.parent)
        assertNotNull(completeOnly.completeCheckBox.parent)
        completeOnly.doCancelAction()
    }

    /**
     * Use case: OK crossed with the number of places of each kind (none or some), the remembered state and the selected
     * state of both checkboxes - all 64 combinations.
     * Expected: the checkboxes start in the remembered state; a checkbox that is not shown never replaces and keeps its
     * remembered state; a shown one replaces if selected and remembers its state; OK closes with the OK exit code.
     */
    fun testOkCrossedWithEveryState() {
        var combinations = 0
        for (identicalCount in listOf(0, 2)) for (completeCount in listOf(0, 1)) {
            for (rememberedIdentical in listOf(false, true)) for (rememberedComplete in listOf(false, true)) {
                for (selectedIdentical in listOf(false, true)) for (selectedComplete in listOf(false, true)) {
                    combinations++
                    AsnExtractTypeDialog.rememberedReplaceIdentical = rememberedIdentical
                    AsnExtractTypeDialog.rememberedReplaceComplete = rememberedComplete
                    val dialog = AsnExtractTypeDialog(project, identicalCount, completeCount)
                    assertEquals(rememberedIdentical, dialog.identicalCheckBox.isSelected)
                    assertEquals(rememberedComplete, dialog.completeCheckBox.isSelected)
                    dialog.identicalCheckBox.isSelected = selectedIdentical
                    dialog.completeCheckBox.isSelected = selectedComplete

                    dialog.choose()

                    val label = "$identicalCount $completeCount $rememberedIdentical $rememberedComplete " +
                        "$selectedIdentical $selectedComplete"
                    assertEquals(
                        label,
                        AsnExtractTypeChoice(
                            replaceIdentical = identicalCount > 0 && selectedIdentical,
                            replaceComplete = completeCount > 0 && selectedComplete,
                        ),
                        dialog.choice,
                    )
                    assertEquals(label, DialogWrapper.OK_EXIT_CODE, dialog.exitCode)
                    assertEquals(
                        label,
                        if (identicalCount > 0) selectedIdentical else rememberedIdentical,
                        AsnExtractTypeDialog.rememberedReplaceIdentical,
                    )
                    assertEquals(
                        label,
                        if (completeCount > 0) selectedComplete else rememberedComplete,
                        AsnExtractTypeDialog.rememberedReplaceComplete,
                    )
                }
            }
        }
        assertEquals(64, combinations)
    }

    /**
     * Use case: the dialog is cancelled, with a checkbox selected that is not the remembered state.
     * Expected: there is no choice, which cancels the extraction, and the remembered states do not change.
     */
    fun testCancelHasNoChoice() {
        val dialog = AsnExtractTypeDialog(project, 2, 1)
        dialog.identicalCheckBox.isSelected = false
        dialog.completeCheckBox.isSelected = true

        dialog.doCancelAction()

        assertNull(dialog.choice)
        assertEquals(DialogWrapper.CANCEL_EXIT_CODE, dialog.exitCode)
        assertTrue(AsnExtractTypeDialog.rememberedReplaceIdentical)
        assertFalse(AsnExtractTypeDialog.rememberedReplaceComplete)
    }

    /**
     * Use case: [AsnExtractTypeDialog.ask] without the hook of the tests, in the unit test mode, and with it.
     * Expected: without the hook the remembered states answer, for the kinds of places that exist only, and no dialog
     * is shown; with the hook its answer is used, and it gets the numbers; `null` stays `null`.
     */
    fun testAskAnswersWithoutDialogInTests() {
        AsnExtractTypeDialog.rememberedReplaceIdentical = true
        AsnExtractTypeDialog.rememberedReplaceComplete = true
        assertEquals(AsnExtractTypeChoice(true, true), AsnExtractTypeDialog.ask(project, 1, 1))
        assertEquals(AsnExtractTypeChoice(false, true), AsnExtractTypeDialog.ask(project, 0, 1))
        assertEquals(AsnExtractTypeChoice(true, false), AsnExtractTypeDialog.ask(project, 3, 0))

        val asked = mutableListOf<Pair<Int, Int>>()
        AsnExtractTypeDialog.answerInTests(testRootDisposable) { identical, complete ->
            asked += identical to complete
            if (identical == 5) null else AsnExtractTypeChoice(false, true)
        }
        assertEquals(AsnExtractTypeChoice(false, true), AsnExtractTypeDialog.ask(project, 2, 4))
        assertNull(AsnExtractTypeDialog.ask(project, 5, 0))
        assertEquals(listOf(2 to 4, 5 to 0), asked)
    }
}
