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

import com.intellij.psi.PsiElement
import com.intellij.psi.PsiErrorElement
import com.intellij.psi.PsiFile
import com.intellij.psi.tree.IElementType
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.PluginBundle
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Tests for the parsing of constraints (ITU-T X.680, clauses 49 to 53, and X.682), complete and incomplete.
 */
class AsnConstraintParserTest : BasePlatformTestCase() {
    private fun module(body: String) = "M DEFINITIONS ::= BEGIN $body END"

    private fun parse(text: String): PsiFile = myFixture.configureByText("test.asn", text)

    private fun elements(root: PsiElement, type: IElementType): List<PsiElement> =
        PsiTreeUtil.collectElements(root) { it.node?.elementType == type }.toList()

    private fun errors(file: PsiFile): List<String> =
        PsiTreeUtil.findChildrenOfType(file, PsiErrorElement::class.java).map { it.errorDescription }

    private fun assertParses(body: String): PsiFile {
        val file = parse(module(body))
        assertEquals(body, emptyList<String>(), errors(file))
        assertEquals(body, 1, elements(file, AsnTypes.MODULE_DEFINITION).size)
        return file
    }

    /**
     * Use case: constraints behind types of every shape, including types the constraint does not fit.
     * Expected: no parser error, the parser accepts every constraint behind every type.
     */
    fun testEveryConstraintIsAcceptedBehindEveryType() {
        val types = listOf(
            "BOOLEAN", "INTEGER", "OBJECT IDENTIFIER", "NULL", "UTF8String", "BIT STRING { a(0) }",
            "ENUMERATED { a, b }", "SEQUENCE { a INTEGER }", "CHOICE { a INTEGER }", "SEQUENCE OF INTEGER",
        )
        val constraints = listOf(
            "(1)", "(0..1)", "(SIZE (1))", "(FROM (\"a\"))", "(PATTERN \"a\")", "(SETTINGS \"Basic=Date\")",
            "(WITH COMPONENT (1))", "(WITH COMPONENTS { a PRESENT })", "(CONTAINING INTEGER)",
            "(CONSTRAINED BY { })", "(INCLUDES INTEGER)",
        )
        for (type in types) {
            for (constraint in constraints) {
                assertParses("x SEQUENCE { y $type $constraint } ::= { }")
            }
        }
    }

    /**
     * Use case: the set operators and their precedence.
     * Expected: one union of two intersections, the exclusion belongs to the element in front of it.
     */
    fun testSetArithmetic() {
        val file = assertParses("x INTEGER (1 ^ 2 EXCEPT 3 | 4) ::= 1")

        assertEquals(2, elements(file, AsnTypes.INTERSECTIONS).size)
        assertEquals(3, elements(file, AsnTypes.INTERSECTION_ELEMENTS).size)
        assertEquals(1, elements(file, AsnTypes.EXCLUSIONS).size)
    }

    /**
     * Use case: value ranges with open ends and both markers for excluded ends.
     * Expected: no parser error, one range each.
     */
    fun testValueRanges() {
        val file = assertParses("x INTEGER (MIN..MAX | 1<..2 | 3..<4 | 5<..<6 | -7..-6) ::= 1")

        assertEquals(5, elements(file, AsnTypes.VALUE_RANGE).size)
    }

    /**
     * Use case: a constraint of a collection in front of `OF`, and one of its element behind the element type.
     * Expected: the first belongs to the collection, the second to the element type.
     */
    fun testCollectionConstraints() {
        val file = assertParses("x SEQUENCE SIZE (2) OF INTEGER (0..9) ::= { 1, 2 } y SET (SIZE (1)) OF INTEGER ::= { 1 }")

        val outer = elements(file, AsnTypes.TYPE_NOTATION).first()
        assertEquals(1, outer.children.count { it.node.elementType == AsnTypes.SIZE_CONSTRAINT })
        assertEquals(0, outer.children.count { it.node.elementType == AsnTypes.CONSTRAINT })
        assertEquals(2, elements(file, AsnTypes.VALUE_LIST).size)
    }

    /**
     * Use case: a braced value inside the constraint of a structured or collection type.
     * Expected: the constrained type decides what the braces are.
     */
    fun testBracedValuesInConstraints() {
        val file = assertParses(
            "x SEQUENCE ({ 1, 2 } | { 3 }) OF INTEGER ::= { } y SEQUENCE { a INTEGER } ({ a 1 }) ::= { a 1 }",
        )

        assertEquals(0, elements(file, AsnTypes.OBJECT_IDENTIFIER_VALUE).size)
    }

