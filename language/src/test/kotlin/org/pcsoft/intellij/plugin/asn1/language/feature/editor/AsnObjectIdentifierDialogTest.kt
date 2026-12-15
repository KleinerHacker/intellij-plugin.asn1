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

import com.intellij.openapi.util.Disposer
import com.intellij.testFramework.fixtures.BasePlatformTestCase

/**
 * Tests for [AsnObjectIdentifierDialog]: composing an object identifier with the registry of the plugin.
 */
class AsnObjectIdentifierDialogTest : BasePlatformTestCase() {
    private fun withDialog(initial: List<AsnOidArc>, body: (AsnObjectIdentifierDialog) -> Unit) {
        val dialog = AsnObjectIdentifierDialog(project, initial)
        try {
            body(dialog)
        } finally {
            Disposer.dispose(dialog.disposable)
        }
    }

    /**
     * Use case: the dialog is opened without an object identifier.
     * Expected: one open row, no error, as the object identifier is optional.
     */
    fun testStartsWithOneOpenArc() = withDialog(emptyList()) { dialog ->
        assertEquals(listOf(AsnOidArc()), dialog.arcs())
        assertNull(dialog.validationMessage())
    }

    /**
     * Use case: the dialog shows rows with very different content (short and long names, a long number, an open
     * row, a known arc with a long description) so it looks like a table.
     * Expected: the selection, the name and the number have the same size in every row, so the boxes line up as
     * columns and do not adapt to their content.
     */
    fun testBoxesHaveTheSameSizeInEveryRow() = withDialog(
        AsnObjectIdentifierSupport.parse("iso(1) identified-organization(3) dod(6) internet(1)"),
    ) { dialog ->
        dialog.setArc(1, AsnOidArc("a-very-long-name-that-is-typed-by-the-user", "1234567890123"))
        dialog.setArc(2, AsnOidArc("x", "1"))
        dialog.appendArc()
        dialog.appendArc()
        val count = dialog.arcs().size
        assertTrue(count >= 5)
        assertEquals(1, (0 until count).map { dialog.selectionField(it).preferredSize }.toSet().size)
        assertEquals(1, (1 until count).map { dialog.nameField(it).preferredSize }.toSet().size)
        assertEquals(1, (1 until count).map { dialog.numberField(it).preferredSize }.toSet().size)
        assertTrue(dialog.nameField(1).preferredSize.width > dialog.numberField(1).preferredSize.width)
    }

    /**
     * Use case: the dialog is opened with an existing object identifier and an arc is appended.
     * Expected: the arcs are shown; the appended arc is open; the open arc does not make the input invalid.
     */
    fun testExistingArcsAndAppend() = withDialog(AsnObjectIdentifierSupport.parse("iso(1) identified-organization(3)")) { dialog ->
        assertEquals(2, dialog.arcs().size)
        dialog.appendArc()
        assertEquals(3, dialog.arcs().size)
        assertTrue(dialog.arcs()[2].let { it.isOpen || it.name == "dod" })
        assertNull(dialog.validationMessage())
    }

    /**
     * Use case: an arc that breaks the rules is set, here a first arc other than itu-t, iso or joint-iso-itu-t.
     * Expected: the dialog reports an error.
     */
    fun testInvalidArcIsReported() = withDialog(listOf(AsnOidArc())) { dialog ->
        dialog.setArc(0, AsnOidArc("", "7"))
        assertNotNull(dialog.validationMessage())
    }

    /**
     * Use case: the first arc is set to iso(1).
     * Expected: no error.
     */
    fun testValidArc() = withDialog(listOf(AsnOidArc())) { dialog ->
        dialog.setArc(0, AsnOidArc("iso", "1"))
        assertNull(dialog.validationMessage())
    }

    /**
     * Use case: an arc has a name that is not known at its position and no number (a missing input), another has
     * a wrong name.
     * Expected: every error is attached to the box it belongs to, all at once: the missing number at the number
     * box, the wrong name at the name box, and no error at the valid first arc.
     */
    fun testErrorsAreShownAtTheirBoxes() = withDialog(AsnObjectIdentifierSupport.parse("iso(1) madeup other")) { dialog ->
        dialog.setArc(2, AsnOidArc("Wrong", "7"))
        val infos = dialog.validationInfos()
        assertEquals(listOf<Any?>(dialog.numberField(1), dialog.nameField(2)), infos.map { it.component })
        assertTrue(infos.all { it.message.isNotEmpty() })
    }

