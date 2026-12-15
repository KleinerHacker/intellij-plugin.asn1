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

import com.intellij.codeInsight.CodeInsightSettings
import com.intellij.codeInsight.highlighting.BraceMatchingUtil
import com.intellij.openapi.actionSystem.IdeActions
import com.intellij.testFramework.fixtures.BasePlatformTestCase

/**
 * Tests for the small editing features in type assignments (`Name ::= Type`): the brace matcher, the quote handler
 * and the commenter work there as in value assignments.
 */
class AsnTypeAssignmentEditingTest : BasePlatformTestCase() {
    /**
     * Use case: the caret stands at the braces and the brackets of a type assignment.
     * Expected: the partner is found in both directions, for `{}` and for the tag brackets.
     */
    fun testBraceMatching() {
        val text = "M DEFINITIONS ::= BEGIN A ::= [0] SEQUENCE { a INTEGER (1..2) } END"
        for ((open, close) in listOf('{' to '}', '[' to ']', '(' to ')')) {
            val openOffset = text.indexOf(open)
            val closeOffset = text.indexOf(close)
            myFixture.configureByText("test.asn", text.substring(0, openOffset) + "<caret>" + text.substring(openOffset))
            assertEquals(open.toString(), closeOffset, BraceMatchingUtil.getMatchedBraceOffset(myFixture.editor, true, myFixture.file))
            myFixture.configureByText("test.asn", text.substring(0, closeOffset) + "<caret>" + text.substring(closeOffset))
            assertEquals(close.toString(), openOffset, BraceMatchingUtil.getMatchedBraceOffset(myFixture.editor, false, myFixture.file))
        }
    }

    /**
     * Use case: a string is typed as the `DEFAULT` of a component whose type is a type assignment.
     * Expected: the closing quote is inserted like for a written out type.
     */
    fun testQuoteInDefaultOfReferencedType() {
        val settings = CodeInsightSettings.getInstance()
        val original = settings.AUTOINSERT_PAIR_QUOTE
        settings.AUTOINSERT_PAIR_QUOTE = true
        try {
            myFixture.configureByText(
                "test.asn",
                "M DEFINITIONS ::= BEGIN Name ::= UTF8String P ::= SEQUENCE { n Name DEFAULT <caret> } END",
            )
            myFixture.type('"')
            myFixture.checkResult(
                "M DEFINITIONS ::= BEGIN Name ::= UTF8String P ::= SEQUENCE { n Name DEFAULT \"<caret>\" } END",
            )
        } finally {
            settings.AUTOINSERT_PAIR_QUOTE = original
        }
    }

    /**
     * Use case: lines with type assignments are commented and uncommented by the line comment action.
     * Expected: the `--` marker is added to and removed from the lines of the type assignments.
     */
    fun testLineComment() {
        myFixture.configureByText(
            "test.asn",
            "M DEFINITIONS ::= BEGIN\n<selection>A ::= INTEGER\nB ::= A</selection>\nEND",
        )
        myFixture.performEditorAction(IdeActions.ACTION_COMMENT_LINE)
        myFixture.checkResult("M DEFINITIONS ::= BEGIN\n--A ::= INTEGER\n--B ::= A\nEND")
        myFixture.performEditorAction(IdeActions.ACTION_COMMENT_LINE)
        myFixture.checkResult("M DEFINITIONS ::= BEGIN\nA ::= INTEGER\nB ::= A\nEND")
    }

    /**
     * Use case: a type assignment is commented out with a block comment.
     * Expected: the selection is surrounded by the block comment markers.
     */
    fun testBlockComment() {
        myFixture.configureByText("test.asn", "M DEFINITIONS ::= BEGIN\n<selection>A ::= INTEGER</selection>\nEND")
        myFixture.performEditorAction(IdeActions.ACTION_COMMENT_BLOCK)
        myFixture.checkResult("M DEFINITIONS ::= BEGIN\n/*A ::= INTEGER*/\nEND")
    }
}
