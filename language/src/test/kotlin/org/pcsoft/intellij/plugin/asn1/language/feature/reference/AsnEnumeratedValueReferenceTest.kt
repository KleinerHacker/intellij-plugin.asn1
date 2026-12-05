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

package org.pcsoft.intellij.plugin.asn1.language.feature.reference

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Tests for [AsnEnumeratedValueReference]: resolving an `enumeratedValueRef` to the `enumerationItem` declared in
 * the enumeration item list of the value's own type notation, its auto-completion variants and its rename support.
 */
class AsnEnumeratedValueReferenceTest : BasePlatformTestCase() {
    private fun module(body: String) = "M DEFINITIONS ::= BEGIN $body END"

    /**
     * Use case: a reference to an enumeration item declared inline in the same value assignment's type notation.
     * Expected: the reference resolves to the `enumerationItem` declaration of the same name.
     */
    fun testResolveToOwnEnumerationItemList() {
        myFixture.configureByText(
            "test.asn",
            module("flag ENUMERATED { yes, no } ::= <caret>no"),
        )
        val reference = myFixture.getReferenceAtCaretPositionWithAssertion()
        val target = reference.resolve()
        assertNotNull(target)
        assertEquals(AsnTypes.ENUMERATION_ITEM, target?.node?.elementType)
        assertEquals("no", target?.text)
    }

    /**
     * Use case: a name used as the value that is not declared in the enumeration item list.
     * Expected: the reference does not resolve.
     */
    fun testUnresolvedReference() {
        myFixture.configureByText(
            "test.asn",
            module("flag ENUMERATED { yes } ::= <caret>unknown"),
        )
        val reference = myFixture.getReferenceAtCaretPositionWithAssertion()
        assertNull(reference.resolve())
    }

    /**
     * Use case: an enumerated value reference used on a value assignment whose type is not `ENUMERATED`.
     * Expected: the reference reports its owner as not being `ENUMERATED`, regardless of whether the name happens
     * to be declared anywhere.
     */
    fun testWrongOwnerKind() {
        myFixture.configureByText(
            "test.asn",
            module("flag OCTET STRING ::= <caret>yes"),
        )
        val reference = myFixture.getReferenceAtCaretPositionWithAssertion() as AsnEnumeratedValueReference
        assertFalse(reference.isOwnerEnumerated())
    }

    /**
     * Use case: auto-completion directly behind the `::=` of an `ENUMERATED` value assignment.
     * Expected: exactly the names declared in the value's own enumeration item list are offered.
     */
    fun testCompletionOffersOwnEnumerationItems() {
        myFixture.configureByText(
            "test.asn",
            module("flag ENUMERATED { yes, no } ::= <caret>"),
        )
        myFixture.completeBasic()
        val items = myFixture.lookupElementStrings ?: emptyList()
        assertContainsElements(items, "yes", "no")
    }

    /**
     * Use case: the declared name of an enumeration item is renamed.
     * Expected: the usage site in the value is renamed along with the declaration.
     */
    fun testRenamePropagatesToUsage() {
        myFixture.configureByText(
            "test.asn",
            module("flag ENUMERATED { yes, <caret>no } ::= no"),
        )
        myFixture.renameElementAtCaret("false")
        assertEquals(
            module("flag ENUMERATED { yes, false } ::= false"),
            myFixture.file.text,
        )
    }
}
