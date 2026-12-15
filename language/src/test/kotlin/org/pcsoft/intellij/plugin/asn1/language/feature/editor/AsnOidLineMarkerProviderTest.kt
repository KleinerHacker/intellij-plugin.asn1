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
import org.pcsoft.intellij.plugin.asn1.AsnIcons
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Tests for [AsnOidLineMarkerProvider]: the gutter icon appears only for object identifiers that can be read
 * without any error.
 */
class AsnOidLineMarkerProviderTest : BasePlatformTestCase() {
    private val provider = AsnOidLineMarkerProvider()

    private fun markerCount(text: String): Int {
        val file = myFixture.configureByText("test.asn", text)
        val leaves = PsiTreeUtil.collectElements(file) { true }
        return leaves.count { provider.getLineMarkerInfo(it) != null }
    }

    /**
     * Use case: a module header and an object identifier value, both without error.
     * Expected: one marker each, with the object identifier icon.
     */
    fun testMarkersForHeaderAndValue() {
        val text = "Mod { iso(1) 3 6 } DEFINITIONS ::= BEGIN\nid OBJECT IDENTIFIER ::= { 1 3 6 1 }\nn INTEGER ::= 5\nEND\n"
        assertEquals(2, markerCount(text))
        val brace: PsiElement = PsiTreeUtil.collectElements(myFixture.file) { it.node?.elementType == AsnTypes.LBRACE }[0]
        assertSame(AsnIcons.OID, provider.getLineMarkerInfo(brace)!!.icon)
    }

    /**
     * Use case: the identifier of the module header has an error.
     * Expected: no marker for it, and the marker returns as soon as the error is fixed.
     */
    fun testNoMarkerWithErrorAndMarkerAfterFix() {
        assertEquals(0, markerCount("Mod { iso(1 } DEFINITIONS ::= BEGIN\nEND\n"))
        assertEquals(1, markerCount("Mod { iso(1) 3 } DEFINITIONS ::= BEGIN\nEND\n"))
    }

    /**
     * Use case: text that is incomplete at any position while typing.
     * Expected: no exception for any prefix.
     */
    fun testEveryPrefixIsHandled() {
        val text = "Mod { iso(1) 3 6 } DEFINITIONS ::= BEGIN\nid OBJECT IDENTIFIER ::= { 1 3 }\nEND\n"
        for (end in 0..text.length) markerCount(text.substring(0, end))
    }
}
