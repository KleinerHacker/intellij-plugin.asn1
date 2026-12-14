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
}

