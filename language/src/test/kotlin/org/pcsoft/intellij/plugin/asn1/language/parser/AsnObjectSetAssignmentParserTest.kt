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
import com.intellij.psi.PsiFileFactory
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjectSetSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Tests the parsing of information object set assignments (X.681 clause 12): the parser is tolerant, it accepts the
 * elements, the operators, the extension marker, groups, inline objects and every mistake in them without an error
 * element and without a loose token; the mistakes are reported by the annotator only (skill `parser`).
 */
class AsnObjectSetAssignmentParserTest : BasePlatformTestCase() {
    private val classText = "OP ::= CLASS { &code INTEGER UNIQUE } WITH SYNTAX { CODE &code }"
    private val objectsText = "one OP ::= { CODE 1 } two OP ::= { CODE 2 }"

    private fun parse(body: String) = PsiFileFactory.getInstance(project).createFileFromText(
        "Sample.asn", AsnFileType, "M DEFINITIONS ::= BEGIN\n    $classText\n    $objectsText\n    $body\nEND",
    )

    private fun all(body: String) = PsiTreeUtil.findChildrenOfType(parse(body), PsiElement::class.java)

    private fun sets(body: String) = all(body).filter { it.node?.elementType == AsnTypes.OBJECT_SET_ASSIGNMENT }

    private fun errors(body: String) = PsiTreeUtil.findChildrenOfType(parse(body), PsiErrorElement::class.java).toList()

    /**
     * Use case: a set is written with an uppercase name, the class and a union of two objects.
     * Expected: one object set assignment named `Ops` of the class `OP` with the elements `one` and `two`, no error
     * element, and no object assignment of that name.
     */
    fun testUnion() {
        val body = "Ops OP ::= { one | two }"
        val set = sets(body).single()

        assertEquals(emptyList<PsiErrorElement>(), errors(body))
        assertEquals("Ops", AsnObjectSetSupport.nameOf(set))
        assertEquals("OP", AsnObjectSetSupport.definedClassOf(set)?.text)
        assertEquals(listOf("one", "two"), AsnObjectSetSupport.elementsOf(set).map { it.text })
        assertEquals(2, all(body).count { it.node?.elementType == AsnTypes.OBJECT_ASSIGNMENT })
    }

    /**
     * Use case: a lowercase name in front of the class is an object, an uppercase one is a set.
     * Expected: the first spelling yields an object assignment only, the second a set assignment only.
     */
    fun testNameDecidesBetweenObjectAndSet() {
        assertTrue(sets("ops OP ::= { CODE 3 }").isEmpty())
        assertEquals(1, sets("Ops OP ::= { CODE 3 }").size)
    }

    /**
     * Use case: every operator, the extension marker, a group and an inline object are written.
     * Expected: no error element, the operators and the markers are items of the body, the group and the inline object
     * are parsed as such.
     */
    fun testOperatorsGroupsAndInlineObjects() {
        val body = "Ops OP ::= { (one | two) ^ one UNION two INTERSECTION one EXCEPT two, ..., { CODE 5 } | ALL EXCEPT one }"
        val types = all(body).map { it.node?.elementType }

        assertEquals(emptyList<PsiErrorElement>(), errors(body))
        assertEquals(1, sets(body).size)
        assertTrue(AsnTypes.OBJECT_SET_GROUP in types)
        assertTrue(AsnTypes.OBJECT_SET_EXTENSION in types)
        assertTrue(AsnTypes.OBJECT_BODY in types)
        assertEquals(8, types.count { it == AsnTypes.OBJECT_SET_OPERATOR })
    }

    /**
     * Use case: a word in front of `::= {` is no class.
     * Expected: no object set assignment.
     */
    fun testUndeclaredClassIsNoSet() {
        assertTrue(sets("Ops OTHER ::= { one | two }").isEmpty())
    }

    /**
     * Use case: sets with every kind of mistake of the content are parsed.
     * Expected: no error element for any of them and the text stays complete.
     */
    fun testMistakesAreNoParserErrors() {
        val bodies = listOf(
            "S OP ::= { }",
            "S OP ::= { | one }",
            "S OP ::= { one | }",
            "S OP ::= { one | | two }",
            "S OP ::= { one two }",
            "S OP ::= { ALL one }",
            "S OP ::= { one, ..., ... }",
            "S OP ::= { one ... }",
            "S OP ::= { one, two }",
            "S OP ::= { (one, ...) }",
            "S OP ::= { (one }",
            "S OP ::= { one) }",
            "S OP ::= { 1 \"x\" TRUE NULL }",
            "S OP ::= { one.&field & }",
            "S OP ::= { [ ] : - }",
            "S OP ::= { missing | one }",
        )
        for (body in bodies) {
            assertEquals(body, emptyList<PsiErrorElement>(), errors(body))
            assertTrue(body, parse(body).text.contains(body))
            assertEquals(body, 1, sets(body).size)
        }
    }

    /**
     * Use case: the file is cut at every character, as while typing a set.
     * Expected: the parser never throws and the tree covers the text.
     */
    fun testEveryPrefixIsCovered() {
        val text = "M DEFINITIONS ::= BEGIN\n    $classText\n    $objectsText\n    Ops OP ::= { one | (two ^ one), ... }\nEND"
        for (end in 0..text.length) {
            val prefix = text.substring(0, end)
            assertEquals(prefix, PsiFileFactory.getInstance(project).createFileFromText("S.asn", AsnFileType, prefix).text)
        }
    }

    /**
     * Use case: a set is not closed and the next assignment follows, the assignment of an object or of another set.
     * Expected: the next assignment is parsed as an assignment of its own, it is not swallowed by the set.
     */
    fun testUnclosedSetDoesNotSwallowNextAssignment() {
        assertEquals(2, sets("A OP ::= { one |\n    B OP ::= { two }").size)
        assertEquals(1, sets("A OP ::= { one |\n    next OP ::= { CODE 4 }").size)
        assertEquals(3, all("A OP ::= { one |\n    next OP ::= { CODE 4 }").count { it.node?.elementType == AsnTypes.OBJECT_ASSIGNMENT })
    }

    /**
     * Use case: a type assignment is written in front of a set.
     * Expected: the type assignment ends in front of the set, which is parsed as a set assignment.
     */
    fun testTypeAssignmentInFrontOfSet() {
        val body = "Level ::= INTEGER\n    Ops OP ::= { one }"

        assertEquals(1, sets(body).size)
        assertEquals(1, all(body).count { it.node?.elementType == AsnTypes.TYPE_ASSIGNMENT })
        assertEquals(emptyList<PsiErrorElement>(), errors(body))
    }
}
