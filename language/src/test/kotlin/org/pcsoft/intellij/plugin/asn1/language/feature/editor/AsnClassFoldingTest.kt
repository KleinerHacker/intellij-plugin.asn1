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
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.AsnLanguage
import org.pcsoft.intellij.plugin.asn1.language.feature.structure.AsnFoldingBuilder

/**
 * Tests for the folding of information object classes: the field list and the `WITH SYNTAX` list between their braces
 * and every optional group of the list between its square brackets, all expanded by default, nested groups on their own.
 */
class AsnClassFoldingTest : BasePlatformTestCase() {
    /** A folded region as shown by the editor: the folded text, its placeholder and whether it is expanded. */
    private data class Region(val text: String, val placeholder: String, val expanded: Boolean)

    private fun regions(text: String): List<Region> {
        myFixture.configureByText("test.asn", text)
        val builder = LanguageFolding.INSTANCE.allForLanguage(AsnLanguage).filterIsInstance<AsnFoldingBuilder>().singleOrNull()
            ?: error("AsnFoldingBuilder is not registered for ASN.1")
        val document = myFixture.editor.document
        return LanguageFolding.buildFoldingDescriptors(builder, myFixture.file, document, false)
            .sortedBy { it.range.startOffset }
            .map { Region(document.getText(it.range), builder.getPlaceholderText(it.element), !builder.isCollapsedByDefault(it.element)) }
    }

    private val text = """
        Test DEFINITIONS ::= BEGIN
          OP ::= CLASS {
            &code INTEGER,
            &Arg
          } WITH SYNTAX {
            CODE &code
            [ARG &Arg
              [MORE &code]]
          }
        END
    """.trimIndent()

    /**
     * Use case: a class over several lines, with a `WITH SYNTAX` list that has a group with a nested group.
     * Expected: the module, the field list, the syntax list and the outer group fold, the nested group is in one line and
     * has no region; all are expanded and shown as `...`.
     */
    fun testClassRegions() {
        val found = regions(text)
        assertEquals(found.toString(), 4, found.size)
        assertTrue(found.toString(), found.all { it.placeholder == "..." && it.expanded })
        assertTrue(found.toString(), found.any { it.text.trim().startsWith("&code INTEGER,") })
        assertTrue(found.toString(), found.any { it.text.trim().startsWith("CODE &code") })
        assertTrue(found.toString(), found.any { it.text.trim().startsWith("ARG &Arg") && it.text.contains("[MORE &code]") })
    }

    /**
     * Use case: a group that spans several lines inside of another group that spans several lines.
     * Expected: both fold, each on its own, the inner region lies inside the outer one.
     */
    fun testNestedGroupsFoldOnTheirOwn() {
        val nested = """
            Test DEFINITIONS ::= BEGIN
              OP ::= CLASS { &a INTEGER, &b INTEGER } WITH SYNTAX { A &a [
                X
                [
                  B &b
                ]
              ] }
            END
        """.trimIndent()
        val found = regions(nested)
        // The module, the syntax list, the outer group and the inner group all contain the innermost phrase.
        val groups = found.filter { it.text.contains("B &b") }
        assertEquals(found.toString(), 4, groups.size)
        assertTrue(found.toString(), found.all { it.expanded })
    }

    /**
     * Use case: the whole class is written in one line.
     * Expected: no region of the class (only the module folds): braces and brackets in one line cannot be folded.
     */
    fun testClassInOneLineHasNoRegion() {
        val found = regions("Test DEFINITIONS ::= BEGIN\n  OP ::= CLASS { &a INTEGER } WITH SYNTAX { A &a [B &a] }\nEND")
        assertEquals(found.toString(), 1, found.size)
    }

    /**
     * Use case: incomplete classes: a missing closing brace, a missing bracket, a missing field list.
     * Expected: no exception, the regions that can be told are there, the others are not.
     */
    fun testIncompleteClassDoesNotFail() {
        for (body in listOf(
            "OP ::= CLASS {\n  &a INTEGER,\n  &b", "OP ::= CLASS { &a } WITH SYNTAX {\n A &a [\n B &a\n", "OP ::= CLASS\n", "OP ::= CLASS { &a }\nWITH SYNTAX\n",
        )) {
            regions("Test DEFINITIONS ::= BEGIN\n$body\nEND")
        }
    }
}