    /**
     * Use case: every construct of a constraint is cut off after each character.
     * Expected: no exception, and the tree always covers the whole text.
     */
    fun testEveryPrefixParses() {
        val text = "M DEFINITIONS ::= BEGIN x SEQUENCE SIZE (1..<2, ..., 3 ! INTEGER : 1) OF " +
                "SEQUENCE { a IA5String (FROM (\"a\"..\"z\") ^ PATTERN \"a*\") OPTIONAL } " +
                "((WITH COMPONENTS { ..., a (SIZE (1)) PRESENT }) UNION (ALL EXCEPT (INCLUDES SEQUENCE { }))) " +
                "::= { } y OCTET STRING (CONTAINING INTEGER ENCODED BY { 1 2 }) (CONSTRAINED BY { { x } }) " +
                "::= 'FF'H z TIME (SETTINGS \"Basic=Date\" | MIN<..<MAX INTERSECTION -1.5 EXCEPT PLUS-INFINITY) " +
                "::= \"x\" END"

        for (length in 0..text.length) {
            val prefix = text.substring(0, length)
            assertEquals(prefix, parse(prefix).text)
        }
        assertEquals(emptyList<String>(), errors(parse(text)))
    }

    /**
     * Use case: empty file, comment only, a lone parenthesis and a text ending inside a comment.
     * Expected: no exception, the tree covers the text.
     */
    fun testDegenerateInput() {
        for (text in listOf("", "-- (", "(", "((((", module("x INTEGER ("), "M DEFINITIONS ::= BEGIN x INTEGER (/* 1")) {
            assertEquals(text, parse(text).text)
        }
    }

    /** Every parser error of [file] with the text it covers. */
    private fun coveredErrors(file: PsiFile): List<Pair<String, String>> =
        PsiTreeUtil.findChildrenOfType(file, PsiErrorElement::class.java).map { it.errorDescription to it.text }

    private fun assertBroken(broken: String, vararg expected: Pair<String, String>) {
        val file = parse(module("$broken y INTEGER ::= 2"))

        assertEquals(broken, expected.toList(), coveredErrors(file))
        assertEquals(broken, 2, elements(file, AsnTypes.VALUE_ASSIGNMENT).size)
    }

    /**
     * Use case: superfluous input in front of the closing parenthesis, e.g. values separated by "," or blanks.
     * Expected: one error covering exactly that input and the parenthesis, both assignments are parsed.
     */
    fun testSuperfluousInputIsOneError() {
        val message = PluginBundle.message("parser.constraint.unexpected")
        assertBroken("x INTEGER (1, 2) ::= 1", message to ", 2)")
        assertBroken("x INTEGER (1 2 3) ::= 1", message to "2 3)")
        assertBroken("x INTEGER (0..9 (1)) ::= 1", message to "(1))")
    }

    /**
     * Use case: the closing parenthesis is not typed yet.
     * Expected: exactly one "')' expected" error that covers nothing, both assignments are parsed.
     */
    fun testMissingParenthesisIsOneError() {
        val message = PluginBundle.message("parser.constraint.unclosed")
        assertBroken("x INTEGER (1 ::= 1", message to "")
        assertBroken("x INTEGER (0..9 ::= 1", message to "")
        assertBroken("x IA5String (SIZE (1) ::= \"a\"", message to "")
    }

    /**
     * Use case: something is missing inside a constraint, closed or not: the whole content, an end of a range, an
     * operand of an operator or what a keyword requires.
     * Expected: exactly one error, no "')' expected" on top of it, and both assignments are parsed.
     */
    fun testMissingContentIsOneError() {
        val brokenAssignments = listOf(
            "x INTEGER () ::= 1", "x INTEGER ( ::= 1", "x INTEGER (1.. ::= 1", "x INTEGER (1..< ::= 1",
            "x INTEGER (1 |) ::= 1", "x INTEGER (1 ^ ::= 1", "x INTEGER (ALL EXCEPT ::= 1", "x INTEGER ((1.. ::= 1",
            "x INTEGER (1, ..., ::= 1", "x IA5String (SIZE ::= \"a\"", "x IA5String (FROM (\"a\".. ::= \"a\"",
        )
        for (broken in brokenAssignments) {
            val file = parse(module("$broken y INTEGER ::= 2"))

            assertEquals("$broken: ${coveredErrors(file)}", 1, errors(file).size)
            assertEquals(broken, 2, elements(file, AsnTypes.VALUE_ASSIGNMENT).size)
        }
    }

    /**
     * Use case: an unfinished constraint inside a component list.
     * Expected: the following component is still a component, and only the constraint is reported.
     */
    fun testUnfinishedConstraintInComponentList() {
        val file = parse(module("x SEQUENCE { a INTEGER (1 , b BOOLEAN } ::= { }"))

        assertEquals(2, elements(file, AsnTypes.COMPONENT_TYPE).size)
        assertEquals(listOf(PluginBundle.message("parser.constraint.unclosed")), errors(file))
    }
}
