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

import com.intellij.lang.ASTNode
import com.intellij.psi.PsiErrorElement
import com.intellij.psi.PsiFileFactory
import com.intellij.psi.impl.DebugUtil
import com.intellij.psi.tree.IElementType
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnValueAssignment

/**
 * Error tolerance tests (see skill `parser` (`.claude/skills/parser/SKILL.md`)): whatever text is in the editor while the user is
 * typing, parsing never fails and the tree always covers the whole text.
 */
class AsnParserRobustnessTest : BasePlatformTestCase() {
    private fun assertParsesCompletely(text: String) {
        val file = PsiFileFactory.getInstance(project).createFileFromText("test.asn", AsnFileType, text)
        assertEquals("Tree does not cover the text: '$text'", text, file.text)
        assertEquals(text.length, file.node.textLength)
        // Walking the whole tree must not fail either.
        assertNotNull(DebugUtil.psiToString(file, false, false))
    }

    private fun count(node: ASTNode, type: IElementType): Int =
        (if (node.elementType == type) 1 else 0) + node.getChildren(null).sumOf { count(it, type) }

    /**
     * Use case: the user types a complete module header character by character.
     * Expected: every single prefix parses without exception and the tree covers exactly that prefix.
     */
    fun testEveryPrefixOfCompleteHeader() {
        val text = "My-Module { iso(1) identified-organization(3) dod(6) 1 } DEFINITIONS XER INSTRUCTIONS " +
                "AUTOMATIC TAGS EXTENSIBILITY IMPLIED ::= BEGIN Foo ::= INTEGER /* c /* n */ */ -- l\nEND"
        for (length in 0..text.length) {
            assertParsesCompletely(text.substring(0, length))
        }
    }

    /**
     * Use case: every suffix of the same header, which is what remains when the start is deleted.
     * Expected: no exception, the whole text is covered.
     */
    fun testEverySuffixOfCompleteHeader() {
        val text = "My-Module { iso(1) 3 } DEFINITIONS IMPLICIT TAGS ::= BEGIN END"
        for (start in 0..text.length) {
            assertParsesCompletely(text.substring(start))
        }
    }

    /**
     * Use case: unusual files: empty, only whitespace, only a comment, only braces, only keywords, text ending
     * inside a comment, binary-like characters, lone or broken tag brackets.
     * Expected: no exception, the whole text is covered.
     */
    fun testUnusualFiles() {
        listOf(
            "", " ", "\n\n", "-- only a comment", "/* only a comment */", "/* open", "{", "}", "{ {", "( ) ) (",
            "DEFINITIONS", "BEGIN END", "::=", "::", ":", "END END END", "1 2 3", "a b c", "A", "A {",
            "A { 1", "A { 1 }", "A { iso(", "A { iso(1", "A DEFINITIONS XER", "A DEFINITIONS XER INSTRUCTIONS",
            "A DEFINITIONS ::= BEGIN /*", "\u0000\u0001§☃", "😀", "\r\n\t\u000B\u000C",
            "[", "]", "[]", "[[0]]", "[APPLICATION", "A DEFINITIONS ::= BEGIN [ END", "A DEFINITIONS ::= BEGIN x [0] /* open",
            "A DEFINITIONS ::= BEGIN x [0] -- line", "A DEFINITIONS ::= BEGIN x [ /* c */ 0 ] INTEGER ::= 1 END",
        ).forEach { assertParsesCompletely(it) }
    }

    /**
     * Use case: a bracket or the value of an assignment was just deleted, while a complete assignment follows it.
     * Expected: the assignment behind is still recognised as one of its own, whatever is missing in front of it.
     */
    fun testMissingPartKeepsNextAssignment() {
        val valueAssignments = listOf(
            "a INTEGER ::=", "a [0 INTEGER ::= 1", "a SEQUENCE { } ::= {", "a SEQUENCE OF INTEGER ::= { 1, 2",
            "a SEQUENCE OF ENUMERATED { x, y } ::= { x, y", "a BIT STRING { x(0) } ::= { x", "a OBJECT IDENTIFIER ::= { 1 2",
            "T ::= INTEGER (1..2", "T ::= SEQUENCE { x INTEGER, y BOOLEAN", "T ::= CLASS {", "T ::= CLASS { &x INTEGER } WITH SYNTAX { X &x",
        )
        for (start in valueAssignments) {
            for (next in listOf("next INTEGER ::= 5", "next [1] INTEGER (0..9) ::= 5", "next Other ::= { x 1, y TRUE }")) {
                val text = "M DEFINITIONS ::= BEGIN\n$start\n$next\nEND"
                val file = PsiFileFactory.getInstance(project).createFileFromText("test.asn", AsnFileType, text)
                val names = PsiTreeUtil.findChildrenOfType(file, AsnValueAssignment::class.java).map { it.node.firstChildNode.text }
                assertTrue("Next assignment lost, found $names in '$text'", "next" in names)
                assertEquals(text, file.text)
            }
        }
    }

