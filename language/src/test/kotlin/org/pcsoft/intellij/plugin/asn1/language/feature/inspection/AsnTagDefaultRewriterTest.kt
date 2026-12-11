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

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTagSupport
import org.pcsoft.intellij.plugin.asn1.language.types.AsnTagDefault

/**
 * Tests for [AsnTagDefaultRewriter] beyond the sample module of [AsnSetTagDefaultIntentionTest]: nested lists,
 * components of type `CHOICE`, incomplete text, the edit of the module header and the application of edits.
 */
class AsnTagDefaultRewriterTest : BasePlatformTestCase() {
    private fun moduleOf(text: String): PsiElement {
        val file = myFixture.configureByText("test.asn", text)
        return AsnTagSupport.moduleOf(file.findElementAt(0)!!)!!
    }

    private fun rewrite(text: String, target: AsnTagDefault?, choice: AsnTagDefaultChoice): String {
        val analysis = AsnTagDefaultRewriter.analyze(moduleOf(text), target)
        return AsnTagDefaultRewriter.applyTo(text, AsnTagDefaultRewriter.editsOf(analysis, choice))
    }

    /**
     * Use case: `AUTOMATIC TAGS` is changed to `EXPLICIT TAGS` keeping the meaning, with a list nested in a component
     * of another list and a component of type `CHOICE`.
     * Expected: every list gets its automatic tags written; `IMPLICIT` is written except for the component of type
     * `CHOICE`, which automatic tagging tags explicitly.
     */
    fun testNestedListsAndChoiceComponents() {
        assertEquals(
            "M DEFINITIONS EXPLICIT TAGS ::= BEGIN " +
                "n SEQUENCE { o [0] IMPLICIT SEQUENCE { p [0] IMPLICIT INTEGER }, q [1] CHOICE { r [0] IMPLICIT BOOLEAN } } " +
                "::= { o { p 1 }, q r: TRUE } END",
            rewrite(
                "M DEFINITIONS AUTOMATIC TAGS ::= BEGIN " +
                    "n SEQUENCE { o SEQUENCE { p INTEGER }, q CHOICE { r BOOLEAN } } ::= { o { p 1 }, q r: TRUE } END",
                AsnTagDefault.EXPLICIT,
                AsnTagDefaultChoice.KEEP_MEANING,
            ),
        )
    }

    /**
     * Use case: a list with a tagged component, an empty list and a component without type when `AUTOMATIC TAGS` is
     * changed to `IMPLICIT TAGS`.
     * Expected: the tagged list is not tagged automatically and stays; the empty list has nothing to tag.
     */
    fun testListsThatAreNotTaggedAutomatically() {
        val text = "M DEFINITIONS AUTOMATIC TAGS ::= BEGIN " +
            "a SEQUENCE { x [3] INTEGER, y BOOLEAN } ::= { x 1, y TRUE } b SEQUENCE { } ::= { } END"
        val analysis = AsnTagDefaultRewriter.analyze(moduleOf(text), AsnTagDefault.IMPLICIT)
        assertEmpty(analysis.listsLosingAutomaticTags)
        assertFalse(analysis.needsDecision)
        assertEquals(text.replace("AUTOMATIC", "IMPLICIT"), rewrite(text, AsnTagDefault.IMPLICIT, AsnTagDefaultChoice.KEEP_MEANING))
    }

    /**
     * Use case: incomplete text - a tag without `]`, a module without `END`, a module without body and an empty
     * module, for every target and every choice.
     * Expected: no exception; a tag without `]` is not counted, there is no place to write its mode.
     */
    fun testIncompleteText() {
        val unclosed = AsnTagDefaultRewriter.analyze(moduleOf("M DEFINITIONS ::= BEGIN a [0 INTEGER ::= 1 END"), AsnTagDefault.IMPLICIT)
        assertEmpty(unclosed.tagsChangingMode)

        for (text in listOf("M DEFINITIONS ::= BEGIN a [0] INTEGER", "M DEFINITIONS ::=", "M DEFINITIONS ::= BEGIN END")) {
            for (target in listOf(AsnTagDefault.EXPLICIT, AsnTagDefault.IMPLICIT, AsnTagDefault.AUTOMATIC, null)) {
                val analysis = AsnTagDefaultRewriter.analyze(moduleOf(text), target)
                for (choice in AsnTagDefaultChoice.entries) AsnTagDefaultRewriter.editsOf(analysis, choice)
            }
        }
    }

    /**
     * Use case: the edit of the module header with and without a written tag default, behind an encoding reference
     * default, and the removal of a missing tag default.
     * Expected: the tag default is replaced, removed with the whitespace in front of it, or inserted behind
     * `DEFINITIONS` or the encoding reference default; nothing to remove gives no edit.
     */
    fun testHeaderEdit() {
        val replaced = "M DEFINITIONS AUTOMATIC TAGS ::= BEGIN END"
        assertEquals(
            "M DEFINITIONS IMPLICIT TAGS ::= BEGIN END",
            AsnTagDefaultRewriter.applyTo(replaced, listOfNotNull(AsnTagDefaultRewriter.headerEditOf(moduleOf(replaced), AsnTagDefault.IMPLICIT))),
        )
        assertEquals(
            "M DEFINITIONS ::= BEGIN END",
            AsnTagDefaultRewriter.applyTo(replaced, listOfNotNull(AsnTagDefaultRewriter.headerEditOf(moduleOf(replaced), null))),
        )
        val encoding = "M DEFINITIONS XER INSTRUCTIONS ::= BEGIN END"
        assertEquals(
            "M DEFINITIONS XER INSTRUCTIONS EXPLICIT TAGS ::= BEGIN END",
            AsnTagDefaultRewriter.applyTo(encoding, listOfNotNull(AsnTagDefaultRewriter.headerEditOf(moduleOf(encoding), AsnTagDefault.EXPLICIT))),
        )
        assertNull(AsnTagDefaultRewriter.headerEditOf(moduleOf("M DEFINITIONS ::= BEGIN END"), null))
    }

    /**
     * Use case: edits in arbitrary order - an insertion, a replacement and a deletion - applied to a text and to a
     * document.
     * Expected: they are applied from the end, so every offset refers to the original text.
     */
    fun testApplyEdits() {
        val edits = listOf(
            AsnTextEdit(TextRange(0, 1), "X"),
            AsnTextEdit(TextRange(6, 9), ""),
            AsnTextEdit(TextRange.from(3, 0), "+"),
        )
        assertEquals("Xbc+def", AsnTagDefaultRewriter.applyTo("abcdefghi", edits))
        myFixture.configureByText("test.asn", "abcdefghi")
        WriteCommandAction.runWriteCommandAction(project) {
            AsnTagDefaultRewriter.applyTo(myFixture.editor.document, edits)
        }
        assertEquals("Xbc+def", myFixture.editor.document.text)
    }
}
