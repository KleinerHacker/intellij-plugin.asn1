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

/**
 * Integration test of the formatter over two files: `formatting/AsnUnformatted.asn` is badly formatted on purpose
 * (wrong spaces, line breaks and indents in the header and in the body, `::=` without spaces, comments, a string over
 * two lines, a structure without any indent, tags spread over lines or with superfluous spaces, also with a block
 * comment inside), `formatting/AsnFormatted.asn` is what the formatter makes of it with
 * the default code style settings of ASN.1.
 */
class AsnFormatterFileTest : BasePlatformTestCase() {
    private fun resource(path: String): String {
        val resource = checkNotNull(javaClass.getResource(path)) { "Missing test resource $path" }
        return resource.readText().replace("\r\n", "\n")
    }

    private fun format(text: String): String {
        myFixture.configureByText(AsnFileType, text)
        WriteCommandAction.runWriteCommandAction(project) {
            CodeStyleManager.getInstance(project).reformat(myFixture.file)
        }
        return myFixture.file.text
    }

    private fun parserErrors(text: String): List<String> {
        val file = myFixture.configureByText(AsnFileType, text)
        return PsiTreeUtil.findChildrenOfType(file, PsiErrorElement::class.java)
            .map { "${it.errorDescription} at '${text.substring(it.textOffset).take(40)}'" }
    }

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

    /**
     * Use case: both files are valid ASN.1, the formatter must work on a correct tree.
     * Expected: no parser error in the badly formatted file and none in the expected one.
     */
    fun testBothFilesParseWithoutError() {
        assertEquals(emptyList<String>(), parserErrors(resource(UNFORMATTED)))
        assertEquals(emptyList<String>(), parserErrors(resource(FORMATTED)))
    }

    /**
     * Use case: the badly formatted file is reformatted with the default settings.
     * Expected: the result is exactly the expected file.
     */
    fun testUnformattedFileIsFormatted() {
        assertEquals(resource(FORMATTED), format(resource(UNFORMATTED)))
    }

    /**
     * Use case: the expected file is reformatted again.
     * Expected: nothing changes, the formatted layout is stable.
     */
    fun testFormattedFileStaysTheSame() {
        assertEquals(resource(FORMATTED), format(resource(FORMATTED)))
    }

    /**
     * Use case: the formatter must only change whitespace, never a token.
     * Expected: without whitespace the formatted text is the text of the badly formatted file, so the line break inside
     * the string and its value are the same.
     */
    fun testOnlyWhitespaceChanged() {
        val before = resource(UNFORMATTED)

        val after = format(before)

        assertEquals(before.filterNot { it.isWhitespace() }, after.filterNot { it.isWhitespace() })
        assertTrue(after.contains("\"first line\n        second line\""))
    }

    private companion object {
        const val UNFORMATTED = "/formatting/AsnUnformatted.asn"
        const val FORMATTED = "/formatting/AsnFormatted.asn"
    }
}
