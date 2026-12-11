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
 * Tests for [AsnMultipleModulesInspection]: every module of a file behind the first one is reported as weak warning
 * on its module name, with the quick fix to move it into a file of its own.
 */
class AsnMultipleModulesInspectionTest : BasePlatformTestCase() {
    override fun setUp() {
        super.setUp()
        myFixture.enableInspections(AsnMultipleModulesInspection::class.java)
    }

    private fun warnings(text: String, fileName: String = "A.asn"): List<HighlightInfo> {
        myFixture.configureByText(fileName, text)
        val prefix = AsnBundle.message("inspection.module.multiple.problem", "\u0000").substringBefore('\u0000')
        return myFixture.doHighlighting(HighlightSeverity.WEAK_WARNING)
            .filter { it.severity == HighlightSeverity.WEAK_WARNING && it.description?.startsWith(prefix) == true }
    }

    /**
     * Use case: a file with a single module.
     * Expected: no warning.
     */
    fun testSingleModuleIsNotReported() {
        assertEmpty(warnings("A DEFINITIONS ::= BEGIN END"))
    }

    /**
     * Use case: a file with three modules.
     * Expected: two warnings, exactly on the names of the second and the third module; the first is not marked.
     */
    fun testEveryModuleBehindTheFirstIsReportedOnItsName() {
        val text = "A DEFINITIONS ::= BEGIN END\nB DEFINITIONS ::= BEGIN END\nC DEFINITIONS ::= BEGIN END"
        val infos = warnings(text).sortedBy { it.startOffset }

        assertEquals(listOf("B", "C"), infos.map { text.substring(it.startOffset, it.endOffset) })
        assertEquals(AsnBundle.message("inspection.module.multiple.problem", "B"), infos[0].description)
    }

    /**
     * Use case: a second module and no file named like it.
     * Expected: the quick fix to move it into a file of its own is offered.
     */
    fun testMoveFixIsOffered() {
        warnings("A DEFINITIONS ::= BEGIN END\nB DEFINITIONS ::= BEGIN END")

        assertContainsElements(
            myFixture.getAllQuickFixes().map { it.text },
            AsnBundle.message("quickfix.module.move-to-file", "B"),
        )
    }

    /**
     * Use case: a second module and a file named like it already exists in the same directory.
     * Expected: the module is still reported, but the move fix is not offered.
     */
    fun testExistingTargetFileOffersNoMoveFix() {
        myFixture.addFileToProject("B.asn", "")
        assertEquals(1, warnings("A DEFINITIONS ::= BEGIN END\nB DEFINITIONS ::= BEGIN END").size)

        assertDoesntContain(
            myFixture.getAllQuickFixes().map { it.text },
            AsnBundle.message("quickfix.module.move-to-file", "B"),
        )
    }

    /**
     * Use case: incomplete files - empty, comment only, an opening brace only, text ending inside a comment, a
     * second module cut off after its name, and every prefix of a file with two modules.
     * Expected: no exception; a second module that already has a name is reported.
     */
    fun testIncompleteTextDoesNotFail() {
        assertEmpty(warnings(""))
        assertEmpty(warnings("-- comment only"))
        assertEmpty(warnings("{"))
        assertEmpty(warnings("/* open comment"))
        assertEquals(1, warnings("A DEFINITIONS ::= BEGIN END\nB").size)
        val complete = "A DEFINITIONS ::= BEGIN END\nB DEFINITIONS ::= BEGIN END"
        for (length in 0..complete.length) {
            warnings(complete.substring(0, length))
        }
    }
}
