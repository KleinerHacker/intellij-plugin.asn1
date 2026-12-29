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

package org.pcsoft.intellij.plugin.asn1.language.feature.completion

import com.intellij.codeInsight.editorActions.TypedHandlerDelegate
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.ThreeState
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocTag

/**
 * Tests for the completion inside documentation comments: [AsnDocCommentCompletionContributor],
 * [AsnDocCommentCompletionConfidence] and [AsnDocCommentTypedHandler].
 */
class AsnDocCommentCompletionTest : BasePlatformTestCase() {
    private fun module(body: String) = "M DEFINITIONS ::= BEGIN\n$body\nEND"

    private fun configure(body: String) {
        myFixture.configureByText("M.asn", module(body))
    }

    private fun complete(body: String): List<String> {
        configure(body)
        myFixture.completeBasic()
        return myFixture.lookupElementStrings.orEmpty()
    }

    private val tags = AsnDocTag.entries.map { it.word }

    /**
     * Use case: completion behind "@" at the start of a line in front of a type assignment with components.
     * Expected: every known tag, nothing else.
     */
    fun testTags() {
        assertSameElements(complete("/**\n * @<caret>\n */\nA ::= SEQUENCE { a INTEGER }"), tags)
    }

    /**
     * Use case: completion behind "@" in front of a type without members.
     * Expected: `@field` and `@param` are not offered.
     */
    fun testNoMemberTagsWithoutMembers() {
        assertSameElements(complete("/**\n * @<caret>\n */\nA ::= INTEGER"), tags - "field" - "param")
    }

    /**
     * Use case: completion behind "@" in front of a component.
     * Expected: the tags which only fit a definition are not offered.
     */
    fun testNoDefinitionTagsInFrontOfAComponent() {
        val items = complete("A ::= SEQUENCE {\n/**\n * @<caret>\n */\na INTEGER }")

        assertSameElements(items, tags - setOf("field", "param", "class", "category", "revision"))
    }

    /**
     * Use case: completion behind `@param`.
     * Expected: the components not described yet, also not by `@field`.
     */
    fun testNamesBehindParam() {
        val items = complete(
            "/**\n * @field a\n * @param <caret>\n */\nP ::= SEQUENCE { a INTEGER, b INTEGER, c INTEGER }",
        )

        assertSameElements(items, "b", "c")
    }

    /**
     * Use case: completion behind "@" in the middle of a text.
     * Expected: only `@ref` is inserted, it is the only tag allowed there.
     */
    fun testInlineTag() {
        configure("/** like @<caret> */\nA ::= INTEGER")

        // The platform inserts a single item by itself or shows it in the list, both are fine.
        if (myFixture.completeBasic() != null) {
            assertEquals(listOf("ref"), myFixture.lookupElementStrings)
            myFixture.type('\n')
        }

        val expected = module("/** like @ref <caret> */\nA ::= INTEGER")
        assertEquals(expected.replace("<caret>", ""), myFixture.file.text)
        assertEquals(expected.indexOf("<caret>"), myFixture.caretOffset)
    }

    /**
     * Use case: completion behind `@ref`.
     * Expected: the definitions of the module.
     */
    fun testDefinitionsBehindRef() {
        val items = complete("/** @ref <caret> */\nA ::= INTEGER\nb INTEGER ::= 1\nC ::= CLASS { &a INTEGER }")

        assertSameElements(items, "A", "b", "C")
    }

    /**
     * Use case: completion behind `@field`, one component is described already.
     * Expected: the components not described yet.
     */
    fun testNamesBehindField() {
        val items = complete(
            "/**\n * @field a\n * @field <caret>\n */\nP ::= SEQUENCE { a INTEGER, b INTEGER, c INTEGER }",
        )

        assertSameElements(items, "b", "c")
    }

    /**
     * Use case: a single matching name is completed.
     * Expected: it is inserted into the comment.
     */
    fun testNameIsInserted() {
        configure("/** @field na<caret> */\nP ::= SEQUENCE { name INTEGER }")

        myFixture.completeBasic()

        myFixture.checkResult(module("/** @field name<caret> */\nP ::= SEQUENCE { name INTEGER }"))
    }

    /**
     * Use case: completion in the plain text of a documentation comment and in an ordinary comment.
     * Expected: no tag is offered.
     */
    fun testNothingInPlainText() {
        assertDoesntContain(complete("/** some <caret> */\nA ::= INTEGER"), tags)
        assertDoesntContain(complete("/* @<caret> */\nA ::= INTEGER"), tags)
    }

    /**
     * Use case: "@" or the blank behind `@ref` is typed in a documentation comment.
     * Expected: the handler schedules the popup; elsewhere it leaves the decision to the platform.
     */
    fun testTypedHandler() {
        val handler = AsnDocCommentTypedHandler()
        fun typed(char: Char, body: String): TypedHandlerDelegate.Result {
            configure(body)
            return handler.checkAutoPopup(char, project, myFixture.editor, myFixture.file)
        }

        assertEquals(TypedHandlerDelegate.Result.STOP, typed('@', "/** <caret> */"))
        assertEquals(TypedHandlerDelegate.Result.STOP, typed(' ', "/** @ref<caret> */"))
        assertEquals(TypedHandlerDelegate.Result.STOP, typed(' ', "/** @field:<caret> */"))
        assertEquals(TypedHandlerDelegate.Result.CONTINUE, typed(' ', "/** text<caret> */"))
        assertEquals(TypedHandlerDelegate.Result.CONTINUE, typed('@', "/* <caret> */"))
        assertEquals(TypedHandlerDelegate.Result.CONTINUE, typed('x', "/** <caret> */"))
    }

    /**
     * Use case: the platform asks whether to skip the automatic popup in a comment.
     * Expected: not where a tag is written, otherwise the platform decides.
     */
    fun testConfidence() {
        val confidence = AsnDocCommentCompletionConfidence()
        fun skip(body: String): ThreeState {
            configure(body)
            val offset = myFixture.caretOffset
            val element = checkNotNull(myFixture.file.findElementAt(offset - 1))
            return confidence.shouldSkipAutopopup(myFixture.editor, element, myFixture.file, offset)
        }

        assertEquals(ThreeState.NO, skip("/** @<caret> */"))
        assertEquals(ThreeState.UNSURE, skip("/** text<caret> */"))
        assertEquals(ThreeState.UNSURE, skip("A ::= INTEGER<caret>"))
    }

    /**
     * Use case: completion in the first word behind `@see`.
     * Expected: the definitions of the module.
     */
    fun testNamesBehindSee() {
        assertSameElements(complete("/** @see <caret> */\nAa ::= INTEGER\nAb ::= INTEGER"), "Aa", "Ab")
    }
}
