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

import com.intellij.codeInsight.daemon.impl.HighlightInfo
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.AsnBundle

/**
 * Tests for [AsnModuleFileNameInspection]: the name of the first module of a file is compared with the file name
 * without its extension; a difference is reported as weak warning on the module name, with the fitting quick fixes.
 */
class AsnModuleFileNameInspectionTest : BasePlatformTestCase() {
    override fun setUp() {
        super.setUp()
        myFixture.enableInspections(AsnModuleFileNameInspection::class.java)
    }

    private fun warnings(fileName: String, text: String): List<HighlightInfo> {
        myFixture.configureByText(fileName, text)
        val prefix = AsnBundle.message("inspection.module.file-name.problem", "\u0000", "\u0000").substringBefore('\u0000')
        return myFixture.doHighlighting(HighlightSeverity.WEAK_WARNING)
            .filter { it.severity == HighlightSeverity.WEAK_WARNING && it.description?.startsWith(prefix) == true }
    }

    private fun fixTexts(): List<String> = myFixture.getAllQuickFixes().map { it.text }

    private val moduleRenamePrefixes: List<String>
        get() = listOf("quickfix.module.rename", "quickfix.module-and-file.rename")
            .map { AsnBundle.message(it, "\u0000").substringBefore('\u0000') }

    private fun hasModuleRename(texts: List<String>): Boolean =
        texts.any { text -> moduleRenamePrefixes.any { text.startsWith(it) } }

    /**
     * Use case: the module is named exactly like the file.
     * Expected: no warning.
     */
    fun testSameNameIsNotReported() {
        assertEmpty(warnings("MyModule.asn", "MyModule DEFINITIONS ::= BEGIN END"))
    }

    /**
     * Use case: the module is named differently from the file.
     * Expected: one weak warning, covering exactly the module name, naming module and file.
     */
    fun testDifferentNameIsReportedOnTheModuleName() {
        val text = "Other DEFINITIONS ::= BEGIN END"
        val infos = warnings("MyModule.asn", text)

        assertEquals(1, infos.size)
        assertEquals("Other", text.substring(infos[0].startOffset, infos[0].endOffset))
        assertEquals(AsnBundle.message("inspection.module.file-name.problem", "Other", "MyModule"), infos[0].description)
    }

    /**
     * Use case: module and file name differ only in the case of a letter.
     * Expected: reported, the comparison is case sensitive.
     */
    fun testCaseDifferenceIsReported() {
        assertEquals(1, warnings("mymodule.asn1", "MyModule DEFINITIONS ::= BEGIN END").size)
    }

    /**
     * Use case: the first module matches the file name, a second module does not.
     * Expected: no warning, only the first module is checked.
     */
    fun testOnlyTheFirstModuleIsChecked() {
        assertEmpty(warnings("A.asn", "A DEFINITIONS ::= BEGIN END\nB DEFINITIONS ::= BEGIN END"))
    }

    /**
     * Use case: the first module does not match the file name, a second module does.
     * Expected: one warning, on the name of the first module.
     */
    fun testFirstModuleIsReportedEvenIfALaterOneMatches() {
        val text = "A DEFINITIONS ::= BEGIN END\nB DEFINITIONS ::= BEGIN END"
        val infos = warnings("B.asn", text)

        assertEquals(1, infos.size)
        assertEquals(0, infos[0].startOffset)
    }

    /**
     * Use case: the file name is a valid module reference and no file named like the module exists.
     * Expected: both quick fixes are offered, renaming the module (only the module, the file name is already valid)
     * and renaming the file.
     */
    fun testBothFixesAreOffered() {
        warnings("Target.asn", "Other DEFINITIONS ::= BEGIN END")
        val texts = fixTexts()

        assertContainsElements(
            texts,
            AsnBundle.message("quickfix.module.rename", "Target"),
            AsnBundle.message("quickfix.file.rename", "Other"),
        )
        assertDoesntContain(texts, AsnBundle.message("quickfix.module-and-file.rename", "Target"))
    }

    /**
     * Use case: the file name starts with a lower case letter, so it is no valid module reference.
     * Expected: module and file are offered to be renamed together to the file name with an upper case first letter;
     * renaming the file to the module name is still offered as well.
     */
    fun testLowerCaseFileNameOffersAdaptedModuleAndFileRename() {
        warnings("lower-case.asn", "Other DEFINITIONS ::= BEGIN END")
        val texts = fixTexts()

        assertContainsElements(
            texts,
            AsnBundle.message("quickfix.module-and-file.rename", "Lower-case"),
            AsnBundle.message("quickfix.file.rename", "Other"),
        )
        assertDoesntContain(texts, AsnBundle.message("quickfix.module.rename", "Lower-case"))
        assertDoesntContain(texts, AsnBundle.message("quickfix.module.rename", "lower-case"))
    }