    /**
     * Use case: a type assignment that only names another type is followed by a further one whose type is not typed yet
     * (`Grade ::= Level`, `Mark ::=`).
     * Expected: the first one keeps its type; only the second one is reported as incomplete.
     */
    fun testUnfinishedTypeAssignmentKeepsPreviousType() {
        val text = "M DEFINITIONS ::= BEGIN\nLevel ::= INTEGER\nGrade ::= Level\nMark ::="
        val file = PsiFileFactory.getInstance(project).createFileFromText("test.asn", AsnFileType, text)
        assertEquals(3, count(file.node, AsnTypes.TYPE_ASSIGNMENT))
        val errors = PsiTreeUtil.findChildrenOfType(file, PsiErrorElement::class.java)
        assertTrue(errors.joinToString { "${it.errorDescription} at ${it.textOffset}" }, errors.all { it.textOffset >= text.indexOf("Mark") })
    }

    /**
     * Use case: one character of `::= CLASS` is missing, because the declaration of a class is just being edited.
     * Expected: the object and the object set of the class behind it are still parsed as such.
     */
    fun testEditedClassKeepsItsObjects() {
        val declaration = "::= CLASS"
        for (offset in declaration.indices.filter { declaration[it] != ' ' }) {
            val text = "M DEFINITIONS ::= BEGIN\nOP ${declaration.removeRange(offset, offset + 1)} { &code INTEGER }\n" +
                    "one OP ::= { &code 1 }\nOps OP ::= { one | one }\nEND"
            val file = PsiFileFactory.getInstance(project).createFileFromText("test.asn", AsnFileType, text)
            assertEquals(text, 1, count(file.node, AsnTypes.OBJECT_ASSIGNMENT))
            assertEquals(text, 1, count(file.node, AsnTypes.OBJECT_SET_ASSIGNMENT))
        }
    }

    /**
     * Use case: a module without `END` is followed by a second module.
     * Expected: parsing neither fails nor loses text.
     */
    fun testMissingEndBeforeNextModule() {
        assertParsesCompletely("A DEFINITIONS ::= BEGIN\nB DEFINITIONS ::= BEGIN END")
    }

    /**
     * Use case: the user types a value assignment of an object identifier character by character.
     * Expected: every single prefix parses without exception and the tree covers exactly that prefix.
     */
    fun testEveryPrefixOfValueAssignment() {
        val text = "M DEFINITIONS ::= BEGIN myOid OBJECT IDENTIFIER ::= { iso(1) 3 6 } END"
        for (length in 0..text.length) {
            assertParsesCompletely(text.substring(0, length))
        }
    }

    /**
     * Use case: the user types a value assignment of an object identifier and then deletes it from the front.
     * Expected: every single suffix parses without exception and the tree covers exactly that suffix.
     */
    fun testEverySuffixOfValueAssignment() {
        val text = "M DEFINITIONS ::= BEGIN myOid OBJECT IDENTIFIER ::= { iso(1) 3 6 } END"
        for (start in 0..text.length) {
            assertParsesCompletely(text.substring(start))
        }
    }

    /**
     * Use case: a value assignment that is missing its type, its `::=` or its value.
     * Expected: no exception, the whole text is covered.
     */
    fun testIncompleteValueAssignments() {
        listOf(
            "M DEFINITIONS ::= BEGIN x",
            "M DEFINITIONS ::= BEGIN x END",
            "M DEFINITIONS ::= BEGIN x OBJECT",
            "M DEFINITIONS ::= BEGIN x OBJECT IDENTIFIER",
            "M DEFINITIONS ::= BEGIN x OBJECT IDENTIFIER ::=",
            "M DEFINITIONS ::= BEGIN x OBJECT IDENTIFIER ::= {",
            "M DEFINITIONS ::= BEGIN x OBJECT IDENTIFIER ::= { iso(1",
        ).forEach { assertParsesCompletely(it) }
    }

