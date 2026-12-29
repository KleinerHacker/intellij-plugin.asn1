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

package org.pcsoft.intellij.plugin.asn1.language.feature.reference

import com.intellij.psi.PsiNamedElement
import com.intellij.testFramework.fixtures.BasePlatformTestCase

/**
 * Tests for [AsnDocRefReference] and [AsnDocFieldReference]: navigating from the names of a documentation comment to
 * what they name, and renaming.
 */
class AsnDocCommentReferenceTest : BasePlatformTestCase() {
    private fun module(body: String) = "M DEFINITIONS ::= BEGIN\n$body\nEND"

    private fun resolvedName(body: String): String? {
        myFixture.configureByText("M.asn", module(body))
        return (myFixture.getReferenceAtCaretPositionWithAssertion().resolve() as? PsiNamedElement)?.name
    }

    /**
     * Use case: `@ref` names a type, a value, a class, an object and an object set.
     * Expected: each resolves to its assignment.
     */
    fun testReferenceToEveryKindOfDefinition() {
        val definitions = "T ::= INTEGER\nv INTEGER ::= 1\nC ::= CLASS { &a INTEGER }\n" +
            "o C ::= { &a 1 }\nS C ::= { o }"
        for (name in listOf("T", "v", "C", "o", "S")) {
            assertEquals(name, name, resolvedName("/** @ref <caret>$name */\nX ::= INTEGER\n$definitions"))
        }
    }

    /**
     * Use case: `@field` names a component of the documented type.
     * Expected: the reference resolves to that component.
     */
    fun testReferenceToAComponent() {
        assertEquals("age", resolvedName("/** @field <caret>age */\nP ::= SEQUENCE { name UTF8String, age INTEGER }"))
    }

    /**
     * Use case: a component of the element type of a `SEQUENCE OF` is renamed.
     * Expected: the name behind `@field` in front of the collection follows.
     */
    fun testRenameComponentOfTheElementType() {
        myFixture.configureByText(
            "M.asn",
            module("/** @field a */\nItems ::= SEQUENCE OF Item\nItem ::= SEQUENCE { <caret>a INTEGER }"),
        )

        myFixture.renameElementAtCaret("b")

        myFixture.checkResult(module("/** @field b */\nItems ::= SEQUENCE OF Item\nItem ::= SEQUENCE { b INTEGER }"))
    }

    /**
     * Use case: a type named twice in one documentation comment is renamed.
     * Expected: the declaration, its use and both names in the comment are changed, other names stay.
     */
    fun testRenameChangesEveryNameInTheComment() {
        myFixture.configureByText(
            "M.asn",
            module("/** @ref Level and @ref Other, again @ref Level */\nA ::= Level\n<caret>Level ::= INTEGER\nOther ::= INTEGER"),
        )

        myFixture.renameElementAtCaret("Priority")

        myFixture.checkResult(
            module("/** @ref Priority and @ref Other, again @ref Priority */\nA ::= Priority\nPriority ::= INTEGER\nOther ::= INTEGER"),
        )
    }

    /**
     * Use case: a component is renamed which `@field` describes.
     * Expected: the name in the comment follows, a `@ref` of the same name to something else stays.
     */
    fun testRenameComponentChangesTheFieldTag() {
        myFixture.configureByText(
            "M.asn",
            module("age INTEGER ::= 1\n/** @ref age\n * @field age: years */\nP ::= SEQUENCE { <caret>age INTEGER }"),
        )

        myFixture.renameElementAtCaret("years")

        myFixture.checkResult(
            module("age INTEGER ::= 1\n/** @ref age\n * @field years: years */\nP ::= SEQUENCE { years INTEGER }"),
        )
    }

    /**
     * Use case: a component described with `@field` and with `@param` is renamed.
     * Expected: both names follow.
     */
    fun testRenameChangesFieldAndParam() {
        myFixture.configureByText("M.asn", module("/** @field a\n * @param a */\nP ::= SEQUENCE { <caret>a INTEGER }"))

        myFixture.renameElementAtCaret("b")

        myFixture.checkResult(module("/** @field b\n * @param b */\nP ::= SEQUENCE { b INTEGER }"))
    }

    /**
     * Use case: the rename starts on the name inside the comment.
     * Expected: declaration and comment are renamed together.
     */
    fun testRenameFromTheComment() {
        myFixture.configureByText("M.asn", module("/** @ref Le<caret>vel */\nA ::= INTEGER\nLevel ::= INTEGER"))

        myFixture.renameElementAtCaret("Priority")

        myFixture.checkResult(module("/** @ref Priority */\nA ::= INTEGER\nPriority ::= INTEGER"))
    }

    /**
     * Use case: an ordinary block comment with the same text.
     * Expected: it has no reference.
     */
    fun testOrdinaryCommentHasNoReference() {
        myFixture.configureByText("M.asn", module("/* @ref <caret>A */\nA ::= INTEGER"))

        assertNull(myFixture.file.findReferenceAt(myFixture.caretOffset))
    }

    /**
     * Use case: `@see` names a definition.
     * Expected: the reference resolves to it, like the one of `@ref`.
     */
    fun testReferenceBehindSee() {
        assertEquals("T", resolvedName("/** @see <caret>T */\nX ::= INTEGER\nT ::= INTEGER"))
    }

    /**
     * Use case: `@see` with free text whose first word is no definition.
     * Expected: there is no reference and nothing is reported.
     */
    fun testNoReferenceForFreeText() {
        configure("/** @see <caret>ITU-T X.680 */\nX ::= INTEGER")

        assertNull(myFixture.file.findReferenceAt(myFixture.caretOffset))
    }

    /**
     * Use case: a type which `@see` and `@ref` name is renamed.
     * Expected: both names follow.
     */
    fun testRenameChangesSeeAndRef() {
        configure("/** @see Level\n * @ref Level */\nA ::= INTEGER\n<caret>Level ::= INTEGER")

        myFixture.renameElementAtCaret("Priority")

        myFixture.checkResult(module("/** @see Priority\n * @ref Priority */\nA ::= INTEGER\nPriority ::= INTEGER"))
    }

    private fun configure(body: String) {
        myFixture.configureByText("M.asn", module(body))
    }
}
