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

package org.pcsoft.intellij.plugin.asn1.language.feature.structure

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.psi.codeStyle.CodeStyleManager
import com.intellij.testFramework.fixtures.BasePlatformTestCase

/**
 * Tests for the formatting of tags by [AsnFormattingBlock]: a tag always stands in one line, with its fixed spaces.
 */
class AsnFormatterTagTest : BasePlatformTestCase() {
    private fun format(text: String): String {
        myFixture.configureByText("test.asn", text)
        WriteCommandAction.runWriteCommandAction(project) {
            CodeStyleManager.getInstance(project).reformat(myFixture.file)
        }
        return myFixture.file.text
    }

    private fun module(body: String) = "M DEFINITIONS ::= BEGIN\n$body\nEND"

    /**
     * Use case: tags written with superfluous spaces around their parts.
     * Expected: no space inside the brackets, one between class and number and in front of the mode, none behind
     * the minus sign of a number.
     */
    fun testSpacesInsideTag() {
        val result = format(module("x [   APPLICATION    10   ]    IMPLICIT INTEGER ::= 1\ny [ - 1 ] INTEGER ::= 1"))
        assertTrue(result, result.contains("x [APPLICATION 10] IMPLICIT INTEGER ::= 1"))
        assertTrue(result, result.contains("y [-1] INTEGER ::= 1"))
    }

    /**
     * Use case: a tag whose parts, including its mode, are spread over several lines.
     * Expected: the tag is joined into one line, `[APPLICATION 10] IMPLICIT`.
     */
    fun testTagIsJoinedIntoOneLine() {
        val result = format(module("x [\n  APPLICATION\n  10\n]\n  IMPLICIT INTEGER ::= 1"))
        assertTrue(result, result.contains("x [APPLICATION 10] IMPLICIT INTEGER ::= 1"))
    }

    /**
     * Use case: several tags in front of one type, each spread over lines, and a tag in a component.
     * Expected: every tag is joined into its own line form.
     */
    fun testEveryTagIsJoined() {
        val result = format(module("x [\n10\n] EXPLICIT [11\n] EXPLICIT INTEGER ::= 1\ny SEQUENCE { a [\n0\n] INTEGER } ::= { a 1 }"))
        assertTrue(result, result.contains("x [10] EXPLICIT [11] EXPLICIT INTEGER ::= 1"))
        assertTrue(result, result.contains("a [0] INTEGER"))
    }

    /**
     * Use case: a block comment inside a tag, spread over lines.
     * Expected: the comment is joined into the line of the tag with one space around it.
     */
    fun testBlockCommentIsJoined() {
        val result = format(module("x [\n/* class */\nAPPLICATION\n10\n] INTEGER ::= 1"))
        assertTrue(result, result.contains("x [ /* class */ APPLICATION 10] INTEGER ::= 1"))
    }

    /**
     * Use case: a line comment inside a tag.
     * Expected: the line ends behind the comment, since nothing can be joined to it; the rest of the tag follows in the
     * next line and nothing is lost.
     */
    fun testLineCommentEndsTheLine() {
        val result = format(module("x [APPLICATION -- class\n10] INTEGER ::= 1"))
        assertTrue(result, result.contains("[APPLICATION -- class\n"))
        assertTrue(result, result.contains("10] INTEGER ::= 1"))
    }

    /**
     * Use case: an incomplete tag while typing, missing its number or its closing bracket.
     * Expected: the formatter does not fail and keeps the text of the tag.
     */
    fun testIncompleteTag() {
        assertTrue(format(module("x [APPLICATION ] INTEGER ::= 1")).contains("APPLICATION"))
        assertTrue(format(module("x [0 INTEGER ::= 1")).contains("[0"))
        assertTrue(format(module("x [")).contains("["))
    }

    /**
     * Use case: an already formatted tag is formatted again.
     * Expected: the text does not change any more.
     */
    fun testFormattingIsIdempotent() {
        val once = format(module("x [\n  PRIVATE 3 ]\n EXPLICIT [ 4 ] INTEGER ::= 1"))
        assertEquals(once, format(once))
    }
}
