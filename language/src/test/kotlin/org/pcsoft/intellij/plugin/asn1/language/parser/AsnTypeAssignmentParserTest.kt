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

package org.pcsoft.intellij.plugin.asn1.language.parser

import com.intellij.psi.PsiFile
import com.intellij.psi.PsiFileFactory
import com.intellij.psi.tree.IElementType
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Tests for the module body as a sequence of type assignments (ITU-T X.680, clause 16.1): `Name ::= Type`. The type
 * of a type assignment is the same `typeNotation` the type of a value assignment uses, there is no second type
 * parser. Includes the error tolerance rules of skill `parser` (`.claude/skills/parser/SKILL.md`): every prefix and suffix of a complete
 * example parses without exception and the tree covers the whole text.
 */
class AsnTypeAssignmentParserTest : BasePlatformTestCase() {
    private fun module(body: String) = "M DEFINITIONS ::= BEGIN $body END"

    private fun parse(text: String): PsiFile =
        PsiFileFactory.getInstance(project).createFileFromText("test.asn", AsnFileType, text)

    private fun count(file: PsiFile, type: IElementType): Int =
        PsiTreeUtil.collectElements(file) { it.node?.elementType == type }.size

    private fun assertValid(text: String) {
        val file = parse(text)
        assertEquals(text, file.text)
        assertFalse("Unexpected error in: $text", PsiTreeUtil.hasErrorElements(file))
    }

    private fun assertBroken(text: String) {
        val file = parse(text)
        assertEquals(text, file.text)
        assertTrue("Error expected in: $text", PsiTreeUtil.hasErrorElements(file))
    }

    private fun assertCovered(text: String) {
        val file = parse(text)
        assertEquals("Tree does not cover the text: '$text'", text, file.text)
        assertEquals(text.length, file.node.textLength)
    }

    /**
     * Use case: a type assignment of a simple builtin type.
     * Expected: no error, one type assignment with one type notation and without any value assignment.
     */
    fun testSimpleTypeAssignment() {
        val text = module("Level ::= INTEGER")
        assertValid(text)
        val file = parse(text)
        assertEquals(1, count(file, AsnTypes.TYPE_ASSIGNMENT))
        assertEquals(0, count(file, AsnTypes.VALUE_ASSIGNMENT))
        assertEquals(1, count(file, AsnTypes.TYPE_NOTATION))
    }

    /**
     * Use case: a type assignment of every kind of builtin type, the same types a value assignment accepts.
     * Expected: no error for any of them.
     */
    fun testEveryKindOfType() {
        listOf(
            "A ::= BOOLEAN", "A ::= INTEGER", "A ::= REAL", "A ::= NULL", "A ::= UTF8String",
            "A ::= OCTET STRING", "A ::= BIT STRING", "A ::= BIT STRING { read(0), write(1) }",
            "A ::= OBJECT IDENTIFIER", "A ::= ENUMERATED { red, green(5) }",
            "A ::= SEQUENCE { a INTEGER, b BOOLEAN OPTIONAL, c UTF8String DEFAULT \"x\" }",
            "A ::= SET { a INTEGER, b BOOLEAN }", "A ::= CHOICE { a INTEGER, b BOOLEAN }",
            "A ::= SEQUENCE OF INTEGER", "A ::= SET OF item INTEGER", "A ::= SEQUENCE OF SEQUENCE { a INTEGER }",
            "A ::= INTEGER (0..9)", "A ::= UTF8String (SIZE (1..5))", "A ::= [0] INTEGER",
            "A ::= [APPLICATION 3] IMPLICIT INTEGER", "A ::= [1] EXPLICIT [2] BOOLEAN",
        ).forEach { assertValid(module(it)) }
    }

    /**
     * Use case: a type assignment that names another type assignment, in front and behind its declaration.
     * Expected: no error, the name is a `definedType` of its own and not part of a builtin phrase.
     */
    fun testReferenceToTypeAssignment() {
        val text = module("A ::= INTEGER B ::= A C ::= D D ::= B")
        assertValid(text)
        val file = parse(text)
        assertEquals(4, count(file, AsnTypes.TYPE_ASSIGNMENT))
        assertEquals(3, count(file, AsnTypes.DEFINED_TYPE))
    }

    /**
     * Use case: the demonstration chain of five levels written without any separator between the assignments.
     * Expected: no error, five type assignments and four references.
     */
    fun testFiveLevelsWithoutSeparator() {
        val text = module("TypeA ::= INTEGER TypeB ::= TypeA TypeC ::= TypeB TypeD ::= TypeC TypeE ::= TypeD")
        assertValid(text)
        val file = parse(text)
        assertEquals(5, count(file, AsnTypes.TYPE_ASSIGNMENT))
        assertEquals(4, count(file, AsnTypes.DEFINED_TYPE))
    }

