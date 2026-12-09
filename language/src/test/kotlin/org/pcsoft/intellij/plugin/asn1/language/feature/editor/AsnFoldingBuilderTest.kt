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

/**
 * Tests for [AsnFoldingBuilder]. The regions are requested from the builder registered for the language, so the
 * registration in the descriptor is covered as well.
 */
class AsnFoldingBuilderTest : BasePlatformTestCase() {
    /** A folded region as shown by the editor: the folded text, its placeholder and whether it is expanded. */
    private data class Region(val text: String, val placeholder: String, val expanded: Boolean)

    private fun regions(text: String): List<Region> {
        myFixture.configureByText("test.asn", text)
        // The platform combines all builders of a language (e.g. the one of the LSP support), so look for ours.
        val builder = LanguageFolding.INSTANCE.allForLanguage(AsnLanguage).filterIsInstance<AsnFoldingBuilder>().singleOrNull()
            ?: error("AsnFoldingBuilder is not registered for ASN.1")
        val document = myFixture.editor.document
        return LanguageFolding.buildFoldingDescriptors(builder, myFixture.file, document, false)
            .sortedBy { it.range.startOffset }
            .map {
                Region(
                    document.getText(it.range),
                    builder.getPlaceholderText(it.element),
                    !builder.isCollapsedByDefault(it.element),
                )
            }
    }

    /**
     * Use case: a module with a body is opened.
     * Expected: one region from `BEGIN` to `END`, both words included, shown as `...` and expanded.
     */
    fun testModuleFoldsFromBeginToEnd() {
        val text = "Test DEFINITIONS ::= BEGIN\n  a INTEGER ::= 1\nEND"
        assertEquals(
            listOf(Region("BEGIN\n  a INTEGER ::= 1\nEND", "...", true)),
            regions(text),
        )
    }

    /**
     * Use case: a module without any body, on one line.
     * Expected: it still has a region (`BEGIN END`), since a module always folds.
     */
    fun testModuleWithoutBodyFolds() {
        assertEquals(
            listOf(Region("BEGIN END", "...", true)),
            regions("Test DEFINITIONS ::= BEGIN END"),
        )
    }

    /**
     * Use case: a file holds several modules.
     * Expected: every module has its own region.
     */
    fun testSeveralModules() {
        val text = "A DEFINITIONS ::= BEGIN\nEND\nB DEFINITIONS ::= BEGIN\nEND"
        assertEquals(
            listOf(Region("BEGIN\nEND", "...", true), Region("BEGIN\nEND", "...", true)),
            regions(text),
        )
    }

    /**
     * Use case: a `SEQUENCE`, a `SET` and a `CHOICE` span several lines.
     * Expected: each folds between its braces, the braces themselves are not part of the region.
     */
    fun testStructuresFoldBetweenBraces() {
        val text = """
            Test DEFINITIONS ::= BEGIN
              a SEQUENCE {
                x INTEGER
              } ::= { x 1 }
              b SET {
                y INTEGER
              } ::= { y 1 }
              c CHOICE {
                z INTEGER
              } ::= z: 1
            END
        """.trimIndent()
        val structures = regions(text).filter { it.text != text.substring(text.indexOf("BEGIN")) }
        assertEquals(
            listOf("\n    x INTEGER\n  ", "\n    y INTEGER\n  ", "\n    z INTEGER\n  "),
            structures.map { it.text },
        )
        assertTrue(structures.all { it.placeholder == "..." && it.expanded })
    }

    /**
     * Use case: a structure stands completely in one line, also an empty one.
     * Expected: there is no region for it, only the module has one.
     */
    fun testSingleLineStructureDoesNotFold() {
        val text = "Test DEFINITIONS ::= BEGIN\n  a SEQUENCE { x INTEGER } ::= { x 1 }\n  b SET { } ::= { }\nEND"
        assertEquals(1, regions(text).size)
    }

    /**
     * Use case: structures are nested into each other.
     * Expected: every multi-line level has its own region, nested inside the one of its parent.
     */
    fun testNestedStructures() {
        val text = """
            Test DEFINITIONS ::= BEGIN
              a SEQUENCE {
                b SET {
                  c CHOICE {
                    d INTEGER
                  }
                }
              } ::= { }
            END
        """.trimIndent()
        val result = regions(text)
        assertEquals(4, result.size)
        assertEquals(listOf(true), result.map { it.expanded }.distinct())
        assertEquals(1, result.count { it.text.startsWith("BEGIN") })
        assertEquals(3, result.count { it.text.startsWith("\n") })
    }

    /**
     * Use case: the structure of a `SEQUENCE OF` element type.
     * Expected: the multi-line `SEQUENCE` folds like any other.
     */
    fun testStructureInsideCollection() {
        val text = "Test DEFINITIONS ::= BEGIN\n  l SEQUENCE OF SEQUENCE {\n    x INTEGER\n  } ::= { }\nEND"
        assertEquals(listOf("\n    x INTEGER\n  "), regions(text).filter { it.text.startsWith("\n") }.map { it.text })
    }

    /**
     * Use case: the module is not complete yet, `END` is missing.
     * Expected: the module has no region, the multi-line structure inside still folds.
     */
    fun testModuleWithoutEndHasNoRegion() {
        val result = regions("Test DEFINITIONS ::= BEGIN\n  a SEQUENCE {\n    x INTEGER\n  } ::= { }\n")
        assertEquals(listOf("\n    x INTEGER\n  "), result.map { it.text })
    }