    /**
     * Use case: the user types a value assignment of a number character by character.
     * Expected: every single prefix and suffix parses without exception.
     */
    fun testEveryPrefixAndSuffixOfNumberValueAssignment() {
        val text = "M DEFINITIONS ::= BEGIN x REAL ::= -3.14e10 END"
        for (length in 0..text.length) {
            assertParsesCompletely(text.substring(0, length))
        }
        for (start in 0..text.length) {
            assertParsesCompletely(text.substring(start))
        }
    }

    /**
     * Use case: the user types a value assignment of a string character by character, including the escaped
     * quote.
     * Expected: every single prefix and suffix parses without exception.
     */
    fun testEveryPrefixAndSuffixOfStringValueAssignment() {
        val text = "M DEFINITIONS ::= BEGIN x UTF8String ::= \"a\"\"b\" END"
        for (length in 0..text.length) {
            assertParsesCompletely(text.substring(0, length))
        }
        for (start in 0..text.length) {
            assertParsesCompletely(text.substring(start))
        }
    }

    /**
     * Use case: the user types a value assignment of a bit string character by character.
     * Expected: every single prefix and suffix parses without exception.
     */
    fun testEveryPrefixAndSuffixOfBinaryValueAssignment() {
        val text = "M DEFINITIONS ::= BEGIN x BIT STRING ::= '101'B END"
        for (length in 0..text.length) {
            assertParsesCompletely(text.substring(0, length))
        }
        for (start in 0..text.length) {
            assertParsesCompletely(text.substring(start))
        }
    }

    /**
     * Use case: a string value whose closing quote is missing, so the string runs to the end of the input.
     * Expected: no exception, the whole text is covered.
     */
    fun testUnterminatedString() {
        assertParsesCompletely("M DEFINITIONS ::= BEGIN x UTF8String ::= \"open END")
    }

    /**
     * Use case: a bit string value whose closing quote (with its "B"/"H" suffix) is missing, so it runs to the
     * end of the input.
     * Expected: no exception, the whole text is covered.
     */
    fun testUnterminatedBinaryString() {
        assertParsesCompletely("M DEFINITIONS ::= BEGIN x BIT STRING ::= '101 END")
    }

    /**
     * Use case: the user types a `BIT STRING` value assignment with a named bit list on the type and a named bit
     * value list character by character.
     * Expected: every single prefix and suffix parses without exception.
     */
    fun testEveryPrefixAndSuffixOfNamedBitValueAssignment() {
        val text = "M DEFINITIONS ::= BEGIN flags BIT STRING { urgent(0), active(1) } ::= { urgent, active } END"
        for (length in 0..text.length) {
            assertParsesCompletely(text.substring(0, length))
        }
        for (start in 0..text.length) {
            assertParsesCompletely(text.substring(start))
        }
    }

    /**
     * Use case: a named bit list or a named bit value list that is missing its closing brace, a bit number, or
     * the whole list.
     * Expected: no exception, the whole text is covered.
     */
    fun testIncompleteNamedBitList() {
        listOf(
            "M DEFINITIONS ::= BEGIN flags BIT STRING {",
            "M DEFINITIONS ::= BEGIN flags BIT STRING { urgent",
            "M DEFINITIONS ::= BEGIN flags BIT STRING { urgent(",
            "M DEFINITIONS ::= BEGIN flags BIT STRING { urgent(0",
            "M DEFINITIONS ::= BEGIN flags BIT STRING { urgent(0)",
            "M DEFINITIONS ::= BEGIN flags BIT STRING { urgent(0), ",
            "M DEFINITIONS ::= BEGIN flags BIT STRING { urgent(0) } ::=",
            "M DEFINITIONS ::= BEGIN flags BIT STRING { urgent(0) } ::= {",
            "M DEFINITIONS ::= BEGIN flags BIT STRING { urgent(0) } ::= { urgent,",
        ).forEach { assertParsesCompletely(it) }
    }

    /**
     * Use case: the user types an `ENUMERATED` value assignment with a mix of items with and without an explicit
     * value character by character.
     * Expected: every single prefix and suffix parses without exception.
     */
    fun testEveryPrefixAndSuffixOfEnumeratedValueAssignment() {
        val text = "M DEFINITIONS ::= BEGIN flag ENUMERATED { yes(1), no } ::= no END"
        for (length in 0..text.length) {
            assertParsesCompletely(text.substring(0, length))
        }
        for (start in 0..text.length) {
            assertParsesCompletely(text.substring(start))
        }
    }

