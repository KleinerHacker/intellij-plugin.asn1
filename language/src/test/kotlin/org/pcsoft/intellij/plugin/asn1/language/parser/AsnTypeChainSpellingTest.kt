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
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiFileFactory
import com.intellij.psi.PsiNameIdentifierOwner
import com.intellij.psi.tree.IElementType
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType
import org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnDefinedTypeReference
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes
import org.pcsoft.intellij.plugin.asn1.language.types.AsnBuiltinType

/**
 * Tests of chains of type assignments that reference each other (skill `parser`), written in EVERY spelling, in EVERY
 * order and with a value assignment typed by the end of the chain, in front of or behind it:
 *
 * ```
 * Level ::= INTEGER (0..9)
 * grade ::= Level
 * Mark ::= grade
 * ```
 *
 * Each of the three names is spelled with an uppercase and with a lowercase first letter, the three declarations stand in
 * all six orders (also with forward references), the value name is spelled with a lowercase and with an uppercase first
 * letter, the value assignment stands first or last. The tree, the references and the reported errors are compared with
 * what the text says, never only "no error".
 */
class AsnTypeChainSpellingTest : BasePlatformTestCase() {
    /** The spellings of the three type names: uppercase first, lowercase first. */
    private val names = listOf("Level" to "level", "Grade" to "grade", "Mark" to "mark")
    private val lowercaseType get() = AsnBundle.message("annotator.type-assignment.name.lowercase")
    private val uppercaseName get() = AsnBundle.message("annotator.name.uppercase")

    /** One generated text and what it must mean. */
    private class Case(
        val text: String,
        val declared: Map<String, String>,
        val valueName: String,
        val valueType: String,
        val lowercaseNames: Int,
    )

    private fun cases(): List<Case> {
        val orders = listOf(
            listOf(0, 1, 2), listOf(0, 2, 1), listOf(1, 0, 2), listOf(1, 2, 0), listOf(2, 0, 1), listOf(2, 1, 0),
        )
        val result = ArrayList<Case>()
        for (mask in 0 until 8) {
            val spelled = names.mapIndexed { index, pair -> if (mask and (1 shl index) != 0) pair.second else pair.first }
            // The right hand side of every declaration: the builtin type, then the name of the declaration before.
            val types = listOf("INTEGER (0..9)", spelled[0], spelled[1])
            for (order in orders) {
                for (valueName in listOf("v", "V")) {
                    for (valueFirst in listOf(false, true)) {
                        val declarations = order.map { "${spelled[it]} ::= ${types[it]}" }
                        val value = "$valueName ${spelled[2]} ::= 5"
                        val body = if (valueFirst) listOf(value) + declarations else declarations + value
                        result += Case(
                            text = "M DEFINITIONS ::= BEGIN\n" + body.joinToString("\n") { "    $it" } + "\nEND",
                            declared = spelled.indices.associate { spelled[it] to types[it] },
                            valueName = valueName,
                            valueType = spelled[2],
                            lowercaseNames = spelled.count { it.first().isLowerCase() },
                        )
                    }
                }
            }
        }
        return result
    }

    private fun parse(text: String): PsiFile =
        PsiFileFactory.getInstance(project).createFileFromText("test.asn", AsnFileType, text)

    private fun all(file: PsiFile, type: IElementType): List<PsiElement> =
        PsiTreeUtil.collectElements(file) { it.node?.elementType == type }.toList()

