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

package org.pcsoft.intellij.plugin.asn1.language.feature.documentation

import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase

/**
 * Integration test of the quick documentation over the sample files of the parser.
 */
class AsnDocCommentDocumentationIT : BasePlatformTestCase() {
    private val provider = AsnDocCommentDocumentationProvider()

    private fun documentEveryDeclaration(path: String) {
        val text = checkNotNull(javaClass.getResource(path)) { "missing $path" }.readText().replace("\r\n", "\n")
        myFixture.configureByText("sample.asn", text)
        val declarations = PsiTreeUtil.collectElements(myFixture.file) { AsnDocumentationSupport.isDocumentable(it) }

        assertTrue(declarations.size > 10)
        for (declaration in declarations) {
            assertNotNull(declaration.text, provider.generateDoc(declaration, null))
            assertNotNull(declaration.text, provider.getQuickNavigateInfo(declaration, null))
        }
    }

    /**
     * Use case: the documentation of every declaration of the complete sample with all supported syntax.
     * Expected: every declaration has one, nothing fails.
     */
    fun testCompleteSample() = documentEveryDeclaration("/parsing/AsnCompleteSyntax.asn")

    /**
     * Use case: the documentation of every declaration of the sample with content mistakes, broken documentation
     * comments included.
     * Expected: every declaration has one, nothing fails.
     */
    fun testErrorSample() = documentEveryDeclaration("/parsing/AsnSemanticErrors.asn")
}
