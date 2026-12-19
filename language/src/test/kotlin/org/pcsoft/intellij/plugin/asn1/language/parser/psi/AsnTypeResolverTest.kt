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

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType
import org.pcsoft.intellij.plugin.asn1.language.types.AsnBuiltinType

/**
 * Tests for [AsnTypeResolver] and [AsnTypeAssignmentSupport]: following the reference chains of type assignments
 * over any number of levels (demonstrated with five), forward references, cycles, unresolved names and the cache
 * that is dropped on every change of the text.
 */
class AsnTypeResolverTest : BasePlatformTestCase() {
    private fun configure(body: String) =
        myFixture.configureByText(AsnFileType, "M DEFINITIONS ::= BEGIN $body END")

    private fun typeAssignments(): List<PsiElement> =
        PsiTreeUtil.collectElements(myFixture.file) { it.node?.elementType == AsnTypes.TYPE_ASSIGNMENT }.toList()

    private fun notationOf(name: String): PsiElement =
        typeAssignments().first { AsnTypeAssignmentSupport.nameOf(it) == name }
            .let { checkNotNull(AsnTypeAssignmentSupport.typeNotationOf(it)) }

    /** The chain `TypeA ::= <first>`, `TypeB ::= TypeA`, ..., with [levels] type assignments. */
    private fun chain(first: String, levels: Int): String =
        ("TypeA ::= $first " + (1 until levels).joinToString(" ") { "Type${'A' + it} ::= Type${'A' + it - 1}" }).trim()

    /**
     * Use case: `TypeA ::= INTEGER`, `TypeB ::= TypeA` and so on up to five levels, each level asked for its type.
     * Expected: every level resolves to the type notation of `TypeA`, whose builtin type is `INTEGER`, and the chain
     * has one more member per level.
     */
    fun testFiveLevelsResolveToInteger() {
        configure(chain("INTEGER", 5))
        val root = notationOf("TypeA")
        for ((index, name) in listOf("TypeA", "TypeB", "TypeC", "TypeD", "TypeE").withIndex()) {
            val resolved = AsnTypeResolver.resolve(notationOf(name))
            assertEquals(name, AsnTypeStatus.RESOLVED, resolved.status)
            assertSame(name, root, resolved.target)
            assertEquals(name, index + 1, resolved.chain.size)
            assertEquals(name, AsnBuiltinType.INTEGER, AsnTypeResolver.builtinTypeOf(notationOf(name)))
        }
    }

    /**
     * Use case: the same five levels over other kinds of types: enumeration, bit string, structures, lists, object
     * identifier, strings and constrained types.
     * Expected: the last level resolves to the type notation written at the first level, and its builtin type is
     * the one written there.
     */
    fun testFiveLevelsOverEveryKindOfType() {
        val kinds = mapOf(
            "ENUMERATED { red, green }" to AsnBuiltinType.ENUMERATED,
            "BIT STRING { read(0) }" to AsnBuiltinType.BIT_STRING,
            "SEQUENCE { a INTEGER }" to AsnBuiltinType.SEQUENCE,
            "SET { a INTEGER }" to AsnBuiltinType.SET,
            "CHOICE { a INTEGER }" to AsnBuiltinType.CHOICE,
            "SEQUENCE OF INTEGER" to AsnBuiltinType.SEQUENCE_OF,
            "SET OF INTEGER" to AsnBuiltinType.SET_OF,
            "OBJECT IDENTIFIER" to AsnBuiltinType.OBJECT_IDENTIFIER,
            "UTF8String" to AsnBuiltinType.UTF8_STRING,
            "INTEGER (1..5)" to AsnBuiltinType.INTEGER,
            "[APPLICATION 3] IMPLICIT BOOLEAN" to AsnBuiltinType.BOOLEAN,
        )
        for ((written, builtin) in kinds) {
            configure(chain(written, 5))
            val resolved = AsnTypeResolver.resolve(notationOf("TypeE"))
            assertEquals(written, AsnTypeStatus.RESOLVED, resolved.status)
            assertSame(written, notationOf("TypeA"), resolved.target)
            assertEquals(written, builtin, AsnTypeResolver.builtinTypeOf(notationOf("TypeE")))
        }
    }

    /**
     * Use case: a reference chain of 200 links.
     * Expected: it is followed completely without a stack overflow; the chain has 200 members.
     */
    fun testVeryLongChainIsFollowedIteratively() {
        val body = "T0 ::= INTEGER " + (1 until 200).joinToString(" ") { "T$it ::= T${it - 1}" }
        configure(body)
        val resolved = AsnTypeResolver.resolve(notationOf("T199"))
        assertEquals(AsnTypeStatus.RESOLVED, resolved.status)
        assertEquals(200, resolved.chain.size)
        assertEquals(AsnBuiltinType.INTEGER, AsnTypeResolver.builtinTypeOf(notationOf("T199")))
    }

