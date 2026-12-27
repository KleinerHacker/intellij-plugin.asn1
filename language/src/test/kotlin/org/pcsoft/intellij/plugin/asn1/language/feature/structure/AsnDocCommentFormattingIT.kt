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
import com.intellij.psi.PsiErrorElement
import com.intellij.psi.codeStyle.CodeStyleManager
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType
import org.pcsoft.intellij.plugin.asn1.language.feature.documentation.AsnDocCommentMarkdown
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnBlockComment
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocCommentContent

/**
 * Integration test of *Reformat Code* over the complete sample with all supported syntax and its documentation
 * comments.
 */
class AsnDocCommentFormattingIT : BasePlatformTestCase() {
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

    private fun documentation(): List<AsnDocCommentContent> =
        PsiTreeUtil.findChildrenOfType(myFixture.file, AsnBlockComment::class.java)
            .map { comment -> AsnDocCommentMarkdown.contentOf(comment.text) { null } }

    private fun reformat() {
        WriteCommandAction.runWriteCommandAction(project) {
            CodeStyleManager.getInstance(project).reformat(myFixture.file)
        }
    }

    /**
     * Use case: the complete sample with unformatted documentation comments is reformatted, then reformatted again.
     * Expected: no parser error, the quick documentation of every comment shows the same as before, the tags are
     * aligned and the second run changes nothing.
     */
    fun testCompleteSample() {
        val path = "/parsing/AsnCompleteSyntax.asn"
        val text = checkNotNull(javaClass.getResource(path)) { "missing $path" }.readText().replace("\r\n", "\n")
        myFixture.configureByText(AsnFileType, text)
        val before = documentation()
        assertTrue(before.size > 10)

        reformat()
        val result = myFixture.file.text

        assertEmpty(PsiTreeUtil.findChildrenOfType(myFixture.file, PsiErrorElement::class.java))
        assertEquals(before, documentation())
        assertTrue(result, result.contains("* @field opcode    which operation is called\n"))
        assertTrue(result, result.contains("* @field argument  what it is called with\n"))
        reformat()
        assertEquals(result, myFixture.file.text)
    }
}
