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
 * Tests for the folding of the body of an information object: it folds between its braces over several lines, is expanded
 * by default and shows its content in one line, cut with an ellipsis behind the last word that fits before the right margin.
 */
class AsnObjectFoldingTest : BasePlatformTestCase() {
    /**
     * Use case: an object over several lines and one in a single line.
     * Expected: the body over several lines has a region of its own, expanded; the body in one line has none.
     */
    fun testObjectBodyRegion() {
        myFixture.configureByText(
            "test.asn",
            """
                Test DEFINITIONS ::= BEGIN
                  OP ::= CLASS { &code INTEGER }
                  a OP ::= {
                    &code 1
                  }
                  b OP ::= { &code 2 }
                END
            """.trimIndent(),
        )
        val builder = LanguageFolding.INSTANCE.allForLanguage(AsnLanguage).filterIsInstance<AsnFoldingBuilder>().single()
        val document = myFixture.editor.document
        val regions = LanguageFolding.buildFoldingDescriptors(builder, myFixture.file, document, false)
            .filter { document.getText(it.range).trim().startsWith("&code 1") }

        assertEquals(1, regions.size)
        assertEquals(" &code 1 ", builder.getPlaceholderText(regions.single().element))
        assertFalse(builder.isCollapsedByDefault(regions.single().element))
    }

    private val multiLine = """
        Test DEFINITIONS ::= BEGIN
          OP ::= CLASS { &code INTEGER } WITH SYNTAX { CODE &code }
          a OP ::= {
            CODE 1
            ARG Level
            NAME x
          }
        END
    """.trimIndent()

    private fun placeholderAt(margin: Int): String {
        val settings = CodeStyle.createTestSettings(CodeStyle.getSettings(project))
        settings.setRightMargin(AsnLanguage, margin)
        CodeStyle.setTemporarySettings(project, settings)
        try {
            myFixture.configureByText("test.asn", multiLine)
            val builder = LanguageFolding.INSTANCE.allForLanguage(AsnLanguage).filterIsInstance<AsnFoldingBuilder>().single()
            val document = myFixture.editor.document
            val region = LanguageFolding.buildFoldingDescriptors(builder, myFixture.file, document, false)
                .single { document.getText(it.range).trim().startsWith("CODE 1") }
            return builder.getPlaceholderText(region.element)
        } finally {
            CodeStyle.dropTemporarySettings(project)
        }
    }

    /**
     * Use case: an object over several lines is folded and its content fits before the right margin.
     * Expected: the placeholder is the content in one line, framed by one blank each, like the formatter with every phrase
     * forced into one line.
     */
    fun testFoldedBodyShowsContentInOneLine() {
        assertEquals(" CODE 1 ARG Level NAME x ", placeholderAt(120))
    }

    /**
     * Use case: the folded line would be longer than the right margin.
     * Expected: the placeholder ends with an ellipsis behind the last word that still fits, never in the middle of a word.
     */
    fun testFoldedBodyIsCutAtTheLastWordThatFits() {
        assertEquals(" CODE 1 ARG...", placeholderAt(30))
    }

    /**
     * Use case: not even the first word fits before the right margin.
     * Expected: the placeholder is only the ellipsis.
     */
    fun testFoldedBodyIsOnlyTheEllipsisIfNothingFits() {
        assertEquals("...", placeholderAt(14))
    }
}
