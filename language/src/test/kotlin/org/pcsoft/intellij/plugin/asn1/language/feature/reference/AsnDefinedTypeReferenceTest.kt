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

import com.intellij.psi.PsiNamedElement
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Tests for [AsnDefinedTypeReference]: resolving a `definedType` (X.680 clause 16.1, e.g. the "Level" of
 * "x Level ::= 1") to the type assignment of the same name in the same module, over any number of levels, and the
 * rename support in both directions.
 */
class AsnDefinedTypeReferenceTest : BasePlatformTestCase() {
    private fun module(body: String) = "M DEFINITIONS ::= BEGIN $body END"

    /**
     * Use case: the type of a value assignment names a type assignment.
     * Expected: the reference resolves to that `typeAssignment`.
     */
    fun testResolveFromValueAssignment() {
        myFixture.configureByText("test.asn", module("Level ::= INTEGER x <caret>Level ::= 1"))
        val target = myFixture.getReferenceAtCaretPositionWithAssertion().resolve()
        assertEquals(AsnTypes.TYPE_ASSIGNMENT, target?.node?.elementType)
        assertEquals("Level", (target as? PsiNamedElement)?.name)
    }

    /**
     * Use case: a type assignment names another one, five levels deep, the caret on each reference.
     * Expected: every reference resolves to the assignment of the level below, `TypeB` to `TypeA` and so on.
     */
    fun testResolveThroughFiveLevels() {
        val names = listOf("TypeA", "TypeB", "TypeC", "TypeD", "TypeE")
        for (index in 1 until names.size) {
            val body = "TypeA ::= INTEGER " + (1 until names.size).joinToString(" ") {
                val reference = if (it == index) "<caret>${names[it - 1]}" else names[it - 1]
                "${names[it]} ::= $reference"
            }
            myFixture.configureByText("test.asn", module(body))
            val target = myFixture.getReferenceAtCaretPositionWithAssertion().resolve()
            assertEquals(names[index - 1], (target as? PsiNamedElement)?.name)
        }
    }

    /**
     * Use case: the type is used in front of its declaration.
     * Expected: the reference resolves, the order inside the module does not matter.
     */
    fun testForwardReference() {
        myFixture.configureByText("test.asn", module("A ::= <caret>B B ::= INTEGER"))
        assertEquals("B", (myFixture.getReferenceAtCaretPositionWithAssertion().resolve() as? PsiNamedElement)?.name)
    }

    /**
     * Use case: the type names no type assignment, or one of another module.
     * Expected: the reference does not resolve.
     */
    fun testUnresolved() {
        myFixture.configureByText("test.asn", module("A ::= <caret>Missing"))
        assertNull(myFixture.getReferenceAtCaretPositionWithAssertion().resolve())

        myFixture.configureByText(
            "test.asn",
            "M DEFINITIONS ::= BEGIN A ::= <caret>Other END N DEFINITIONS ::= BEGIN Other ::= INTEGER END",
        )
        assertNull(myFixture.getReferenceAtCaretPositionWithAssertion().resolve())
    }

    /**
     * Use case: two modules in one file declare the same type name.
     * Expected: each reference resolves inside its own module.
     */
    fun testResolvesInsideOwnModule() {
        myFixture.configureByText(
            "test.asn",
            "M DEFINITIONS ::= BEGIN T ::= INTEGER END N DEFINITIONS ::= BEGIN T ::= BOOLEAN x <caret>T ::= TRUE END",
        )
        val target = myFixture.getReferenceAtCaretPositionWithAssertion().resolve()
        assertTrue(target?.text?.contains("BOOLEAN") == true)
    }

    /**
     * Use case: a type assignment that names itself.
     * Expected: it resolves to itself (the annotator reports the cycle).
     */
    fun testSelfReferenceResolves() {
        myFixture.configureByText("test.asn", module("A ::= <caret>A"))
        assertEquals("A", (myFixture.getReferenceAtCaretPositionWithAssertion().resolve() as? PsiNamedElement)?.name)
    }

    /**
     * Use case: the type assignment is renamed at its declaration.
     * Expected: every reference in value assignments, components, lists and other type assignments is renamed.
     */
    fun testRenameDeclarationPropagatesToReferences() {
        myFixture.configureByText(
            "test.asn",
            module("<caret>Level ::= INTEGER Mark ::= Level P ::= SEQUENCE { a Level } x Level ::= 1 L ::= SEQUENCE OF Level"),
        )
        myFixture.renameElementAtCaret("Grade")
        assertEquals(
            module("Grade ::= INTEGER Mark ::= Grade P ::= SEQUENCE { a Grade } x Grade ::= 1 L ::= SEQUENCE OF Grade"),
            myFixture.file.text,
        )
    }

    /**
     * Use case: a reference is renamed, the caret on a usage.
     * Expected: the declaration and all other usages are renamed along with it.
     */
    fun testRenameReferencePropagatesToDeclaration() {
        myFixture.configureByText("test.asn", module("Level ::= INTEGER Mark ::= <caret>Level x Level ::= 1"))
        myFixture.renameElementAtCaret("Grade")
        assertEquals(module("Grade ::= INTEGER Mark ::= Grade x Grade ::= 1"), myFixture.file.text)
    }

    /**
     * Use case: a type assignment inside a chain of five levels is renamed in the middle.
     * Expected: the declaration and the reference of the level above change, the others stay.
     */
    fun testRenameInMiddleOfChain() {
        myFixture.configureByText(
            "test.asn",
            module("TypeA ::= INTEGER TypeB ::= TypeA <caret>TypeC ::= TypeB TypeD ::= TypeC TypeE ::= TypeD"),
        )
        myFixture.renameElementAtCaret("Middle")
        assertEquals(
            module("TypeA ::= INTEGER TypeB ::= TypeA Middle ::= TypeB TypeD ::= Middle TypeE ::= TypeD"),
            myFixture.file.text,
        )
    }

    /**
     * Use case: the references of a type assignment are looked for in the module.
     * Expected: every `definedType` naming it resolves to it, and only those.
     */
    fun testEveryReferenceResolvesToDeclaration() {
        myFixture.configureByText("test.asn", module("<caret>Level ::= INTEGER Mark ::= Level x Level ::= 1 y INTEGER ::= 2"))
        val declaration = myFixture.elementAtCaret
        val references = com.intellij.psi.util.PsiTreeUtil.collectElements(myFixture.file) { it.node?.elementType == AsnTypes.DEFINED_TYPE }
            .filter { AsnDefinedTypeReference(it).resolve() == declaration }
        assertEquals(listOf("Level", "Level"), references.map { it.text })
    }
}