    /**
     * Use case: a type reference as component type, element type, and behind a tag.
     * Expected: no error, every reference is a `definedType`.
     */
    fun testReferenceInsideStructures() {
        val text = module(
            "L ::= INTEGER P ::= SEQUENCE { a L, b L OPTIONAL, c L DEFAULT 1 } " +
                "Q ::= SEQUENCE OF L R ::= SET OF e L S ::= [3] L T ::= CHOICE { a L, b P }",
        )
        assertValid(text)
        assertEquals(8, count(parse(text), AsnTypes.DEFINED_TYPE))
    }

    /**
     * Use case: a value assignment and a type assignment follow each other in both orders.
     * Expected: no error, the next assignment is not swallowed into the type of the previous one.
     */
    fun testMixedWithValueAssignments() {
        val text = module("Level ::= INTEGER x Level ::= 1 y INTEGER ::= 2 Mark ::= Level z Mark ::= 3")
        assertValid(text)
        val file = parse(text)
        assertEquals(2, count(file, AsnTypes.TYPE_ASSIGNMENT))
        assertEquals(3, count(file, AsnTypes.VALUE_ASSIGNMENT))
    }

    /**
     * Use case: a value of a type that is only named, as list, named list, choice and enumeration item.
     * Expected: the values are real value notations, not junk, and the file is valid.
     */
    fun testValuesOfNamedTypes() {
        assertValid(
            module(
                "L ::= SEQUENCE OF INTEGER P ::= SEQUENCE { a INTEGER } C ::= CHOICE { a INTEGER } " +
                    "E ::= ENUMERATED { red } a L ::= { 1, 2 } b P ::= { a 1 } c C ::= a: 1 d E ::= red",
            ),
        )
    }

    /**
     * Use case: a type assignment whose name is a builtin type word or starts with a lower case letter.
     * Expected: the file still parses completely, whatever the tree makes of the words.
     */
    fun testNamesThatAreNotTypeNames() {
        assertCovered(module("INTEGER ::= INTEGER"))
        assertCovered(module("a ::= INTEGER"))
    }

    /**
     * Use case: type assignments that are missing parts.
     * Expected: no exception, the whole text is covered and the broken ones contain an error.
     */
    fun testIncompleteTypeAssignments() {
        listOf(
            "A", "A ::=", "A ::= SEQUENCE", "A ::= SEQUENCE {", "A ::= SEQUENCE { a", "A ::= SEQUENCE { a INTEGER",
            "A ::= SEQUENCE OF", "A ::= [", "A ::= [0", "A ::= [0]", "A ::= INTEGER (", "A ::= INTEGER (0..", "A ::= B ::=",
        ).forEach { assertCovered(module(it)); assertCovered("M DEFINITIONS ::= BEGIN $it") }
        assertBroken(module("A ::="))
        assertBroken(module("A ::= SEQUENCE {"))
    }

    /**
     * Use case: one broken type assignment in front of a good one.
     * Expected: the good one is still a type assignment of its own, the broken one does not swallow it.
     */
    fun testBrokenAssignmentDoesNotSwallowNext() {
        val file = parse(module("A ::= SEQUENCE { a B ::= INTEGER"))
        assertTrue(count(file, AsnTypes.TYPE_ASSIGNMENT) >= 2)
    }

    /**
     * Use case: the user types a module with type assignments character by character.
     * Expected: every single prefix parses without exception and the tree covers exactly that prefix.
     */
    fun testEveryPrefix() {
        val text = module(
            "Level ::= INTEGER (0..9) Mark ::= Level P ::= SEQUENCE { a Mark OPTIONAL, b [0] Level } " +
                "L ::= SEQUENCE OF Mark x P ::= { a 1 } E ::= ENUMERATED { red, green(2) } F ::= BIT STRING { r(0) }",
        )
        for (length in 0..text.length) assertCovered(text.substring(0, length))
    }

    /**
     * Use case: the user deletes the same text from the front.
     * Expected: every single suffix parses without exception and the tree covers exactly that suffix.
     */
    fun testEverySuffix() {
        val text = module("Level ::= INTEGER (0..9) Mark ::= Level P ::= SEQUENCE { a Mark OPTIONAL } x P ::= { a 1 }")
        for (start in 0..text.length) assertCovered(text.substring(start))
    }

    /**
     * Use case: an empty file, a file with only a comment, an opening brace only and text ending inside a comment,
     * each also behind a type assignment.
     * Expected: no exception, the whole text is covered.
     */
    fun testSpecialInputs() {
        listOf(
            "", "-- comment", "/* open", "{", "A ::=", "A ::= -- c", "A ::= INTEGER /* open", "A ::= {",
            "M DEFINITIONS ::= BEGIN A ::= INTEGER /* open", "M DEFINITIONS ::= BEGIN A ::= {",
            "M DEFINITIONS ::= BEGIN A ::= -- comment only",
        ).forEach(::assertCovered)
    }

    /**
     * Use case: self reference and cycles written by the user.
     * Expected: the parser accepts them (the annotator reports them), the tree is complete.
     */
    fun testCyclesParse() {
        assertValid(module("A ::= A"))
        assertValid(module("A ::= B B ::= A"))
        assertValid(module("A ::= SEQUENCE OF A"))
    }
}
