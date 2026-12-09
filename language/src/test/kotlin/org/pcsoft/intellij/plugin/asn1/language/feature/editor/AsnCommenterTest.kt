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

import com.intellij.openapi.actionSystem.IdeActions
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiWhiteSpace
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase

/**
 * Tests for [org.pcsoft.intellij.plugin.asn1.language.feature.AsnCommenter], driven by the editor actions "Comment with Line Comment" and "Comment with Block
 * Comment".
 */
class AsnCommenterTest : BasePlatformTestCase() {
    /**
     * Use case: several lines are marked and the line comment action is invoked.
     * Expected: every marked line gets a `--` prefix, the others stay untouched.
     */
    fun testCommentsSelectedLines() {
        doLineComment(
            "M DEFINITIONS ::= BEGIN\n<selection>a INTEGER ::= 1\nb INTEGER ::= 2</selection>\nEND",
            "M DEFINITIONS ::= BEGIN\n--a INTEGER ::= 1\n--b INTEGER ::= 2\nEND",
        )
    }

    /**
     * Use case: several commented lines are marked and the line comment action is invoked.
     * Expected: the `--` prefix is removed from every marked line.
     */
    fun testUncommentsSelectedLines() {
        doLineComment(
            "M DEFINITIONS ::= BEGIN\n<selection>--a INTEGER ::= 1\n--b INTEGER ::= 2</selection>\nEND",
            "M DEFINITIONS ::= BEGIN\na INTEGER ::= 1\nb INTEGER ::= 2\nEND",
        )
    }

    /**
     * Use case: the line comment action is invoked without a selection.
     * Expected: the line of the caret is commented.
     */
    fun testCommentsLineOfCaret() {
        doLineComment("a INTEGER <caret>::= 1\nb INTEGER ::= 2", "--a INTEGER ::= 1\nb INTEGER ::= 2")
    }

    /**
     * Use case: an indented line comment is uncommented.
     * Expected: only the marker is removed, the indentation stays.
     */
    fun testUncommentsIndentedLine() {
        doLineComment("    --a INTEGER ::= 1<caret>", "    a INTEGER ::= 1")
    }

    /**
     * Use case: a line with a trailing comment is commented. A `--` prefix would end at the trailing comment and turn
     * its text into code.
     * Expected: the line is wrapped in a block comment and nothing but comments is left; a second invocation restores
     * the original line.
     */
    fun testLineWithTrailingCommentUsesBlockComment() {
        myFixture.configureByText("test.asn", "<selection>a INTEGER ::= 1 -- note</selection>")
        myFixture.performEditorAction(IdeActions.ACTION_COMMENT_LINE)
        myFixture.checkResult("/*a INTEGER ::= 1 -- note*/")
        assertOnlyComments()

        myFixture.performEditorAction(IdeActions.ACTION_COMMENT_LINE)
        myFixture.checkResult("a INTEGER ::= 1 -- note")
    }

    /**
     * Use case: a line whose string value contains `--` is commented.
     * Expected: the line is wrapped in a block comment.
     */
    fun testLineWithDoubleHyphenInStringUsesBlockComment() {
        doLineComment("a UTF8String ::= \"x--y\"<caret>", "/*a UTF8String ::= \"x--y\"*/")
    }

    /**
     * Use case: a line has code behind a closed comment (`-- a -- b`), so it is not commented as a whole.
     * Expected: the action comments it instead of removing the first marker.
     */
    fun testPartlyCommentedLineIsCommented() {
        doLineComment("-- a -- b INTEGER ::= 1<caret>", "/*-- a -- b INTEGER ::= 1*/")
    }

    /**
     * Use case: a handwritten comment closed by a second `--` is uncommented.
     * Expected: both markers are removed.
     */
    fun testUncommentRemovesClosingMarker() {
        doLineComment("--a INTEGER ::= 1--<caret>", "a INTEGER ::= 1")
    }

    /**
     * Use case: a selection mixes a comment line and a code line.
     * Expected: both are commented, and a second invocation restores the original text.
     */
    fun testMixedSelectionRoundTrip() {
        myFixture.configureByText("test.asn", "<selection>-- header\na INTEGER ::= 1</selection>")
        myFixture.performEditorAction(IdeActions.ACTION_COMMENT_LINE)
        myFixture.checkResult("/*-- header*/\n--a INTEGER ::= 1")

        myFixture.performEditorAction(IdeActions.ACTION_COMMENT_LINE)
        myFixture.checkResult("-- header\na INTEGER ::= 1")
    }

    /**
     * Use case: a line with `--` and an unbalanced block comment delimiter is commented; a block comment around it
     * would stay unterminated.
     * Expected: a line comment is used.
     */
    fun testUnbalancedBlockDelimiterUsesLineComment() {
        doLineComment("a -- see /*<caret>", "--a -- see /*")
    }

    /**
     * Use case: the line comment action is invoked on incomplete input (empty file, opening brace only, unterminated
     * block comment).
     * Expected: no exception; an empty file has no line to comment and stays empty, every other line gets the marker.
     */
    fun testIncompleteInput() {
        doLineComment("<caret>", "")
        doLineComment("{<caret>", "--{")
        doLineComment("/* open<caret>", "--/* open")
    }

    /**
     * Use case: a part of a line is marked and the block comment action is invoked.
     * Expected: the selection is wrapped in a block comment.
     */
    fun testCommentsSelectionWithBlockComment() {
        myFixture.configureByText("test.asn", "a INTEGER ::= <selection>1</selection>")
        myFixture.performEditorAction(IdeActions.ACTION_COMMENT_BLOCK)
        myFixture.checkResult("a INTEGER ::= /*1*/")
    }

    /**
     * Use case: a marked block comment, containing a nested one, is toggled off.
     * Expected: only the outer delimiters are removed.
     */
    fun testUncommentsSelectedBlockComment() {
        myFixture.configureByText("test.asn", "a INTEGER ::= <selection>/*1 /*x*/*/</selection>")
        myFixture.performEditorAction(IdeActions.ACTION_COMMENT_BLOCK)
        myFixture.checkResult("a INTEGER ::= 1 /*x*/")
    }

    private fun doLineComment(before: String, after: String) {
        myFixture.configureByText("test.asn", before)
        myFixture.performEditorAction(IdeActions.ACTION_COMMENT_LINE)
        myFixture.checkResult(after)
    }

    private fun assertOnlyComments() {
        val code = PsiTreeUtil.collectElements(myFixture.file) { it.firstChild == null }
            .filterNot { it is PsiComment || it is PsiWhiteSpace || it.textLength == 0 }
        assertEmpty(code)
    }
}
