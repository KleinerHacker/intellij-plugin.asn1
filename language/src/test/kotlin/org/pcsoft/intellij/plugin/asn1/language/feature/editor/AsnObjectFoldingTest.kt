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
            """\n                Test DEFINITIONS ::= BEGIN\n                  OP ::= CLASS { &code INTEGER } WITH SYNTAX { CODE &code }\n                  a OP ::= {\n                    &code 1\n                  }\n                  b OP ::= { &code 2 }\n                END\n            """.trimIndent(),
        )
        val builder = LanguageFolding.INSTANCE.allForLanguage(AsnLanguage).filterIsInstance<AsnFoldingBuilder>().single()
        val document = myFixture.editor.document
        val regions = LanguageFolding.buildFoldingDescriptors(builder, myFixture.file, document, false)
            .filter { document.getText(it.range).trim().startsWith("&code 1") }

        assertEquals(1, regions.size)
        assertEquals(" CODE 1 ", builder.getPlaceholderText(regions.single().element))
        assertFalse(builder.isCollapsedByDefault(regions.single().element))
    }

    private val multiLine = """\n        Test DEFINITIONS ::= BEGIN\n          OP ::= CLASS { &code INTEGER } WITH SYNTAX { CODE &code }\n          a OP ::= {\n            CODE 1\n            ARG Level\n            NAME x\n          }\n        END\n    """.trimIndent()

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

    private fun placeholderOf(classText: String, objectText: String, marker: String, margin: Int = 0): String {
        val settings = CodeStyle.createTestSettings(CodeStyle.getSettings(project))
        if (margin > 0) settings.setRightMargin(AsnLanguage, margin)
        CodeStyle.setTemporarySettings(project, settings)
        try {
            return placeholderIn(classText, objectText, marker)
        } finally {
            CodeStyle.dropTemporarySettings(project)
        }
    }

    private fun placeholderIn(classText: String, objectText: String, marker: String): String {
        myFixture.configureByText("test.asn", "Test DEFINITIONS ::= BEGIN\n  $classText\n  $objectText\nEND")
        val builder = LanguageFolding.INSTANCE.allForLanguage(AsnLanguage).filterIsInstance<AsnFoldingBuilder>().single()
        val document = myFixture.editor.document
        val region = LanguageFolding.buildFoldingDescriptors(builder, myFixture.file, document, false)
            .single { document.getText(it.range).trim().startsWith(marker) }
        assertFalse(builder.isCollapsedByDefault(region.element))
        return builder.getPlaceholderText(region.element)
    }

    private val NEWLINE = 10.toChar().toString()

    private val twoFields = "OP ::= CLASS { &code INTEGER, &Arg } WITH SYNTAX { CODE &code ARGUMENT &Arg }"

    /**
     * Use case: an object in the raw notation, whose class has a `WITH SYNTAX` list, is folded.
     * Expected: the placeholder shows the content as if it was written in the notation of `WITH SYNTAX`, in the order of
     * the list, even if the settings are written in another order.
     */
    fun testRawBodyIsShownAsWithSyntax() {
        val text = "a OP ::= {\n    &Arg OCTET STRING,\n    &code 1\n  }"

        assertEquals(" CODE 1 ARGUMENT OCTET STRING ", placeholderOf(twoFields, text, "&Arg"))
    }

    /**
     * Use case: an object in the raw notation, whose class has no `WITH SYNTAX` list, is folded.
     * Expected: the placeholder is only the ellipsis, so `{...}` is shown.
     */
    fun testRawBodyWithoutWithSyntaxShowsOnlyTheEllipsis() {
        val text = "a OP ::= {\n    &code 1,\n    &Arg INTEGER\n  }"

        assertEquals("...", placeholderOf("OP ::= CLASS { &code INTEGER, &Arg }", text, "&code"))
    }

    /**
     * Use case: an object in the notation of `WITH SYNTAX` is folded.
     * Expected: it is shown as before, its own content in one line.
     */
    fun testWithSyntaxBodyStaysAsItIs() {
        checkWithSyntaxBodyStaysAsItIs()
    }

    /**
     * Use case: an object in the raw notation is folded, its syntax text does not fit before the right margin.
     * Expected: the placeholder is cut behind the last word that fits, like the one of the notation of `WITH SYNTAX`.
     */
    fun testRawBodyIsCutAtTheRightMargin() {
        val text = "a OP ::= {NL    &code 1,NL    &Arg OCTET STRINGNL  }".replace("NL", NEWLINE)

        assertEquals(" CODE 1 ARGUMENT...", placeholderOf(twoFields, text, "&code", margin = 36))
        assertEquals("...", placeholderOf(twoFields, text, "&code", margin = 14))
    }

    /**
     * Use case: an object in the raw notation sets a field the class does not declare, and an object of an unknown class
     * is folded.
     * Expected: the unknown setting is shown with its value only, in front of the others; without a class only `{...}`
     * is shown. Nothing fails.
     */
    fun testRawBodyWithUnknownFieldOrClass() {
        val text = "a OP ::= {NL    &code 1,NL    &other 7NL  }".replace("NL", NEWLINE)

        assertEquals(" 7 CODE 1 ", placeholderOf(twoFields, text, "&code"))
        assertEquals("...", placeholderOf("X ::= INTEGER", text, "&code"))
    }

    private fun checkWithSyntaxBodyStaysAsItIs() {
        val text = "a OP ::= {\n    ARGUMENT INTEGER\n    CODE 1\n  }"

        assertEquals(" ARGUMENT INTEGER CODE 1 ", placeholderOf(twoFields, text, "ARGUMENT"))
    }
}
