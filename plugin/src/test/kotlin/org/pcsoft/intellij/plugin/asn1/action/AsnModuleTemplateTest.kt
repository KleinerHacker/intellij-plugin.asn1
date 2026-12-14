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

package org.pcsoft.intellij.plugin.asn1.action

import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnModuleFileSupport
import org.pcsoft.intellij.plugin.asn1.language.types.AsnTagDefault

/**
 * Tests for [AsnModuleTemplate]: the created text is a valid module with the entered properties.
 */
class AsnModuleTemplateTest : BasePlatformTestCase() {
    private fun assertValid(settings: AsnModuleSettings) {
        val file = myFixture.configureByText("${settings.moduleName}.asn", AsnModuleTemplate.render(settings))
        assertFalse("syntax error in:\n${file.text}", PsiTreeUtil.hasErrorElements(file))
        val modules = AsnModuleFileSupport.modules(file)
        assertEquals(1, modules.size)
        assertEquals(settings.moduleName, AsnModuleFileSupport.nameElement(modules[0])?.text)
        val errors = myFixture.doHighlighting().filter { it.severity == HighlightSeverity.ERROR }
        assertTrue("errors: ${errors.map { it.description }}", errors.isEmpty())
    }

    /**
     * Use case: only the module name is entered.
     * Expected: the text is exactly the module with an empty body and is valid.
     */
    fun testMinimalModule() {
        val settings = AsnModuleSettings("Test")
        assertEquals("Test DEFINITIONS ::= BEGIN\n\nEND\n", AsnModuleTemplate.render(settings))
        assertValid(settings)
    }

    /**
     * Use case: every property is entered.
     * Expected: the header has the order name, object identifier, encoding reference, tag default, extension default.
     */
    fun testFullModule() {
        val settings = AsnModuleSettings("My-Module", "iso(1) identified-organization(3) 6", "XER", AsnTagDefault.AUTOMATIC, true)
        assertEquals(
            "My-Module { iso(1) identified-organization(3) 6 } DEFINITIONS XER INSTRUCTIONS AUTOMATIC TAGS EXTENSIBILITY IMPLIED ::= BEGIN\n\nEND\n",
            AsnModuleTemplate.render(settings),
        )
        assertValid(settings)
    }

    /**
     * Use case: every tag default, with and without the other properties.
     * Expected: each combination is a valid module.
     */
    fun testAllCombinationsAreValid() {
        for (tagDefault in listOf<AsnTagDefault?>(null) + AsnTagDefault.entries) {
            for (oid in listOf("", "iso(1) 3")) {
                for (encoding in listOf("", "PER")) {
                    for (extensible in listOf(false, true)) {
                        assertValid(AsnModuleSettings("Combination", oid, encoding, tagDefault, extensible))
                    }
                }
            }
        }
    }
}