    /**
     * Use case: a type is used in front of its declaration, the chain runs forward through the file.
     * Expected: the references resolve, the order in the file does not matter.
     */
    fun testForwardReferences() {
        configure("TypeC ::= TypeB TypeB ::= TypeA TypeA ::= INTEGER")
        assertEquals(AsnBuiltinType.INTEGER, AsnTypeResolver.builtinTypeOf(notationOf("TypeC")))
        assertEquals(3, AsnTypeResolver.resolve(notationOf("TypeC")).chain.size)
    }

    /**
     * Use case: `A ::= B` and `B ::= A`, a type naming itself, and a longer ring.
     * Expected: the status is a cycle, no builtin type is found, nothing loops forever.
     */
    fun testCycles() {
        for (body in listOf("A ::= B B ::= A", "A ::= A", "A ::= B B ::= C C ::= D D ::= E E ::= A")) {
            configure(body)
            val resolved = AsnTypeResolver.resolve(notationOf("A"))
            assertEquals(body, AsnTypeStatus.CYCLE, resolved.status)
            assertNull(body, AsnTypeResolver.builtinTypeOf(notationOf("A")))
            assertSame(body, notationOf("A"), AsnTypeResolver.effective(notationOf("A")))
        }
    }

    /**
     * Use case: a chain that ends in a name no type assignment declares.
     * Expected: the status is unresolved, the target is the last member visited.
     */
    fun testUnresolvedEnd() {
        configure("A ::= B B ::= Missing")
        val resolved = AsnTypeResolver.resolve(notationOf("A"))
        assertEquals(AsnTypeStatus.UNRESOLVED, resolved.status)
        assertSame(notationOf("B"), resolved.target)
        assertNull(AsnTypeResolver.builtinTypeOf(notationOf("A")))
    }

    /**
     * Use case: a recursive structure, `Tree ::= SEQUENCE { children SEQUENCE OF Tree }`.
     * Expected: the reference inside is no cycle of the assignment itself, the type resolves to the sequence.
     */
    fun testRecursiveStructureIsNotACycle() {
        configure("Tree ::= SEQUENCE { value INTEGER, children SEQUENCE OF Tree OPTIONAL }")
        assertEquals(AsnTypeStatus.RESOLVED, AsnTypeResolver.resolve(notationOf("Tree")).status)
        assertEquals(AsnBuiltinType.SEQUENCE, AsnTypeResolver.builtinTypeOf(notationOf("Tree")))
    }

    /**
     * Use case: the written type of notations, a builtin phrase and a reference.
     * Expected: a builtin phrase is returned as written, a reference as its name, nothing written as empty text.
     */
    fun testWrittenType() {
        configure("A ::= SEQUENCE OF INTEGER B ::= A")
        assertEquals("SEQUENCE OF", AsnTypeResolver.writtenTypeOf(notationOf("A")))
        assertEquals("A", AsnTypeResolver.writtenTypeOf(notationOf("B")))
    }

    /**
     * Use case: constraints written on several levels of a chain.
     * Expected: the constraints of all members are returned, the ones of the asked type first.
     */
    fun testConstraintsAlongChain() {
        configure("A ::= INTEGER (0..100) B ::= A (1..50) C ::= B (2..10)")
        assertEquals(
            listOf("(2..10)", "(1..50)", "(0..100)"),
            AsnTypeResolver.constraintsAlongChain(notationOf("C")).map { it.text },
        )
        assertEquals(1, AsnTypeResolver.constraintsAlongChain(notationOf("A")).size)
    }

    /**
     * Use case: the text is changed after a chain was resolved, so the chain gets a new end and a cycle.
     * Expected: the cached result is dropped on every change and the new text is resolved.
     */
    fun testCacheIsDroppedOnChange() {
        configure("A ::= INTEGER B ::= A")
        assertEquals(AsnBuiltinType.INTEGER, AsnTypeResolver.builtinTypeOf(notationOf("B")))

        WriteCommandAction.runWriteCommandAction(project) {
            val document = myFixture.editor.document
            val offset = document.text.indexOf("INTEGER")
            document.replaceString(offset, offset + "INTEGER".length, "BOOLEAN")
        }
        com.intellij.psi.PsiDocumentManager.getInstance(project).commitAllDocuments()
        assertEquals(AsnBuiltinType.BOOLEAN, AsnTypeResolver.builtinTypeOf(notationOf("B")))

        WriteCommandAction.runWriteCommandAction(project) {
            val document = myFixture.editor.document
            val offset = document.text.indexOf("BOOLEAN")
            document.replaceString(offset, offset + "BOOLEAN".length, "B")
        }
        com.intellij.psi.PsiDocumentManager.getInstance(project).commitAllDocuments()
        assertEquals(AsnTypeStatus.CYCLE, AsnTypeResolver.resolve(notationOf("B")).status)
    }