    /**
     * Use case: the closing brace of a structure is missing while the user types.
     * Expected: the structure has no region, the module does.
     */
    fun testStructureWithoutClosingBraceHasNoRegion() {
        val result = regions("Test DEFINITIONS ::= BEGIN\n  a SEQUENCE {\n    x INTEGER\nEND")
        assertTrue(result.none { it.text.startsWith("\n") && !it.text.startsWith("BEGIN") && it.text.endsWith("  ") })
    }

    /**
     * Use case: text without any module, empty file, a comment only and a lone brace.
     * Expected: no region and no failure.
     */
    fun testNoRegionsWithoutModule() {
        assertEquals(emptyList<Region>(), regions(""))
        assertEquals(emptyList<Region>(), regions("-- comment\n"))
        assertEquals(emptyList<Region>(), regions("{\n"))
    }

    /** The regions of [text] without the one of the module, i.e. the structures only. */
    private fun structureRegions(text: String): List<Region> = regions(text).filterNot { it.text.startsWith("BEGIN") }

    /**
     * Use case: the value of a `SEQUENCE` behind `::=` spans several lines.
     * Expected: it folds between its braces, expanded, shown as `...`.
     */
    fun testSequenceValueFolds() {
        val text = "Test DEFINITIONS ::= BEGIN\n  a SEQUENCE { x INTEGER, y INTEGER } ::= {\n    x 1,\n    y 2\n  }\nEND"
        assertEquals(listOf(Region("\n    x 1,\n    y 2\n  ", "...", true)), structureRegions(text))
    }

    /**
     * Use case: the value of a `SET` behind `::=` spans several lines.
     * Expected: it folds between its braces.
     */
    fun testSetValueFolds() {
        val text = "Test DEFINITIONS ::= BEGIN\n  a SET { x INTEGER } ::= {\n    x 1\n  }\nEND"
        assertEquals(listOf("\n    x 1\n  "), structureRegions(text).map { it.text })
    }

    /**
     * Use case: the value of a `SEQUENCE OF` spans several lines.
     * Expected: it folds between its braces.
     */
    fun testListValueFolds() {
        val text = "Test DEFINITIONS ::= BEGIN\n  l SEQUENCE OF INTEGER ::= {\n    1,\n    2\n  }\nEND"
        assertEquals(listOf("\n    1,\n    2\n  "), structureRegions(text).map { it.text })
    }

    /**
     * Use case: a multi-line value contains further multi-line structures, a list of structures and a nested list.
     * Expected: every level folds on its own, the inner regions lie inside the outer ones.
     */
    fun testNestedValuesFold() {
        val text = """
            Test DEFINITIONS ::= BEGIN
              t SEQUENCE OF SEQUENCE { name UTF8String, tags SET OF INTEGER } ::= {
                {
                  name "a",
                  tags {
                    1,
                    2
                  }
                }
              }
            END
        """.trimIndent()
        val result = structureRegions(text)
        assertEquals(3, result.size)
        assertEquals(text.indexOf("{\n    {") + 1, text.indexOf(result[0].text))
        assertTrue(result[0].text.contains(result[1].text) && result[1].text.contains(result[2].text))
        assertTrue(result.all { it.placeholder == "..." && it.expanded })
    }

    /**
     * Use case: the declaration and the value of a structure both span several lines.
     * Expected: the component list and the value fold independently, two regions.
     */
    fun testTypeAndValueFoldIndependently() {
        val text = "Test DEFINITIONS ::= BEGIN\n  a SEQUENCE {\n    x INTEGER\n  } ::= {\n    x 1\n  }\nEND"
        assertEquals(listOf("\n    x INTEGER\n  ", "\n    x 1\n  "), structureRegions(text).map { it.text })
    }

    /**
     * Use case: values written in one line, an empty value, and values which are no structures
     * (a number, a `CHOICE` value, an object identifier).
     * Expected: none of them has a region.
     */
    fun testSingleLineAndOtherValuesDoNotFold() {
        val text = """
            Test DEFINITIONS ::= BEGIN
              a SEQUENCE { x INTEGER } ::= { x 1 }
              b SEQUENCE { } ::= { }
              l SEQUENCE OF INTEGER ::= { 1, 2 }
              n INTEGER ::= 1
              c CHOICE { z INTEGER } ::= z: 1
              o OBJECT IDENTIFIER ::= {
                iso(1)
                3
              }
            END
        """.trimIndent()
        assertEquals(emptyList<Region>(), structureRegions(text))
    }

    /**
     * Use case: the closing brace of a multi-line value is missing while the user types.
     * Expected: the value has no region and nothing fails.
     */
    fun testValueWithoutClosingBraceHasNoRegion() {
        val text = "Test DEFINITIONS ::= BEGIN\n  a SEQUENCE { x INTEGER } ::= {\n    x 1\n"
        assertEquals(emptyList<Region>(), structureRegions(text))
    }

    /**
     * Use case: the platform asks for placeholder and default state of a region.
     * Expected: always `...`, never collapsed by default.
     */
    fun testPlaceholderAndDefaultState() {
        myFixture.configureByText("test.asn", "Test DEFINITIONS ::= BEGIN\nEND")
        val node = myFixture.file.node
        val builder = AsnFoldingBuilder()
        assertEquals("...", builder.getPlaceholderText(node))
        assertFalse(builder.isCollapsedByDefault(node))
    }
}