    /**
     * Use case: the user types a number into the box that was reported as missing, and the name of the second arc
     * is corrected afterwards.
     * Expected: after each correction the error of that box is gone (an arc the registry does not know is only
     * warned about, with OK enabled, not an error); the other errors stay until they are corrected too; finally no
     * error is left.
     */
    fun testTypingCorrectsErrors() = withDialog(AsnObjectIdentifierSupport.parse("iso(1) madeup")) { dialog ->
        assertEquals(listOf<Any?>(dialog.numberField(1)), dialog.validationInfos().map { it.component })
        dialog.setArc(1, AsnOidArc("madeup", "9"))
        assertTrue(dialog.validationInfos().all { it.warning && it.okEnabled })
        assertNull(dialog.validationMessage())
        dialog.setArc(1, AsnOidArc("Madeup", "9"))
        assertEquals(listOf<Any?>(dialog.nameField(1)), dialog.validationInfos().map { it.component })
        assertFalse(dialog.validationInfos().single().warning)
        dialog.setArc(1, AsnOidArc("madeup", "9"))
        assertTrue(dialog.validationInfos().all { it.warning && it.okEnabled })
        assertNull(dialog.validationMessage())
    }

    /**
     * Use case: the arcs of `{ 1 3 6 1 }`, written with numbers only, are opened with the gutter icon.
     * Expected: every row shows the known arc it stands for (`iso(1)`, `identified-organization(3)`, `dod(6)`,
     * `internet(1)`) instead of the open entry, and the text of the arcs stays as it is written.
     */
    fun testNumberOnlyArcsSelectTheirSuggestion() = withDialog(AsnObjectIdentifierSupport.parse("1 3 6 1")) { dialog ->
        assertEquals(listOf("iso", "identified-organization", "dod", "internet"), (0..3).map { dialog.suggestionOf(it)?.name })
        assertEquals(AsnObjectIdentifierSupport.parse("1 3 6 1"), dialog.arcs())
        assertTrue(dialog.validationInfos().isEmpty())
    }

    /**
     * Use case: an open arc, an arc given by its name only and an arc that the registry does not know.
     * Expected: the open arc and the unknown arc select the open entry, the name alone selects its known arc.
     */
    fun testNameOnlyOpenAndUnknownSuggestion() = withDialog(AsnObjectIdentifierSupport.parse("iso identified-organization 99")) { dialog ->
        assertEquals("iso", dialog.suggestionOf(0)?.name)
        assertEquals("identified-organization", dialog.suggestionOf(1)?.name)
        assertNull(dialog.suggestionOf(2))
        dialog.appendArc()
        assertNull(dialog.suggestionOf(3))
    }

    /**
     * Use case: a number that follows the rules but that the registry does not know below `iso(1)` (`{ 1 30 }`), typed
     * into the dialog, and then corrected to a known one.
     * Expected: the dialog accepts the input; it shows a warning at the number box that does not disable the OK
     * button (the info keeps OK enabled), and no error message; the warning goes away with a known arc.
     */
    fun testUnknownArcIsOnlyWarned() = withDialog(AsnObjectIdentifierSupport.parse("iso(1) 30")) { dialog ->
        val infos = dialog.validationInfos()
        assertEquals(1, infos.size)
        assertTrue(infos.single().warning)
        assertTrue(infos.single().okEnabled)
        assertSame(dialog.numberField(1), infos.single().component)
        assertNull(dialog.validationMessage())
        dialog.setArc(1, AsnOidArc("member-body", "2"))
        assertTrue(dialog.validationInfos().isEmpty())
    }

    /**
     * Use case: an open arc is the last one, and an arc follows an open arc.
     * Expected: the open arc is no error; the arc behind it is reported at the box that is filled.
     */
    fun testOpenArcAndGap() = withDialog(AsnObjectIdentifierSupport.parse("iso(1) identified-organization(3)")) { dialog ->
        dialog.appendArc()
        dialog.appendArc()
        dialog.setArc(2, AsnOidArc())
        dialog.setArc(3, AsnOidArc("", "5"))
        assertEquals(listOf<Any?>(dialog.numberField(3)), dialog.validationInfos().map { it.component })
        dialog.setArc(3, AsnOidArc())
        assertTrue(dialog.validationInfos().isEmpty())
    }
}
