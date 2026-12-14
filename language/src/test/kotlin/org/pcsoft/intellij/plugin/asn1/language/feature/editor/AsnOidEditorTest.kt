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

import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Tests for [AsnOidEditor]: the object identifier in the code is shown in the editor and replaced by its result.
 */
class AsnOidEditorTest : BasePlatformTestCase() {
    private fun brace(text: String, index: Int): PsiElement {
        val file = myFixture.configureByText("test.asn", text)
        return PsiTreeUtil.collectElements(file) { it.node?.elementType == AsnTypes.LBRACE }[index]
    }

    private val source = "Mod { iso(1) 3 6 } DEFINITIONS ::= BEGIN\nEND\n"

    /**
     * Use case: the editor is opened for the identifier of the module header and confirmed with a new identifier.
     * Expected: the editor gets the arcs of the code and the text between the braces is replaced.
     */
    fun testEditReplacesText() {
        var received: List<AsnOidArc>? = null
        val changed = AsnOidEditor.edit(brace(source, 0)) { _, arcs ->
            received = arcs
            "iso(1) identified-organization(3) 6 1"
        }
        assertTrue(changed)
        assertEquals(listOf("iso(1)", "3", "6"), received!!.map { it.text })
        assertEquals("Mod { iso(1) identified-organization(3) 6 1 } DEFINITIONS ::= BEGIN\nEND\n", myFixture.editor.document.text)
    }

    /**
     * Use case: the editor is cancelled.
     * Expected: the code is unchanged.
     */
    fun testCancelKeepsText() {
        assertFalse(AsnOidEditor.edit(brace(source, 0)) { _, _ -> null })
        assertEquals(source, myFixture.editor.document.text)
    }

    /**
     * Use case: the editor is confirmed with all arcs open, i.e. an empty result.
     * Expected: the code is unchanged.
     */
    fun testEmptyResultKeepsText() {
        assertFalse(AsnOidEditor.edit(brace(source, 0)) { _, _ -> "" })
        assertEquals(source, myFixture.editor.document.text)
    }

    /**
     * Use case: the editor is opened for a brace that does not belong to a readable object identifier.
     * Expected: the editor is not asked and the code is unchanged.
     */
    fun testUnreadableIsNotEdited() {
        val text = "Mod { iso(1 } DEFINITIONS ::= BEGIN\nEND\n"
        assertFalse(AsnOidEditor.edit(brace(text, 0)) { _, _ -> error("must not be asked") })
        assertEquals(text, myFixture.editor.document.text)
    }
}
