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

package org.pcsoft.intellij.plugin.asn1.language.parser.psi

import com.intellij.psi.PsiElement
import com.intellij.psi.SyntaxTraverser
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType

/**
 * Tests for [AsnObjIdSupport.isObjectIdentifierValueAt]: whether the braces of an object identifier value stand where an
 * `OBJECT IDENTIFIER` is declared.
 */
class AsnObjIdSupportTest : BasePlatformTestCase() {
    /** The `{` leaves of every object identifier value in [declaration] ::= { 1 2 }, inside a module. */
    private fun openBraces(declaration: String): List<PsiElement> {
        val file = myFixture.configureByText(AsnFileType, "M DEFINITIONS ::= BEGIN $declaration ::= { 1 2 } END")
        return SyntaxTraverser.psiTraverser(file).toList()
            .filter { it.node?.elementType == AsnTypes.LBRACE && it.parent?.node?.elementType == AsnTypes.OBJECT_IDENTIFIER_VALUE }
    }

    /**
     * Use case: a value assignment of the type `OBJECT IDENTIFIER`.
     * Expected: its braces are an object identifier value.
     */
    fun testObjectIdentifier() {
        val braces = openBraces("o OBJECT IDENTIFIER")
        assertEquals(1, braces.size)
        assertTrue(AsnObjIdSupport.isObjectIdentifierValueAt(braces.single()))
    }

    /**
     * Use case: a value assignment of the type `RELATIVE-OID`, whose arcs do not start at the root of the tree.
     * Expected: its braces are no object identifier value in this sense, although the declared type check
     * ([AsnObjIdSupport.isDeclaredObjectIdentifierType]) accepts them.
     */
    fun testRelativeOid() {
        val braces = openBraces("o RELATIVE-OID")
        assertEquals(1, braces.size)
        assertFalse(AsnObjIdSupport.isObjectIdentifierValueAt(braces.single()))
        assertTrue(AsnObjIdSupport.isDeclaredObjectIdentifierType(braces.single()))
    }

    /**
     * Use case: a value assignment of a type that is no object identifier, or of a type that is not known.
     * Expected: no braces found are an object identifier value.
     */
    fun testOtherTypes() {
        for (declaration in listOf("o INTEGER", "o SomeType", "o BIT STRING")) {
            assertFalse(declaration, openBraces(declaration).any { AsnObjIdSupport.isObjectIdentifierValueAt(it) })
        }
    }
}
