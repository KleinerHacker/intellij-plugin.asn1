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

import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiFileFactory
import com.intellij.psi.PsiNamedElement
import com.intellij.psi.tree.IElementType
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypeAssignmentNameOwner
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Tests of the three stage tolerance model (skill `parser`) at the name of a type assignment: the parser accepts a
 * name with ANY first letter and builds the complete tree, only the annotator reports a name that does not start with
 * an uppercase letter (X.680 clause 12.2). Every spelling is crossed with every kind of type.
 */
class AsnTypeAssignmentNameSpellingTest : BasePlatformTestCase() {
    private val goodNames = listOf("Person", "P", "Person-Type", "PERSON")
    private val wrongNames = listOf("person", "p", "person-type", "pERSON")
    private val types = listOf(
        "INTEGER",
        "INTEGER (1..9)",
        "SEQUENCE { a INTEGER, b BOOLEAN OPTIONAL }",
        "CHOICE { a INTEGER, b BOOLEAN }",
        "ENUMERATED { a, b }",
        "SEQUENCE OF INTEGER",
        "[APPLICATION 1] INTEGER",
        "Other",
    )
    private val lowercase get() = AsnBundle.message("annotator.type-assignment.name.lowercase")

    private fun module(body: String) = "M DEFINITIONS ::= BEGIN $body END"

    private fun body(name: String, type: String) = "$name ::= $type Next ::= INTEGER v Next ::= 5 Other ::= INTEGER"

    private fun parse(text: String): PsiFile =
        PsiFileFactory.getInstance(project).createFileFromText("test.asn", AsnFileType, text)

    private fun count(file: PsiFile, type: IElementType): Int =
        PsiTreeUtil.collectElements(file) { it.node?.elementType == type }.size

    private fun errors(text: String): List<String> {
        myFixture.configureByText(AsnFileType, text)
        return myFixture.doHighlighting().filter { it.severity == HighlightSeverity.ERROR }.mapNotNull { it.description }
    }

    /**
     * Use case: every spelling of the name in front of every kind of type, followed by further assignments.
     * Expected: no parser error, the tree holds all three type assignments and the value assignment, and the name of
     * the first one is exactly the written word, so the structure never depends on the spelling.
     */
    fun testEverySpellingBuildsTheCompleteTree() {
        for (name in goodNames + wrongNames) {
            for (type in types) {
                val text = module(body(name, type))
                val file = parse(text)
                val message = "'$name ::= $type'"
                assertEquals(message, text, file.text)
                assertFalse("Parser error in $message", PsiTreeUtil.hasErrorElements(file))
                assertEquals(message, 3, count(file, AsnTypes.TYPE_ASSIGNMENT))
                assertEquals(message, 1, count(file, AsnTypes.VALUE_ASSIGNMENT))
                val first = PsiTreeUtil.collectElements(file) { it.node?.elementType == AsnTypes.TYPE_ASSIGNMENT }.first()
                assertEquals(message, name, (first as PsiNamedElement).name)
                assertEquals(message, name, (first as AsnTypeAssignmentNameOwner).nameIdentifier?.text)
            }
        }
    }

    /**
     * Use case: every spelling with an uppercase first letter, in front of every kind of type.
     * Expected: no error at all, the spelling rule is satisfied.
     */
    fun testUppercaseNamesAreNotReported() {
        for (name in goodNames) {
            for (type in types) {
                assertEquals("'$name ::= $type'", emptyList<String>(), errors(module(body(name, type))))
            }
        }
    }

    /**
     * Use case: every spelling with a lowercase first letter, in front of every kind of type.
     * Expected: exactly one error, the one of the name, and no follow-up error for the type or the assignments behind.
     */
    fun testLowercaseNamesAreReportedByTheAnnotatorOnly() {
        for (name in wrongNames) {
            for (type in types) {
                assertEquals("'$name ::= $type'", listOf(lowercase), errors(module(body(name, type))))
            }
        }
    }

    /**
     * Use case: the error of a wrong spelling.
     * Expected: it marks exactly the name, nothing of the type behind it.
     */
    fun testErrorMarksTheName() {
        val text = module("person ::= INTEGER Next ::= INTEGER")
        myFixture.configureByText(AsnFileType, text)
        val error = myFixture.doHighlighting().single { it.severity == HighlightSeverity.ERROR }
        assertEquals("person", text.substring(error.startOffset, error.endOffset))
    }

    /**
     * Use case: two assignments with the same wrongly spelled name.
     * Expected: both spelling errors, plus the duplicate name error, the name check still works on the tree.
     */
    fun testDuplicateWrongNamesAreReportedToo() {
        val duplicate = AsnBundle.message("annotator.type-assignment.name.duplicate")
        assertEquals(
            listOf(lowercase, lowercase, duplicate).sorted(),
            errors(module("a ::= INTEGER a ::= BOOLEAN")).sorted(),
        )
    }

    /**
     * Use case: the wrongly spelled name is renamed to the correct spelling.
     * Expected: the declaration is renamed in place and the error is gone.
     */
    fun testRenameToTheCorrectSpellingFixesTheError() {
        val file = parse(module("person ::= INTEGER Next ::= INTEGER"))
        val assignment = PsiTreeUtil.collectElements(file) { it.node?.elementType == AsnTypes.TYPE_ASSIGNMENT }.first()
        WriteCommandAction.runWriteCommandAction(project) { (assignment as PsiNamedElement).setName("Person") }
        assertEquals(module("Person ::= INTEGER Next ::= INTEGER"), file.text)
        assertEquals(emptyList<String>(), errors(file.text))
    }

    /**
     * Use case: a wrongly spelled name while typing, every prefix of the complete declaration.
     * Expected: no exception, and the tree always covers exactly the typed text.
     */
    fun testEveryPrefixOfAWronglySpelledDeclaration() {
        val text = module("person ::= SEQUENCE { a INTEGER (1..9) } Next ::= person")
        for (length in 0..text.length) {
            val prefix = text.substring(0, length)
            val file = parse(prefix)
            assertEquals("Tree does not cover: '$prefix'", prefix, file.text)
            assertEquals(prefix.length, file.node.textLength)
        }
    }

    /**
     * Use case: a wrongly spelled name directly behind another type assignment, with nothing but the name typed.
     * Expected: the parser still ends the first type in front of it, the first assignment keeps its own type.
     */
    fun testWrongNameEndsTheTypeInFrontOfIt() {
        val file = parse(module("First ::= INTEGER second ::= BOOLEAN"))
        assertFalse(PsiTreeUtil.hasErrorElements(file))
        val assignments = PsiTreeUtil.collectElements(file) { it.node?.elementType == AsnTypes.TYPE_ASSIGNMENT }
        assertEquals(listOf("First", "second"), assignments.map { (it as PsiNamedElement).name })
        assertEquals(listOf("INTEGER", "BOOLEAN"), assignments.map { it.lastChild.text })
    }
}
