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

import com.intellij.codeInsight.codeVision.CodeVisionHost
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiNameIdentifierOwner
import com.intellij.psi.SyntaxTraverser
import com.intellij.testFramework.TestModeFlags
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType

/**
 * Tests for [AsnUsagesCodeVisionProvider]: the number of usages of every kind of declaration, no line without a usage,
 * the lines computed for an editor and incomplete text.
 */
class AsnUsagesCodeVisionProviderTest : BasePlatformTestCase() {
    private val provider = AsnUsagesCodeVisionProvider()

    private val module = """
        M DEFINITIONS ::= BEGIN
        Age ::= INTEGER
        Color ::= ENUMERATED { red, green }
        Flags ::= BIT STRING { urgent(0), done(1) }
        Person ::= SEQUENCE { age Age, color Color, flags Flags }
        limit INTEGER ::= 5
        copy INTEGER ::= limit
        p Person ::= { age 3, color red, flags { urgent } }
        OP ::= CLASS { &code INTEGER, &note INTEGER OPTIONAL } WITH SYNTAX { CODE &code [NOTE &note] }
        first OP ::= { CODE 1 }
        Ops OP ::= { first }
        Message ::= SEQUENCE { opcode OP.&code ({Ops}) }
        END
    """.trimIndent()

    private fun hintsOf(file: PsiFile): Map<String, String> =
        SyntaxTraverser.psiTraverser(file).toList()
            .filter { provider.acceptsElement(it) }
            .mapNotNull { element ->
                val name = (element as PsiNameIdentifierOwner).name ?: return@mapNotNull null
                provider.getHint(element, file)?.let { name to it }
            }
            .toMap()

    /**
     * Every kind of declaration shows the number of its references; the word `CODE` of an object counts as a usage of
     * the field it introduces. Declarations nothing refers to (`green`, `done`, `copy`, `p`, `Message`, `opcode`) have
     * no line.
     */
    fun testNumberOfUsagesPerDeclaration() {
        val file = myFixture.configureByText(AsnFileType, module)

        assertEquals(
            mapOf(
                "Age" to "1 usage",
                "Color" to "1 usage",
                "red" to "1 usage",
                "Flags" to "1 usage",
                "urgent" to "1 usage",
                "Person" to "1 usage",
                "age" to "1 usage",
                "color" to "1 usage",
                "flags" to "1 usage",
                "limit" to "1 usage",
                "OP" to "3 usages",
                "code" to "3 usages",
                "note" to "1 usage",
                "first" to "1 usage",
                "Ops" to "1 usage",
            ),
            hintsOf(file),
        )
    }

    /**
     * The lines computed for an editor stand above exactly the used declarations. The platform computes code vision
     * in a test only if the test asks for it.
     */
    fun testLinesOfAnEditor() {
        TestModeFlags.set(CodeVisionHost.isCodeVisionTestKey, true, testRootDisposable)
        val file = myFixture.configureByText(AsnFileType, "M DEFINITIONS ::= BEGIN\nA ::= INTEGER\nB ::= A\nEND\n")

        val entries = provider.computeForEditor(myFixture.editor, file)

        assertEquals(listOf("A ::= INTEGER"), entries.map { it.first.substring(file.text) })
    }

    /**
     * Only ASN.1 files get the line.
     */
    fun testOnlyAsnFilesAreAccepted() {
        assertTrue(provider.acceptsFile(myFixture.configureByText(AsnFileType, "")))
        assertFalse(provider.acceptsFile(myFixture.configureByText("a.txt", "A ::= INTEGER")))
    }

    /**
     * Text in the middle of being typed neither fails nor shows usages that do not exist.
     */
    fun testIncompleteText() {
        for (text in listOf("", "M DEFINITIONS ::= BEGIN A ::=", "M DEFINITIONS ::= BEGIN A ::= SEQUENCE { a")) {
            val file = myFixture.configureByText(AsnFileType, text)

            assertEquals(text, emptyMap<String, String>(), hintsOf(file))
        }
    }
}