    /**
     * Use case: the support object looks up type assignments by name.
     * Expected: the first one of a name wins, a missing name is `null`, the name of every assignment is found.
     */
    fun testSupportLookup() {
        configure("A ::= INTEGER B ::= BOOLEAN A ::= NULL")
        val body = checkNotNull(typeAssignments().first().parent)
        assertEquals(listOf("A", "B", "A"), AsnTypeAssignmentSupport.typeAssignmentsOf(body).map { AsnTypeAssignmentSupport.nameOf(it) })
        assertSame(typeAssignments().first(), AsnTypeAssignmentSupport.typeAssignmentByName(body, "A"))
        assertNull(AsnTypeAssignmentSupport.typeAssignmentByName(body, "C"))
    }

    /**
     * Use case: a type notation without anything written, e.g. `A ::=` while typing.
     * Expected: no exception, the written type is empty and nothing resolves.
     */
    fun testIncompleteTypeNotation() {
        for (body in listOf("A ::=", "A ::= B", "A ::= SEQUENCE {", "A ::= [0")) {
            configure(body)
            for (assignment in typeAssignments()) {
                val notation = AsnTypeAssignmentSupport.typeNotationOf(assignment) ?: continue
                AsnTypeResolver.resolve(notation)
                AsnTypeResolver.effective(notation)
                AsnTypeResolver.builtinTypeOf(notation)
                AsnTypeResolver.writtenTypeOf(notation)
            }
        }
    }

    /**
     * Use case: `TypeA ::= Op.&id` names a value field declared as `&id INTEGER` (X.681 clause 9.4).
     * Expected: the chain is followed into the field's own type notation, whose builtin type is `INTEGER`.
     */
    fun testObjectClassFieldTypeOfValueFieldFollowsItsDeclaredType() {
        configure("Op ::= CLASS { &id INTEGER } TypeA ::= Op.&id")
        val resolved = AsnTypeResolver.resolve(notationOf("TypeA"))
        assertEquals(AsnTypeStatus.RESOLVED, resolved.status)
        assertEquals(AsnBuiltinType.INTEGER, AsnTypeResolver.builtinTypeOf(notationOf("TypeA")))
    }

    /**
     * Use case: `TypeA ::= Op.&Argument` names a type field (X.681 clause 9.4), an open type with no type of its own.
     * Expected: the chain ends where it stands, same as a type written out; no builtin type is found.
     */
    fun testObjectClassFieldTypeOfTypeFieldIsNotFollowed() {
        configure("Op ::= CLASS { &Argument } TypeA ::= Op.&Argument")
        val resolved = AsnTypeResolver.resolve(notationOf("TypeA"))
        assertEquals(AsnTypeStatus.RESOLVED, resolved.status)
        assertSame(notationOf("TypeA"), resolved.target)
        assertNull(AsnTypeResolver.builtinTypeOf(notationOf("TypeA")))
    }

    /**
     * Use case: `TypeA ::= Missing.&id` names an unknown class, `TypeB ::= Op.&nope` an unknown field of a known one.
     * Expected: neither is followed, no exception, no builtin type is found.
     */
    fun testObjectClassFieldTypeOfUnknownClassOrFieldIsNotFollowed() {
        configure("Op ::= CLASS { &id INTEGER } TypeA ::= Missing.&id TypeB ::= Op.&nope")
        for (name in listOf("TypeA", "TypeB")) {
            val resolved = AsnTypeResolver.resolve(notationOf(name))
            assertEquals(name, AsnTypeStatus.RESOLVED, resolved.status)
            assertNull(name, AsnTypeResolver.builtinTypeOf(notationOf(name)))
        }
    }

    /**
     * Use case: `Outer.&x` names a value field whose own declared type is itself `Inner.&id`, a value field of
     * another class declared as `&id INTEGER`.
     * Expected: the chain is followed through both value fields down to `INTEGER`.
     */
    fun testObjectClassFieldTypeChainsThroughAnotherValueField() {
        configure("Inner ::= CLASS { &id INTEGER } Outer ::= CLASS { &x Inner.&id } TypeA ::= Outer.&x")
        assertEquals(AsnBuiltinType.INTEGER, AsnTypeResolver.builtinTypeOf(notationOf("TypeA")))
    }
}
