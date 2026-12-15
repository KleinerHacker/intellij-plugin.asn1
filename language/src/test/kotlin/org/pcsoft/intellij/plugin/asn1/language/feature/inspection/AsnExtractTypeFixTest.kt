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

import com.intellij.codeInsight.template.impl.TemplateManagerImpl
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.AsnBundle

/**
 * Tests for the weak warning of the annotator for a structure written out in a value assignment and its quickfix
 * [AsnExtractTypeFix], which does the same as [AsnExtractTypeIntention].
 */
class AsnExtractTypeFixTest : BasePlatformTestCase() {
    /**
     * Lets the in place rename stay open, as in the editor; without it the test mode finishes every template at once.
     */
    override fun setUp() {
        super.setUp()
        TemplateManagerImpl.setTemplateTesting(testRootDisposable)
    }

    private fun module(body: String) = "M DEFINITIONS ::= BEGIN $body END"

    private fun warnings(text: String): List<String> {
        myFixture.configureByText("test.asn", text)
        return myFixture.doHighlighting()
            .filter { it.severity == HighlightSeverity.WEAK_WARNING }
            .mapNotNull { it.description }
            .filter { it.contains("should be defined as their own types") }
    }

    private fun message(keyword: String) = AsnBundle.message("annotator.value-assignment.structure-inline", keyword)

    private fun normalized(): String = myFixture.file.text.replace(Regex("\\s+"), " ")

    /**
     * Use case: `SEQUENCE`, `SET` and `CHOICE` are written out as the type of a value assignment, plain and tagged.
     * Expected: one weak warning per structure, naming its keyword.
     */
    fun testStructureWrittenOutIsReported() {
        assertEquals(listOf(message("SEQUENCE")), warnings(module("x SEQUENCE { a INTEGER } ::= { a 1 }")))
        assertEquals(listOf(message("SET")), warnings(module("x SET { a INTEGER } ::= { a 1 }")))
        assertEquals(listOf(message("CHOICE")), warnings(module("x CHOICE { a INTEGER } ::= a: 1")))
        assertEquals(listOf(message("SEQUENCE")), warnings(module("x [0] SEQUENCE { a INTEGER } ::= { a 1 }")))
    }

    /**
     * Use case: types that are no structure written out: builtin types, `SEQUENCE OF`, `SET OF`, a reference to a type
     * assignment, a structure inside of a type assignment and a structure nested in a structure.
     * Expected: no warning for these; the nested one is covered by the warning of the outer one only.
     */
    fun testNoWarningWhereNoStructureIsWrittenOut() {
        assertTrue(warnings(module("x INTEGER ::= 5")).isEmpty())
        assertTrue(warnings(module("x SEQUENCE OF INTEGER ::= { 1 }")).isEmpty())
        assertTrue(warnings(module("x SET OF INTEGER ::= { 1 }")).isEmpty())
        assertTrue(warnings(module("P ::= SEQUENCE { a INTEGER } x P ::= { a 1 }")).isEmpty())
        assertEquals(
            listOf(message("SEQUENCE")),
            warnings(module("x SEQUENCE { b SEQUENCE { a INTEGER } } ::= { b { a 1 } }")),
        )
    }

    /**
     * Use case: the file is incomplete: no type, an open brace, no `::=`, empty.
     * Expected: the check does not throw; a type that is missing gets no warning.
     */
    fun testIncompleteInputDoesNotThrow() {
        assertTrue(warnings(module("x ::= 5")).isEmpty())
        assertTrue(warnings(module("x")).isEmpty())
        assertTrue(warnings("").isEmpty())
        warnings("M DEFINITIONS ::= BEGIN x SEQUENCE {")
        warnings("M DEFINITIONS ::= BEGIN x SET { a INTEGER ::=")
    }

    /**
     * Use case: the quickfix of the warning is applied to each of the three structures.
     * Expected: the structure becomes the type assignment `X`, the value assignment is typed with `X`, the in place
     * rename of the new name is running, and the text has no error afterwards.
     */
    fun testQuickfixExtractsTheStructure() {
        val cases = listOf(
            "SEQUENCE { a INTEGER }" to "{ a 1 }",
            "SET { a INTEGER }" to "{ a 1 }",
            "CHOICE { a INTEGER }" to "a: 1",
            "[0] SEQUENCE { a INTEGER }" to "{ a 1 }",
        )
        for ((type, value) in cases) {
            myFixture.configureByText("test.asn", module("x <caret>$type ::= $value"))
            myFixture.doHighlighting()
            val fix = myFixture.getAllQuickFixes().first { it.text == AsnBundle.message("quickfix.type.extract") }
            myFixture.launchAction(fix)
            assertEquals(type, module("X ::= $type x X ::= $value"), normalized())
            assertNotNull(TemplateManagerImpl.getTemplateState(myFixture.editor))
            TemplateManagerImpl.getTemplateState(myFixture.editor)?.gotoEnd(false)
            assertTrue(
                type,
                myFixture.doHighlighting().none { it.severity == HighlightSeverity.ERROR },
            )
        }
    }

    /**
     * Use case: the caret stands in a structure written out; both the warning and the intention could offer the action.
     * Expected: only the quickfix of the warning is offered, the intention is not (no doubled entry).
     */
    fun testIntentionIsNotOfferedBesideTheWarning() {
        myFixture.configureByText("test.asn", module("x <caret>SEQUENCE { a INTEGER } ::= { a 1 }"))
        myFixture.doHighlighting()
        val texts = myFixture.availableIntentions.map { it.text }
        assertContainsElements(texts, AsnBundle.message("quickfix.type.extract"))
        assertDoesntContain(texts, AsnBundle.message("intention.type.extract"))
    }

    /**
     * Use case: the type of a value assignment is no structure, the caret stands in it.
     * Expected: the intention is offered, a quickfix of the warning is not.
     */
    fun testIntentionIsOfferedWhereNoWarningIs() {
        myFixture.configureByText("test.asn", module("x <caret>INTEGER ::= 5"))
        myFixture.doHighlighting()
        val texts = myFixture.availableIntentions.map { it.text }
        assertContainsElements(texts, AsnBundle.message("intention.type.extract"))
        assertDoesntContain(texts, AsnBundle.message("quickfix.type.extract"))
    }
}