    /**
     * Use case: an enumeration item list that is missing its closing brace, an item's value, or the whole list.
     * Expected: no exception, the whole text is covered.
     */
    fun testIncompleteEnumerationItemList() {
        listOf(
            "M DEFINITIONS ::= BEGIN flag ENUMERATED {",
            "M DEFINITIONS ::= BEGIN flag ENUMERATED { yes",
            "M DEFINITIONS ::= BEGIN flag ENUMERATED { yes(",
            "M DEFINITIONS ::= BEGIN flag ENUMERATED { yes(1",
            "M DEFINITIONS ::= BEGIN flag ENUMERATED { yes(1)",
            "M DEFINITIONS ::= BEGIN flag ENUMERATED { yes(1), ",
            "M DEFINITIONS ::= BEGIN flag ENUMERATED { yes(1) } ::=",
        ).forEach { assertParsesCompletely(it) }
    }

    /**
     * Use case: the user types tagged value assignments character by character (every tag class, both modes, a
     * referenced and a negative number, nested tags, tags of components and of a collection element), and deletes
     * them from the start.
     * Expected: every prefix and every suffix parses without exception and the tree covers the whole text.
     */
    fun testEveryPrefixAndSuffixOfTaggedValueAssignment() {
        val text = "M DEFINITIONS AUTOMATIC TAGS ::= BEGIN n INTEGER ::= 1 x [APPLICATION 5] IMPLICIT [n] EXPLICIT " +
            "SEQUENCE { a [0] INTEGER, b [PRIVATE -1] BOOLEAN OPTIONAL } ::= { a 1 } " +
            "y SEQUENCE OF [UNIVERSAL 2] INTEGER (0..9) ::= { } END"
        for (length in 0..text.length) {
            assertParsesCompletely(text.substring(0, length))
        }
        for (start in 0..text.length) {
            assertParsesCompletely(text.substring(start))
        }
    }

    /**
     * Use case: a broken tag (opening bracket only, no number, no closing bracket) in front of a type, followed by
     * another, well formed value assignment in the same module.
     * Expected: no exception, the whole text is covered, and the value assignment behind it still parses as its own
     * `valueAssignment`.
     */
    fun testBrokenTagDoesNotBreakRestOfModule() {
        for (tag in listOf("[", "[0", "[]", "[APPLICATION]", "[APPLICATION 1 IMPLICIT")) {
            val text = "M DEFINITIONS ::= BEGIN x $tag INTEGER ::= 1 y INTEGER ::= 3 END"
            assertParsesCompletely(text)
            val file = PsiFileFactory.getInstance(project).createFileFromText("test.asn", AsnFileType, text)
            assertEquals(text, 2, count(file.node, AsnTypes.VALUE_ASSIGNMENT))
        }
    }

    /**
     * Use case: a `SEQUENCE` component list that is missing the comma between two of its components, followed
     * by another, well formed value assignment in the same module.
     * Expected: no exception, the whole text is covered, and the value assignment behind the broken component
     * list still parses as its own `valueAssignment` instead of being swallowed as unrelated junk - the
     * regression this change fixes (a missing `,` used to desync everything behind it).
     */
    fun testMissingCommaInComponentListDoesNotBreakRestOfModule() {
        val text = "M DEFINITIONS ::= BEGIN x SEQUENCE { a INTEGER b INTEGER } ::= { a 1, b 2 } y INTEGER ::= 3 END"
        assertParsesCompletely(text)
        val file = PsiFileFactory.getInstance(project).createFileFromText("test.asn", AsnFileType, text)
        assertEquals(2, count(file.node, AsnTypes.VALUE_ASSIGNMENT))
    }

    /**
     * Use case: a `SEQUENCE`/`SET` value (`namedValueList`) with a superfluous trailing comma before its
     * closing brace, followed by another, well formed value assignment in the same module.
     * Expected: no exception, the whole text is covered, and the following value assignment still parses as
     * its own `valueAssignment` instead of being swallowed as unrelated junk.
     */
    fun testTrailingCommaInNamedValueListDoesNotBreakRestOfModule() {
        val text = "M DEFINITIONS ::= BEGIN x SEQUENCE { a INTEGER } ::= { a 1, } y INTEGER ::= 3 END"
        assertParsesCompletely(text)
        val file = PsiFileFactory.getInstance(project).createFileFromText("test.asn", AsnFileType, text)
        assertEquals(2, count(file.node, AsnTypes.VALUE_ASSIGNMENT))
    }
}