    /**
     * Use case: the file name is no valid module reference, and a file of the adapted name already exists.
     * Expected: only the module is offered to be renamed to the adapted name, the file is left alone.
     */
    fun testExistingAdaptedFileOffersModuleRenameOnly() {
        myFixture.addFileToProject("Lower-case.asn", "")
        warnings("lower-case.asn", "Other DEFINITIONS ::= BEGIN END")
        val texts = fixTexts()

        assertContainsElements(texts, AsnBundle.message("quickfix.module.rename", "Lower-case"))
        assertDoesntContain(texts, AsnBundle.message("quickfix.module-and-file.rename", "Lower-case"))
    }

    /**
     * Use case: the file name contains characters a module reference may not contain (underscore, dot, several
     * hyphens in a row, a trailing hyphen).
     * Expected: module and file are offered to be renamed to the file name with every such run replaced by one
     * hyphen and none at the end.
     */
    fun testFileNameWithInvalidCharactersOffersAdaptedModuleAndFileRename() {
        warnings("my_module.v2--draft-.asn", "Other DEFINITIONS ::= BEGIN END")

        assertContainsElements(fixTexts(), AsnBundle.message("quickfix.module-and-file.rename", "My-module-v2-draft"))
    }

    /**
     * Use case: the file name starts with a digit or a non-ASCII letter, so no module reference can be derived.
     * Expected: the module is not offered to be renamed, the file still is.
     */
    fun testUnadaptableFileNameOffersNoModuleRename() {
        for (fileName in listOf("1module.asn", "Änderung.asn")) {
            warnings(fileName, "Other DEFINITIONS ::= BEGIN END")
            val texts = fixTexts()

            assertFalse(fileName, hasModuleRename(texts))
            assertContainsElements(texts, AsnBundle.message("quickfix.file.rename", "Other"))
        }
    }

    /**
     * Use case: the module already carries the adapted form of the file name (`Test` in `test.asn`).
     * Expected: still reported, since the names differ; no module rename is offered, it would change nothing.
     */
    fun testModuleWithAdaptedNameOffersNoModuleRename() {
        assertEquals(1, warnings("test.asn", "Test DEFINITIONS ::= BEGIN END").size)
        val texts = fixTexts()

        assertFalse(hasModuleRename(texts))
        assertContainsElements(texts, AsnBundle.message("quickfix.file.rename", "Test"))
    }

    /**
     * Use case: a file named like the module already exists in the same directory.
     * Expected: the file is not offered to be renamed, the module still is.
     */
    fun testExistingTargetFileOffersNoFileRename() {
        myFixture.addFileToProject("Other.asn", "")
        warnings("Target.asn", "Other DEFINITIONS ::= BEGIN END")
        val texts = fixTexts()

        assertDoesntContain(texts, AsnBundle.message("quickfix.file.rename", "Other"))
        assertContainsElements(texts, AsnBundle.message("quickfix.module.rename", "Target"))
    }

    /**
     * Use case: a module name starting with a lower case letter (reported as error elsewhere) differs from the file.
     * Expected: still reported by this inspection on the name.
     */
    fun testLowerCaseModuleNameIsChecked() {
        assertEquals(1, warnings("MyModule.asn", "other DEFINITIONS ::= BEGIN END").size)
    }

    /**
     * Use case: incomplete files - empty, comment only, a module header without name, an opening brace only,
     * text ending inside a comment, and every prefix of a complete module.
     * Expected: no exception; a file without module name yields no warning.
     */
    fun testIncompleteTextDoesNotFail() {
        assertEmpty(warnings("A.asn", ""))
        assertEmpty(warnings("A.asn", "-- comment only"))
        assertEmpty(warnings("A.asn", "DEFINITIONS ::= BEGIN END"))
        assertEmpty(warnings("A.asn", "{"))
        assertEmpty(warnings("A.asn", "/* open comment"))
        val complete = "Other DEFINITIONS ::= BEGIN END"
        for (length in 0..complete.length) {
            warnings("A.asn", complete.substring(0, length))
        }
    }
}
