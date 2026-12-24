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

import com.intellij.application.options.CodeStyle
import com.intellij.lang.folding.LanguageFolding
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.AsnLanguage
import org.pcsoft.intellij.plugin.asn1.language.feature.structure.AsnFoldingBuilder

/**
 * Tests for the folding of the body of an information object set: like the body of an object it folds between its braces
 * over several lines, is expanded by default and shows its content in one line, cut with an ellipsis behind the last word
 * that fits before the right margin.
 */
class AsnObjectSetFoldingTest : BasePlatformTestCase() {
    private val multiLine = """
        Test DEFINITIONS ::= BEGIN
          OP ::= CLASS { &code INTEGER }
          S OP ::= {
            one |
            two
          }
          T OP ::= { one | two }
        END
    """.trimIndent()

    private fun regionAt(margin: Int): Pair<String, Boolean> {
        val settings = CodeStyle.createTestSettings(CodeStyle.getSettings(project))
        settings.setRightMargin(AsnLanguage, margin)
        CodeStyle.setTemporarySettings(project, settings)
        try {
            myFixture.configureByText("test.asn", multiLine)
            val builder = LanguageFolding.INSTANCE.allForLanguage(AsnLanguage).filterIsInstance<AsnFoldingBuilder>().single()
            val document = myFixture.editor.document
            val regions = LanguageFolding.buildFoldingDescriptors(builder, myFixture.file, document, false)
                .filter { document.getText(it.range).trim().startsWith("one |") }
            assertEquals(1, regions.size)
            return builder.getPlaceholderText(regions.single().element) to builder.isCollapsedByDefault(regions.single().element)
        } finally {
            CodeStyle.dropTemporarySettings(project)
        }
    }

    /**
     * Use case: a set over several lines and one in a single line.
     * Expected: only the body over several lines has a region, it is expanded by default and shows its content in one line.
     */
    fun testBodyRegionShowsContentInOneLine() {
        val (placeholder, collapsed) = regionAt(120)

        assertEquals(" one | two ", placeholder)
        assertFalse(collapsed)
    }

    /**
     * Use case: the folded line would be longer than the right margin.
     * Expected: the placeholder ends with an ellipsis behind the last word that still fits, never in the middle of a word.
     */
    fun testPlaceholderIsCutAtTheLastWordThatFits() {
        assertEquals(" one...", regionAt(20).first)
    }

    /**
     * Use case: not even the first word fits before the right margin.
     * Expected: the placeholder is only the ellipsis.
     */
    fun testPlaceholderIsOnlyTheEllipsisIfNothingFits() {
        assertEquals("...", regionAt(5).first)
    }
}
