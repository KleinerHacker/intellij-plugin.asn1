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

package org.pcsoft.intellij.plugin.asn1.language.feature.inspection

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.AsnBundle

/**
 * Tests for [AsnRenameFileToModuleNameFix]: the file is renamed to the name of its first module, its extension and
 * its text stay as they are.
 */
class AsnRenameFileToModuleNameFixTest : BasePlatformTestCase() {
    override fun setUp() {
        super.setUp()
        myFixture.enableInspections(AsnModuleFileNameInspection::class.java)
    }

    private fun applyFix(fileName: String, moduleName: String, text: String) {
        myFixture.configureByText(fileName, text)
        myFixture.doHighlighting()
        val fix = myFixture.getAllQuickFixes().first { it.text == AsnBundle.message("quickfix.file.rename", moduleName) }
        myFixture.launchAction(fix)
    }

    /**
     * Use case: a `.asn` file whose module is named differently.
     * Expected: the file is named like the module, the extension `asn` stays, the text is unchanged.
     */
    fun testFileIsRenamedKeepingTheAsnExtension() {
        val text = "Right-Name DEFINITIONS ::= BEGIN END"
        applyFix("Wrong.asn", "Right-Name", text)

        assertEquals("Right-Name.asn", myFixture.file.name)
        assertEquals(text, myFixture.file.text)
    }

    /**
     * Use case: a `.asn1` file whose module is named differently.
     * Expected: the file is named like the module, the extension `asn1` stays.
     */
    fun testFileIsRenamedKeepingTheAsn1Extension() {
        applyFix("Wrong.asn1", "Right", "Right DEFINITIONS ::= BEGIN END")

        assertEquals("Right.asn1", myFixture.file.name)
    }

    /**
     * Use case: the file differs from its module only in the case of letters.
     * Expected: the file is renamed to the exact spelling of the module name.
     */
    fun testCaseOnlyRename() {
        applyFix("right.asn", "Right", "Right DEFINITIONS ::= BEGIN END")

        assertEquals("Right.asn", myFixture.file.name)
    }
}
