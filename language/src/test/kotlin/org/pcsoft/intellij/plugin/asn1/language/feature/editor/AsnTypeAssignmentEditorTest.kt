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

import com.intellij.lang.folding.LanguageFolding
import com.intellij.psi.SyntaxTraverser
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType
import org.pcsoft.intellij.plugin.asn1.language.AsnLanguage
import org.pcsoft.intellij.plugin.asn1.language.feature.structure.AsnFoldingBuilder

/**
 * Tests for type assignments (`Name ::= Type`) in the folding and in the inlay hints of the tag mode: they work 1:1
 * as for the type of a value assignment. Every test writes the same type once as the type of a value assignment and
 * once as a type assignment and compares what the editor shows.
 */
class AsnTypeAssignmentEditorTest : BasePlatformTestCase() {
    private val structures = listOf(
        "SEQUENCE {\n    a INTEGER,\n    b BOOLEAN\n}",
        "SET {\n    a INTEGER,\n    b BOOLEAN\n}",
        "CHOICE {\n    a INTEGER,\n    b BOOLEAN\n}",
        "ENUMERATED {\n    red,\n    green\n}",
        "BIT STRING {\n    read(0),\n    write(1)\n}",
        "SEQUENCE OF SEQUENCE {\n    a INTEGER\n}",
        "SET OF item SET {\n    a INTEGER\n}",
        "SEQUENCE {\n    a SEQUENCE {\n        b CHOICE {\n            c INTEGER\n        }\n    }\n}",
        "INTEGER (\n    0..9\n)",
    )

    private fun regions(text: String): List<String> {
        myFixture.configureByText(AsnFileType, text)
        val builder = LanguageFolding.INSTANCE.allForLanguage(AsnLanguage).filterIsInstance<AsnFoldingBuilder>().single()
        val document = myFixture.editor.document
        return LanguageFolding.buildFoldingDescriptors(builder, myFixture.file, document, false)
            .sortedBy { it.range.startOffset }
            .map { document.getText(it.range) }
    }

    /** The regions inside of the assignment, without the one of the module. */
    private fun inner(assignment: String): List<String> =
        regions("M DEFINITIONS ::= BEGIN\n$assignment\nEND").drop(1)

    /**
     * Use case: every kind of structure and list spans several lines, written as value and as type assignment.
     * Expected: the same regions are folded, whatever the kind of type is.
     */
    fun testRegionsOfTypeEqualRegionsOfValueAssignment() {
        for (type in structures) {
            val asValue = inner("value $type ::= 1")
            val asType = inner("TypeName ::= $type")
            assertEquals(type, asValue, asType)
        }
    }

    /**
     * Use case: a type assignment of a multi-line structure.
     * Expected: it has a region between its braces, the module a region of its own, both expanded by default.
     */
    fun testStructureOfTypeAssignmentFolds() {
        val result = regions("M DEFINITIONS ::= BEGIN\nP ::= SEQUENCE {\n    a INTEGER\n}\nEND")
        assertEquals(2, result.size)
        assertEquals("\n    a INTEGER\n", result[1])
    }

    /**
     * Use case: a type assignment on one line, and one that names another type.
     * Expected: nothing folds besides the module.
     */
    fun testSingleLineAndReferenceDoNotFold() {
        assertEquals(1, regions("M DEFINITIONS ::= BEGIN\nA ::= SEQUENCE { a INTEGER }\nB ::= A\nC ::= INTEGER\nEND").size)
    }

    /**
     * Use case: the text is broken at every position of a type assignment with nested lists.
     * Expected: the folding builder never fails.
     */
    fun testFoldingOfIncompleteTypeAssignments() {
        val text = "M DEFINITIONS ::= BEGIN\nA ::= SEQUENCE {\n    a SEQUENCE OF CHOICE {\n        b INTEGER\n    }\n}\nEND"
        for (length in 0..text.length) regions(text.substring(0, length))
    }

    /** The texts of the written tag mode hints of [body] under the tag default [header]. */
    private fun hints(body: String, header: String): List<String> {
        val file = myFixture.configureByText(AsnFileType, "M DEFINITIONS $header::= BEGIN $body END")
        return SyntaxTraverser.psiTraverser(file).toList()
            .flatMap { AsnTagModeInlayHintsProvider.hintsOf(it, myFixture.editor) }
            .filter { it.option != AsnTagModeInlayHintsProvider.OPTION_MODULE }
            .map { it.text }
    }

    /**
     * Use case: tags of every shape, written as the type of a value assignment and as a type assignment, in every
     * tag default.
     * Expected: the same hints are shown for both, in the same order.
     */
    fun testTagHintsOfTypeEqualHintsOfValueAssignment() {
        val types = listOf(
            "[0] INTEGER", "[1] IMPLICIT INTEGER", "[2] EXPLICIT INTEGER", "[3] [4] INTEGER", "[5] CHOICE { a INTEGER }",
            "SEQUENCE { a INTEGER, b BOOLEAN }", "SEQUENCE { a [0] INTEGER, b CHOICE { c INTEGER } }",
            "SEQUENCE OF SEQUENCE { a INTEGER }",
        )
        for (header in listOf("", "EXPLICIT TAGS ", "IMPLICIT TAGS ", "AUTOMATIC TAGS ")) {
            for (type in types) {
                assertEquals(
                    "$header$type",
                    hints("value $type ::= 1", header),
                    hints("TypeName ::= $type", header),
                )
            }
        }
    }

    /**
     * Use case: a type assignment with tags under `AUTOMATIC TAGS`.
     * Expected: the automatic tags of the components and the written modes are shown as hints.
     */
    fun testAutomaticAndWrittenHintsInTypeAssignment() {
        val automatic = hints("P ::= SEQUENCE { a INTEGER, b BOOLEAN }", "AUTOMATIC TAGS ")
        assertEquals(listOf("[0] IMPLICIT", "[1] IMPLICIT"), automatic)
        val written = hints("T ::= [0] INTEGER", "")
        assertEquals(listOf("EXPLICIT"), written)
    }

    /**
     * Use case: the hints are asked for in broken type assignments, at every position of a complete one.
     * Expected: no exception.
     */
    fun testHintsOfIncompleteTypeAssignments() {
        val text = "M DEFINITIONS AUTOMATIC TAGS ::= BEGIN A ::= [0] SEQUENCE { a B, b [1] C OPTIONAL } END"
        for (length in 0..text.length) {
            val file = myFixture.configureByText(AsnFileType, text.substring(0, length))
            SyntaxTraverser.psiTraverser(file).toList()
                .forEach { AsnTagModeInlayHintsProvider.hintsOf(it, myFixture.editor) }
        }
    }
}
