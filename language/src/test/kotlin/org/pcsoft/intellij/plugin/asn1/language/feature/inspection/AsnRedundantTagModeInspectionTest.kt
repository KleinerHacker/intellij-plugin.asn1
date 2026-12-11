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
import com.intellij.openapi.editor.colors.CodeInsightColors
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.AsnBundle

/**
 * Tests for [AsnRedundantTagModeInspection] and its quick fixes [AsnRemoveTagModeFix] and [AsnRemoveTagDefaultFix]:
 * `IMPLICIT`/`EXPLICIT` behind a tag and `EXPLICIT TAGS` in the module header are greyed out where they repeat what
 * applies anyway (ITU-T X.680 (07/2002) clauses 12.2 and 30.6).
 */
class AsnRedundantTagModeInspectionTest : BasePlatformTestCase() {
    override fun setUp() {
        super.setUp()
        myFixture.enableInspections(AsnRedundantTagModeInspection::class.java)
    }

    private val modePrefix =
        AsnBundle.message("inspection.tag.redundant-mode.problem", "\u0000").substringAfter('\u0000')
    private val defaultMessage = AsnBundle.message("inspection.tag.redundant-default.problem")

    private fun module(body: String, header: String) = "M DEFINITIONS $header::= BEGIN $body END"

    private fun problems(body: String, header: String = ""): List<HighlightInfo> {
        myFixture.configureByText("test.asn", module(body, header))
        return myFixture.doHighlighting(HighlightSeverity.INFORMATION)
            .filter { it.description == defaultMessage || it.description?.endsWith(modePrefix) == true }
    }

    private fun texts(body: String, header: String = ""): List<String> {
        val text = module(body, header)
        return problems(body, header).sortedBy { it.startOffset }.map { text.substring(it.startOffset, it.endOffset) }
    }

    /**
     * Use case: `EXPLICIT` behind tags in a module without a tag default, with `EXPLICIT TAGS` and with the other
     * defaults.
     * Expected: greyed out without a default and with `EXPLICIT TAGS` (where the default itself is greyed out too),
     * not with `IMPLICIT TAGS` or `AUTOMATIC TAGS`.
     */
    fun testRedundantExplicit() {
        val body = "x [10] EXPLICIT [11] EXPLICIT INTEGER ::= 1"
        assertEquals(listOf("EXPLICIT", "EXPLICIT"), texts(body))
        assertEquals(listOf("EXPLICIT TAGS", "EXPLICIT", "EXPLICIT"), texts(body, "EXPLICIT TAGS "))
        assertEmpty(texts(body, "IMPLICIT TAGS "))
        assertEmpty(texts(body, "AUTOMATIC TAGS "))
    }

    /**
     * Use case: `IMPLICIT` behind a tag under every tag default.
     * Expected: greyed out with `IMPLICIT TAGS` and `AUTOMATIC TAGS` only.
     */
    fun testRedundantImplicit() {
        val body = "x [APPLICATION 1] IMPLICIT INTEGER ::= 1"
        assertEmpty(texts(body))
        assertEquals(listOf("IMPLICIT"), texts(body, "IMPLICIT TAGS "))
        assertEquals(listOf("IMPLICIT"), texts(body, "AUTOMATIC TAGS "))
    }

    /**
     * Use case: a mode in front of an untagged `CHOICE`, whose tag is always explicit (X.680 (07/2002) clause 30.6 c).
     * Expected: `EXPLICIT` is greyed out under every default, `IMPLICIT` (an error) never.
     */
    fun testModeInFrontOfChoice() {
        for (header in listOf("", "IMPLICIT TAGS ", "AUTOMATIC TAGS ")) {
            assertEquals(header, listOf("EXPLICIT"), texts("x [0] EXPLICIT CHOICE { a INTEGER } ::= a: 1", header))
            assertEmpty(header, texts("x [0] IMPLICIT CHOICE { a INTEGER } ::= a: 1", header))
        }
    }

    /**
     * Use case: the highlighting of a redundant mode.
     * Expected: like an unused symbol, with the keyword in the message.
     */
    fun testHighlightType() {
        val info = problems("x [0] EXPLICIT INTEGER ::= 1").single()
        assertEquals(CodeInsightColors.NOT_USED_ELEMENT_ATTRIBUTES, info.type.attributesKey)
        assertEquals(AsnBundle.message("inspection.tag.redundant-mode.problem", "EXPLICIT"), info.description)
    }

    /**
     * Use case: the tag defaults `IMPLICIT TAGS` and `AUTOMATIC TAGS`, and a module without tags.
     * Expected: nothing is greyed out.
     */
    fun testNothingRedundant() {
        assertEmpty(texts("x [0] INTEGER ::= 1", "IMPLICIT TAGS "))
        assertEmpty(texts("x [0] INTEGER ::= 1", "AUTOMATIC TAGS "))
        assertEmpty(texts("x INTEGER ::= 1"))
    }

    /**
     * Use case: the quick fix of a redundant mode is applied.
     * Expected: the keyword is removed together with the space in front of it.
     */
    fun testRemoveModeFix() {
        myFixture.configureByText("test.asn", "M DEFINITIONS ::= BEGIN x [0] EXPL<caret>ICIT INTEGER ::= 1 END")
        myFixture.doHighlighting()
        myFixture.launchAction(myFixture.findSingleIntention(AsnBundle.message("quickfix.tag.remove-mode", "EXPLICIT")))
        myFixture.checkResult("M DEFINITIONS ::= BEGIN x [0] INTEGER ::= 1 END")
    }

    /**
     * Use case: the quick fix of a redundant `EXPLICIT TAGS` is applied in a header in one line and in a wrapped one.
     * Expected: the tag default is removed together with the whitespace in front of it, the rest stays as it is.
     */
    fun testRemoveTagDefaultFix() {
        myFixture.configureByText("test.asn", "M DEFINITIONS EXPLICIT <caret>TAGS ::= BEGIN END")
        myFixture.doHighlighting()
        myFixture.launchAction(myFixture.findSingleIntention(AsnBundle.message("quickfix.tag-default.remove")))
        myFixture.checkResult("M DEFINITIONS ::= BEGIN END")

        myFixture.configureByText(
            "test.asn",
            "M DEFINITIONS\n    XER INSTRUCTIONS\n    EXPLICIT <caret>TAGS\n    EXTENSIBILITY IMPLIED\n::= BEGIN END",
        )
        myFixture.doHighlighting()
        myFixture.launchAction(myFixture.findSingleIntention(AsnBundle.message("quickfix.tag-default.remove")))
        myFixture.checkResult("M DEFINITIONS\n    XER INSTRUCTIONS\n    EXTENSIBILITY IMPLIED\n::= BEGIN END")
    }
}
