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
 * Tests for the folding of the body of an information object: it folds between its braces over several lines, is expanded
 * by default and shown as `...`.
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
        assertEquals("...", builder.getPlaceholderText(regions.single().element))
        assertFalse(builder.isCollapsedByDefault(regions.single().element))
    }
}
