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
 * Tests for [AsnRenameModuleToFileNameFix]: the name of the first module is replaced by the file name without its
 * extension, everything else of the file stays as it is.
 */
class AsnRenameModuleToFileNameFixTest : BasePlatformTestCase() {
    override fun setUp() {
        super.setUp()
        myFixture.enableInspections(AsnModuleFileNameInspection::class.java)
    }

    private fun applyFix(
        fileName: String,
        targetName: String,
        text: String,
        key: String = "quickfix.module.rename",
    ): String {
        myFixture.configureByText(fileName, text)
        myFixture.doHighlighting()
        val fix = myFixture.getAllQuickFixes().first { it.text == AsnBundle.message(key, targetName) }
        myFixture.launchAction(fix)
        return myFixture.file.text
    }

    /**
     * Use case: a module named differently from its file, with an object identifier and a body.
     * Expected: only the module name is replaced by the file name; the file name itself is unchanged.
     */
    fun testModuleIsRenamedToTheFileName() {
        val result = applyFix(
            "Target-Module.asn",
            "Target-Module",
            "Other { iso(1) } DEFINITIONS ::= BEGIN\n    a INTEGER ::= 1\nEND",
        )

        assertEquals("Target-Module { iso(1) } DEFINITIONS ::= BEGIN\n    a INTEGER ::= 1\nEND", result)
        assertEquals("Target-Module.asn", myFixture.file.name)
    }

    /**
     * Use case: the module name starts with a lower case letter and differs from the file name.
     * Expected: it is replaced by the (valid) file name, so the module name becomes a proper module reference.
     */
    fun testLowerCaseModuleNameIsReplaced() {
        val result = applyFix("Target.asn1", "Target", "other DEFINITIONS ::= BEGIN END")

        assertEquals("Target DEFINITIONS ::= BEGIN END", result)
    }

    /**
     * Use case: the file name is no valid module reference (lower case start, underscore).
     * Expected: the module is renamed to the adapted file name, and the file is renamed to it as well, keeping its
     * extension.
     */
    fun testModuleAndFileAreRenamedToTheAdaptedFileName() {
        val result = applyFix(
            "my_module.asn1",
            "My-module",
            "Other DEFINITIONS ::= BEGIN END",
            "quickfix.module-and-file.rename",
        )

        assertEquals("My-module DEFINITIONS ::= BEGIN END", result)
        assertEquals("My-module.asn1", myFixture.file.name)
    }

    /**
     * Use case: the file name differs from a valid module reference only in the case of its first letter.
     * Expected: the module gets the upper case name and the case of the file name is corrected likewise.
     */
    fun testCaseOfTheFileNameIsCorrected() {
        val result = applyFix("test.asn", "Test", "Other DEFINITIONS ::= BEGIN END", "quickfix.module-and-file.rename")

        assertEquals("Test DEFINITIONS ::= BEGIN END", result)
        assertEquals("Test.asn", myFixture.file.name)
    }

    /**
     * Use case: the file name is no valid module reference and a file of the adapted name exists.
     * Expected: only the module is renamed to the adapted name, the file keeps its name.
     */
    fun testOnlyTheModuleIsRenamedIfTheAdaptedFileExists() {
        myFixture.addFileToProject("Test.asn", "")
        val result = applyFix("test.asn", "Test", "Other DEFINITIONS ::= BEGIN END")

        assertEquals("Test DEFINITIONS ::= BEGIN END", result)
        assertEquals("test.asn", myFixture.file.name)
    }

    /**
     * Use case: two modules, the first named differently from the file.
     * Expected: only the first module is renamed, the second keeps its name.
     */
    fun testOnlyTheFirstModuleIsRenamed() {
        val result = applyFix("Target.asn", "Target", "A DEFINITIONS ::= BEGIN END\nB DEFINITIONS ::= BEGIN END")

        assertEquals("Target DEFINITIONS ::= BEGIN END\nB DEFINITIONS ::= BEGIN END", result)
    }
}
