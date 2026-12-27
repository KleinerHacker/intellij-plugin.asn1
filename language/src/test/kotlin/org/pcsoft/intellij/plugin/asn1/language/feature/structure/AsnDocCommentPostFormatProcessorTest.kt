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

package org.pcsoft.intellij.plugin.asn1.language.feature.structure

import com.intellij.application.options.CodeStyle
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.psi.codeStyle.CodeStyleManager
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnBlockComment
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnCodeStyleSettings

/**
 * Tests for [AsnDocCommentPostFormatProcessor]: the documentation comments at *Reformat Code*.
 */
class AsnDocCommentPostFormatProcessorTest : BasePlatformTestCase() {
    private val written = "/**\n* Doc.\n* @note: x\n*/"
    private val laidOut = "    /**\n     * Doc.\n     *\n     * @note  x\n     */\n"
    private val module = "M DEFINITIONS ::= BEGIN\n$written\na INTEGER ::= 1\n$written\nb INTEGER ::= 2\nEND\n"

    override fun setUp() {
        super.setUp()
        CodeStyle.setTemporarySettings(project, CodeStyle.createTestSettings(CodeStyle.getSettings(project)))
    }

    override fun tearDown() {
        try {
            CodeStyle.dropTemporarySettings(project)
        } finally {
            super.tearDown()
        }
    }

    private fun write(action: () -> Unit) = WriteCommandAction.runWriteCommandAction(project, action)

    private fun reformat(text: String): String {
        myFixture.configureByText(AsnFileType, text)
        write { CodeStyleManager.getInstance(project).reformat(myFixture.file) }
        return myFixture.file.text
    }

    /**
     * Use case: a module with two documentation comments is reformatted, then reformatted again.
     * Expected: both comments are laid out at the indent of their declarations, the second run changes nothing.
     */
    fun testReformatCodeLaysOutEveryComment() {
        val result = reformat(module)

        assertTrue(result, result.contains("${laidOut}    a INTEGER ::= 1"))
        assertTrue(result, result.contains("${laidOut}    b INTEGER ::= 2"))
        assertEquals(result, reformat(result))
    }

    /**
     * Use case: only the first declaration is selected and reformatted.
     * Expected: its comment is laid out, the other one stays as it is.
     */
    fun testSelectionLaysOutOnlyItsComment() {
        myFixture.configureByText(AsnFileType, module)
        val end = module.indexOf("a INTEGER ::= 1") + "a INTEGER ::= 1".length

        write { CodeStyleManager.getInstance(project).reformatText(myFixture.file, module.indexOf("/**"), end) }

        val result = myFixture.file.text
        assertTrue(result, result.contains("* @note  x"))
        assertTrue(result, result.contains("$written\nb INTEGER ::= 2"))
    }

    /**
     * Use case: the layout of the documentation comments is turned off in the code style settings.
     * Expected: the lines of the comments stay as they are.
     */
    fun testSwitchedOff() {
        CodeStyle.getSettings(project).getCustomSettings(AsnCodeStyleSettings::class.java).FORMAT_DOC_COMMENTS = false

        val result = reformat(module)

        assertTrue(result, result.contains("* Doc.\n* @note: x\n*/"))
    }

    /**
     * Use case: a documentation comment stands behind a declaration in its line.
     * Expected: it stays as it is.
     */
    fun testCommentBehindCodeStays() {
        val comment = "/** behind\n * @note: x\n */"

        val result = reformat("M DEFINITIONS ::= BEGIN\n    a INTEGER ::= 1 $comment\nEND\n")

        assertTrue(result, result.contains(comment))
    }

    /**
     * Use case: the IDE formats single elements, a comment or the element around it.
     * Expected: the comments are laid out and the returned element is the valid one in the tree.
     */
    fun testSingleElements() {
        val processor = AsnDocCommentPostFormatProcessor()
        val file = myFixture.configureByText(AsnFileType, "M DEFINITIONS ::= BEGIN\n    $written\n    a INTEGER ::= 1\nEND\n")
        val comment = checkNotNull(PsiTreeUtil.findChildOfType(file, AsnBlockComment::class.java))

        write {
            val result = processor.processElement(comment, CodeStyle.getSettings(file))
            assertTrue(result.isValid)
            assertTrue(result.text, result.text.contains("* @note  x"))
            assertSame(file, processor.processElement(file, CodeStyle.getSettings(file)))
        }
    }
}
