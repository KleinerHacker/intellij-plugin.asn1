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

import com.intellij.psi.PsiManager
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.AsnBundle

/**
 * Tests for [AsnMoveModuleToFileFix]: a module behind the first one is moved into a new file named like the module,
 * with the extension of the current file, and removed from the current file.
 */
class AsnMoveModuleToFileFixTest : BasePlatformTestCase() {
    override fun setUp() {
        super.setUp()
        myFixture.enableInspections(AsnMultipleModulesInspection::class.java)
    }

    private fun applyFix(fileName: String, moduleName: String, text: String) {
        myFixture.configureByText(fileName, text)
        myFixture.doHighlighting()
        val fix = myFixture.getAllQuickFixes()
            .first { it.text == AsnBundle.message("quickfix.module.move-to-file", moduleName) }
        myFixture.launchAction(fix)
    }

    private fun textOf(fileName: String): String? {
        val virtualFile = myFixture.findFileInTempDir(fileName) ?: return null
        return PsiManager.getInstance(project).findFile(virtualFile)?.text
    }

    /**
     * Use case: two modules in a `.asn` file, the second one with a body, separated by a blank line.
     * Expected: a new file `B.asn` holds the second module; the current file keeps only the first module.
     */
    fun testLastModuleIsMovedToANewFile() {
        applyFix(
            "A.asn",
            "B",
            "A DEFINITIONS ::= BEGIN END\n\nB DEFINITIONS ::= BEGIN\n    b INTEGER ::= 1\nEND\n",
        )

        assertEquals("A DEFINITIONS ::= BEGIN END\n", myFixture.file.text)
        assertEquals("B DEFINITIONS ::= BEGIN\n    b INTEGER ::= 1\nEND\n", textOf("B.asn"))
    }

    /**
     * Use case: three modules, the middle one is moved.
     * Expected: the first and the third module stay in the current file with their separation; the middle one
     * moves into `B.asn`.
     */
    fun testMiddleModuleIsMoved() {
        applyFix(
            "A.asn",
            "B",
            "A DEFINITIONS ::= BEGIN END\n\nB DEFINITIONS ::= BEGIN END\n\nC DEFINITIONS ::= BEGIN END\n",
        )

        assertEquals("A DEFINITIONS ::= BEGIN END\n\nC DEFINITIONS ::= BEGIN END\n", myFixture.file.text)
        assertEquals("B DEFINITIONS ::= BEGIN END\n", textOf("B.asn"))
    }

    /**
     * Use case: two modules in a `.asn1` file.
     * Expected: the new file gets the extension `asn1` as well.
     */
    fun testNewFileKeepsTheAsn1Extension() {
        applyFix("A.asn1", "B", "A DEFINITIONS ::= BEGIN END\nB DEFINITIONS ::= BEGIN END")

        assertEquals("B DEFINITIONS ::= BEGIN END\n", textOf("B.asn1"))
        assertNull(textOf("B.asn"))
    }
}