    /**
     * Use case: every generated chain, parsed.
     * Expected: no parser error; exactly three type assignments with their own name and exactly their own right hand
     * side, one value assignment with its own name; the three references (two in the chain, one of the value) are type
     * references that resolve to the type assignment of their name.
     */
    fun testEveryChainBuildsTheTreeOfItsText() {
        for (case in cases()) {
            val file = parse(case.text)
            val text = case.text
            assertEquals(text, text, file.text)
            assertFalse("Parser error in:\n$text", PsiTreeUtil.hasErrorElements(file))

            val typeAssignments = all(file, AsnTypes.TYPE_ASSIGNMENT)
            assertEquals("Type assignments in:\n$text", 3, typeAssignments.size)
            assertEquals(
                "Names in:\n$text",
                case.declared.keys, typeAssignments.map { (it as PsiNameIdentifierOwner).nameIdentifier?.text }.toSet(),
            )
            for (assignment in typeAssignments) {
                val name = (assignment as PsiNameIdentifierOwner).nameIdentifier?.text
                assertEquals("Type of $name in:\n$text", case.declared[name], assignment.lastChild.text)
                assertEquals("Name token of $name in:\n$text", AsnTypes.UPPER_REFERENCE, assignment.firstChild.node.elementType)
            }

            val values = all(file, AsnTypes.VALUE_ASSIGNMENT)
            assertEquals("Value assignments in:\n$text", 1, values.size)
            assertEquals(text, case.valueName, (values.single() as PsiNameIdentifierOwner).nameIdentifier?.text)
            assertEquals(text, case.valueType, values.single().node.findChildByType(AsnTypes.TYPE_NOTATION)?.text)

            val references = all(file, AsnTypes.DEFINED_TYPE)
            assertEquals("References in:\n$text", 3, references.size)
            // The chain refers to the first and the second name, the value to the third: every name once.
            assertEquals("Reference names in:\n$text", case.declared.keys.sorted(), references.map { it.text }.sorted())
            for (reference in references) {
                val target = AsnDefinedTypeReference(reference).resolve()
                assertNotNull("Reference ${reference.text} does not resolve in:\n$text", target)
                assertEquals(text, reference.text, (target as PsiNameIdentifierOwner).nameIdentifier?.text)
            }
        }
    }

    /**
     * Use case: every generated chain, highlighted.
     * Expected: exactly the spelling errors, one for every type name with a lowercase first letter and one for an
     * uppercase value name; nothing else, in particular no error at the references, the values or the chain.
     */
    fun testEveryChainReportsOnlyTheSpelling() {
        for (case in cases()) {
            myFixture.configureByText(AsnFileType, case.text)
            val errors = myFixture.doHighlighting().filter { it.severity == HighlightSeverity.ERROR }.mapNotNull { it.description }
            val expected = List(case.lowercaseNames) { lowercaseType } + if (case.valueName == "V") listOf(uppercaseName) else emptyList()
            assertEquals("Errors in:\n${case.text}", expected.sorted(), errors.sorted())
        }
    }

    /**
     * Use case: the value of every generated chain is checked against the type at the end of the chain.
     * Expected: the value `5` is an `INTEGER` for every spelling, so the scanner finds the type through all three levels.
     */
    fun testEveryChainTypesTheValue() {
        for (case in cases()) {
            val text = case.text.replace("::= 5", "::= <caret>5")
            myFixture.configureByText(AsnFileType, text)
            val position = checkNotNull(myFixture.file.findElementAt(myFixture.caretOffset))
            val type = AsnExpectedTypeScanner.typeOfValueAt(AsnPrecedingTokens.of(position))
            assertEquals("Type in:\n${case.text}", AsnBuiltinType.INTEGER, type?.builtinType)
        }
    }

    /**
     * Use case: the chain as the user wrote it, with its line breaks.
     * Expected: three type assignments, no error besides the spelling of `grade`, the references resolve.
     */
    fun testTheChainOfTheBugReport() {
        val text = "M DEFINITIONS ::= BEGIN\n    Level ::= INTEGER (0..9)\n    grade ::= Level\n    Mark ::= grade\nEND"
        val file = parse(text)
        assertFalse(PsiTreeUtil.hasErrorElements(file))
        assertEquals(listOf("Level", "grade", "Mark"), all(file, AsnTypes.TYPE_ASSIGNMENT).map { (it as PsiNameIdentifierOwner).name })
        assertEquals(listOf("INTEGER (0..9)", "Level", "grade"), all(file, AsnTypes.TYPE_ASSIGNMENT).map { it.lastChild.text })
        myFixture.configureByText(AsnFileType, text)
        val errors = myFixture.doHighlighting().filter { it.severity == HighlightSeverity.ERROR }.mapNotNull { it.description }
        assertEquals(listOf(lowercaseType), errors)
    }

    /**
     * Use case: every prefix of every spelling of the chain, as typed.
     * Expected: no exception, the tree covers exactly the typed text.
     */
    fun testEveryPrefixOfTheChain() {
        for (case in cases().filterIndexed { index, _ -> index % 17 == 0 }) {
            for (length in 0..case.text.length) {
                val prefix = case.text.substring(0, length)
                val file = parse(prefix)
                assertEquals("Tree does not cover: '$prefix'", prefix, file.text)
                assertEquals(prefix.length, file.node.textLength)
            }
        }
    }
}
