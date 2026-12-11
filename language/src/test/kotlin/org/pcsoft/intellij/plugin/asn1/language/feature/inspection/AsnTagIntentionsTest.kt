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

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.AsnBundle

/**
 * Tests for the intentions on tags: [AsnToggleTagModeIntention], the subclasses of [AsnSetTagClassIntention] and
 * [AsnSetTagDefaultIntention], [AsnNumberComponentTagsIntention] and [AsnRemoveComponentTagsIntention]. They are
 * looked up by their text, so their registration in the descriptor is covered as well.
 */
class AsnTagIntentionsTest : BasePlatformTestCase() {
    private fun module(body: String, header: String = "") = "M DEFINITIONS $header::= BEGIN $body END"

    private fun intentions(text: String): List<String> {
        myFixture.configureByText("test.asn", text)
        return myFixture.availableIntentions.map { it.text }
    }

    private fun apply(text: String, intention: String, expected: String) {
        myFixture.configureByText("test.asn", text)
        myFixture.launchAction(myFixture.findSingleIntention(intention))
        myFixture.checkResult(expected)
    }

    private fun toggle(mode: String) = AsnBundle.message("intention.tag.toggle-mode", mode)

    private fun tagClass(keyword: String) = AsnBundle.message("intention.tag.class", keyword)

    private val contextSpecific = AsnBundle.message("intention.tag.class.context-specific")

    private fun setDefault(phrase: String) = AsnBundle.message("intention.tag-default.set", phrase)

    private val removeDefault = AsnBundle.message("intention.tag-default.remove")

    private val numberTags = AsnBundle.message("intention.component-tags.number")

    private val removeTags = AsnBundle.message("intention.component-tags.remove")

    /**
     * Use case: the mode of a tag is switched, written and not written, in modules with different tag defaults.
     * Expected: a written mode is replaced by its opposite; without one, the opposite of the mode the tag has by the
     * tag default is written behind the tag.
     */
    fun testToggleMode() {
        apply(module("x [0<caret>] INTEGER ::= 1"), toggle("IMPLICIT"), module("x [0] IMPLICIT INTEGER ::= 1"))
        apply(
            module("x [0<caret>] INTEGER ::= 1", "AUTOMATIC TAGS "),
            toggle("EXPLICIT"),
            module("x [0] EXPLICIT INTEGER ::= 1", "AUTOMATIC TAGS "),
        )
        apply(module("x [0] EXPL<caret>ICIT INTEGER ::= 1"), toggle("IMPLICIT"), module("x [0] IMPLICIT INTEGER ::= 1"))
        apply(module("x [APPLICATION 1] IMP<caret>LICIT INTEGER ::= 1"), toggle("EXPLICIT"), module("x [APPLICATION 1] EXPLICIT INTEGER ::= 1"))
    }

    /**
     * Use case: the mode of a tag in front of an untagged `CHOICE` (X.680 (07/2002) clause 30.8).
     * Expected: `IMPLICIT` is never offered there; a written `IMPLICIT` can be switched to `EXPLICIT`.
     */
    fun testToggleModeInFrontOfChoice() {
        assertDoesntContain(intentions(module("x [0<caret>] CHOICE { a INTEGER } ::= a: 1")), toggle("IMPLICIT"))
        assertDoesntContain(intentions(module("x [0] EXPL<caret>ICIT CHOICE { a INTEGER } ::= a: 1")), toggle("IMPLICIT"))
        apply(
            module("x [0] IMPL<caret>ICIT CHOICE { a INTEGER } ::= a: 1"),
            toggle("EXPLICIT"),
            module("x [0] EXPLICIT CHOICE { a INTEGER } ::= a: 1"),
        )
    }

    /**
     * Use case: the caret outside of a tag, or in a tag without its closing bracket.
     * Expected: the intention to switch the mode is not offered.
     */
    fun testToggleModeNotOffered() {
        val texts = intentions(module("x [0] INT<caret>EGER ::= 1")) + intentions(module("x [0<caret> INTEGER ::= 1"))
        assertDoesntContain(texts, toggle("IMPLICIT"), toggle("EXPLICIT"))
    }

    /**
     * Use case: the class of a tag is changed to every other class.
     * Expected: the class keyword is written, replaced or removed; the number and the mode are kept.
     */
    fun testSetClass() {
        apply(module("x [<caret>0] IMPLICIT INTEGER ::= 1"), tagClass("APPLICATION"), module("x [APPLICATION 0] IMPLICIT INTEGER ::= 1"))
        apply(module("x [APPLICATION<caret> 0] INTEGER ::= 1"), tagClass("PRIVATE"), module("x [PRIVATE 0] INTEGER ::= 1"))
        apply(module("x [PRIVATE<caret> 0] INTEGER ::= 1"), contextSpecific, module("x [0] INTEGER ::= 1"))
        apply(module("x [<caret>0] INTEGER ::= 1"), tagClass("UNIVERSAL"), module("x [UNIVERSAL 0] INTEGER ::= 1"))
        apply(module("n INTEGER ::= 2 x [<caret>n] INTEGER ::= 1"), tagClass("APPLICATION"), module("n INTEGER ::= 2 x [APPLICATION n] INTEGER ::= 1"))
    }

    /**
     * Use case: the intentions on the class are asked for on a tag of a class, and on a tag without number.
     * Expected: the class the tag has is not offered, the others are; without a number none is offered.
     */
    fun testSetClassOfferedForOtherClassesOnly() {
        val texts = intentions(module("x [APPLICATION<caret> 0] INTEGER ::= 1"))
        assertDoesntContain(texts, tagClass("APPLICATION"))
        assertContainsElements(texts, contextSpecific, tagClass("PRIVATE"), tagClass("UNIVERSAL"))
        assertDoesntContain(intentions(module("x [<caret>] INTEGER ::= 1")), contextSpecific, tagClass("APPLICATION"))
    }

    /**
     * Use case: the tag default is set in a header without one, behind an encoding reference, and replaced.
     * Expected: it is inserted behind `DEFINITIONS` or behind the encoding reference, or the written one is replaced.
     */
    fun testSetTagDefault() {
        apply("M DEFINI<caret>TIONS ::= BEGIN END", setDefault("IMPLICIT TAGS"), "M DEFINITIONS IMPLICIT TAGS ::= BEGIN END")
        apply(
            "M DEFINI<caret>TIONS XER INSTRUCTIONS ::= BEGIN END",
            setDefault("AUTOMATIC TAGS"),
            "M DEFINITIONS XER INSTRUCTIONS AUTOMATIC TAGS ::= BEGIN END",
        )
        apply("M DEFINITIONS AUTO<caret>MATIC TAGS ::= BEGIN END", setDefault("EXPLICIT TAGS"), "M DEFINITIONS EXPLICIT TAGS ::= BEGIN END")
        apply("M DEFINITIONS AUTO<caret>MATIC TAGS ::= BEGIN END", removeDefault, "M DEFINITIONS ::= BEGIN END")
    }

    /**
     * Use case: the intentions on the tag default are asked for in a header with and without a tag default, and
     * inside the module body.
     * Expected: the written default and, without a default, its removal are not offered; inside the body none is.
     */
    fun testSetTagDefaultOffered() {
        val none = intentions("M DEFINI<caret>TIONS ::= BEGIN END")
        assertContainsElements(none, setDefault("EXPLICIT TAGS"), setDefault("IMPLICIT TAGS"), setDefault("AUTOMATIC TAGS"))
        assertDoesntContain(none, removeDefault)

        val implicit = intentions("M DEFINITIONS IMPLICIT TAGS<caret> ::= BEGIN END")
        assertDoesntContain(implicit, setDefault("IMPLICIT TAGS"))
        assertContainsElements(implicit, removeDefault, setDefault("EXPLICIT TAGS"))

        val body = intentions("M DEFINITIONS ::= BEGIN x INT<caret>EGER ::= 1 END")
        assertDoesntContain(body, removeDefault, setDefault("EXPLICIT TAGS"), setDefault("AUTOMATIC TAGS"))
    }

    /**
     * Use case: the components of a `SEQUENCE` are numbered, some of them tagged already, on the keyword and inside
     * the list.
     * Expected: every component gets `[0]`, `[1]`, ... in its order; existing tags and modes are replaced.
     */
    fun testNumberComponentTags() {
        apply(
            module("p SEQ<caret>UENCE { name UTF8String, age INTEGER } ::= { name \"Max\", age 42 }"),
            numberTags,
            module("p SEQUENCE { name [0] UTF8String, age [1] INTEGER } ::= { name \"Max\", age 42 }"),
        )
        apply(
            module("p CHOICE { a [APPLICATION 7] IMPLICIT INTEGER, b<caret> BOOLEAN, c [3] [4] NULL } ::= b: TRUE"),
            numberTags,
            module("p CHOICE { a [0] INTEGER, b [1] BOOLEAN, c [2] NULL } ::= b: TRUE"),
        )
    }

    /**
     * Use case: the tags of all components of a `SET` are removed, with modes and several tags per component.
     * Expected: only the types stay; untagged components are not changed.
     */
    fun testRemoveComponentTags() {
        apply(
            module("p S<caret>ET { a [0] IMPLICIT INTEGER, b [1] [2] BOOLEAN, c NULL } ::= { a 1, b TRUE, c NULL }"),
            removeTags,
            module("p SET { a INTEGER, b BOOLEAN, c NULL } ::= { a 1, b TRUE, c NULL }"),
        )
    }

    /**
     * Use case: the intentions on component tags are asked for on a list without tags, an empty list and a type
     * without components.
     * Expected: numbering is offered for any component, removing only if a component is tagged; neither on the
     * empty list or outside a list.
     */
    fun testComponentTagIntentionsOffered() {
        val untagged = intentions(module("p SEQ<caret>UENCE { a INTEGER } ::= { a 1 }"))
        assertContainsElements(untagged, numberTags)
        assertDoesntContain(untagged, removeTags)
        assertDoesntContain(intentions(module("p SEQ<caret>UENCE { } ::= { }")), numberTags, removeTags)
        assertDoesntContain(intentions(module("p INT<caret>EGER ::= 1")), numberTags, removeTags)
    }
}
