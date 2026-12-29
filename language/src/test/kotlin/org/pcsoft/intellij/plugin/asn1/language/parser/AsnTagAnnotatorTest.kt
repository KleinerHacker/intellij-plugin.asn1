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

package org.pcsoft.intellij.plugin.asn1.language.parser

import com.intellij.codeInsight.daemon.impl.HighlightInfo
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType

/**
 * Tests for [AsnTagAnnotator]: negative tag numbers, the class `UNIVERSAL`, `IMPLICIT` in front of an untagged
 * `CHOICE` and the distinct tags of `SET`, `CHOICE` and the optional components of `SEQUENCE` (ITU-T X.680 (07/2002)
 * clauses 24.5.1, 26.3, 28.3, 30.2, 30.4 and 30.8), each under every tag default where it matters.
 */
class AsnTagAnnotatorTest : BasePlatformTestCase() {
    private val tagMessages = listOf(
        "annotator.tag.universal", "annotator.tag.number.negative", "annotator.tag.implicit-choice",
        "annotator.tag.implicit-open-type",
    ).map { AsnBundle.message(it) }

    private val duplicatePrefix = AsnBundle.message("annotator.tag.duplicate", "\u0000", "").substringBefore('\u0000')

    private fun highlight(body: String, header: String = ""): List<HighlightInfo> {
        myFixture.configureByText(AsnFileType, "M DEFINITIONS $header::= BEGIN $body END")
        return myFixture.doHighlighting(HighlightSeverity.WARNING)
            .filter { it.description in tagMessages || it.description?.startsWith(duplicatePrefix) == true }
    }

    private fun texts(body: String, header: String = ""): List<String> {
        val text = "M DEFINITIONS $header::= BEGIN $body END"
        return highlight(body, header).sortedBy { it.startOffset }.map { text.substring(it.startOffset, it.endOffset) }
    }

    /**
     * Use case: a tag of the class `UNIVERSAL` (X.680 (07/2002) clause 30.4).
     * Expected: a warning on the class keyword with the quick fix to remove it; the other classes are not reported.
     */
    fun testUniversalClassIsWarned() {
        val infos = highlight("x [UNIVERSAL 2] INTEGER ::= 1")
        assertEquals(1, infos.size)
        assertEquals(HighlightSeverity.WARNING, infos.single().severity)
        assertEquals(AsnBundle.message("annotator.tag.universal"), infos.single().description)
        assertEquals(listOf("UNIVERSAL"), texts("x [UNIVERSAL 2] INTEGER ::= 1"))
        assertEmpty(highlight("x [APPLICATION 2] INTEGER ::= 1 y [PRIVATE 2] INTEGER ::= 1 z [2] INTEGER ::= 1"))
    }

    /**
     * Use case: the quick fix of the class `UNIVERSAL` is applied, with one or several spaces behind it, with a line
     * break behind it and in an incomplete tag without number.
     * Expected: `UNIVERSAL` is removed together with the whitespace behind it, the tag becomes context-specific.
     */
    fun testRemoveUniversalFix() {
        val cases = mapOf(
            "x [UNIVER<caret>SAL 2] INTEGER ::= 1" to "x [2] INTEGER ::= 1",
            "x [UNIVER<caret>SAL   2] IMPLICIT INTEGER ::= 1" to "x [2] IMPLICIT INTEGER ::= 1",
            "x [UNIVER<caret>SAL\n 2] INTEGER ::= 1" to "x [2] INTEGER ::= 1",
            "x [UNIVER<caret>SAL] INTEGER ::= 1" to "x [] INTEGER ::= 1",
        )
        for ((body, expected) in cases) {
            myFixture.configureByText(AsnFileType, "M DEFINITIONS ::= BEGIN $body END")
            myFixture.doHighlighting()
            val fix = myFixture.getAllQuickFixes().single { it.text == AsnBundle.message("quickfix.tag.remove-class", "UNIVERSAL") }
            assertEquals(AsnBundle.message("quickfix.tag.remove-class.family"), fix.familyName)
            myFixture.launchAction(fix)
            myFixture.checkResult("M DEFINITIONS ::= BEGIN $expected END")
        }
    }

    /**
     * Use case: a negative tag number, as a literal and as a reference to a negative `INTEGER` value
     * (X.680 (07/2002) clause 30.2).
     * Expected: an error on the number or on the reference; a non-negative reference is fine.
     */
    fun testNegativeNumber() {
        assertEquals(listOf("-1"), texts("x [-1] INTEGER ::= 1"))
        assertEquals(listOf("n"), texts("n INTEGER ::= -3 x [APPLICATION n] INTEGER ::= 1"))
        assertEmpty(highlight("n INTEGER ::= 3 x [n] INTEGER ::= 1"))
        assertEmpty(highlight("x [unknown] INTEGER ::= 1"))
    }

    /**
     * Use case: `IMPLICIT` in front of an untagged `CHOICE` under every tag default (X.680 (07/2002) clause 30.8).
     * Expected: an error on `IMPLICIT` with the quick fix to remove it; in front of a tagged `CHOICE` it is allowed.
     */
    fun testImplicitOnUntaggedChoice() {
        for (header in listOf("", "EXPLICIT TAGS ", "IMPLICIT TAGS ", "AUTOMATIC TAGS ")) {
            val body = "x [0] IMPLICIT CHOICE { a INTEGER, b BOOLEAN } ::= a: 1"
            assertEquals(header, listOf("IMPLICIT"), texts(body, header))
            assertEquals(HighlightSeverity.ERROR, highlight(body, header).single().severity)
            assertEmpty(header, highlight("x [0] IMPLICIT [1] CHOICE { a INTEGER, b BOOLEAN } ::= a: 1", header))
            assertEmpty(header, highlight("x [0] EXPLICIT CHOICE { a INTEGER, b BOOLEAN } ::= a: 1", header))
            assertEmpty(header, highlight("x [0] CHOICE { a INTEGER, b BOOLEAN } ::= a: 1", header))
        }
    }

    /**
     * Use case: the quick fix of `IMPLICIT` in front of an untagged `CHOICE` is applied.
     * Expected: `IMPLICIT` is removed together with the space in front of it.
     */
    fun testRemoveImplicitFix() {
        myFixture.configureByText(AsnFileType, "M DEFINITIONS ::= BEGIN x [0] IMP<caret>LICIT CHOICE { a INTEGER } ::= a: 1 END")
        myFixture.doHighlighting()
        val fix = myFixture.getAllQuickFixes().single { it.text == AsnBundle.message("quickfix.tag.remove-mode", "IMPLICIT") }
        myFixture.launchAction(fix)
        myFixture.checkResult("M DEFINITIONS ::= BEGIN x [0] CHOICE { a INTEGER } ::= a: 1 END")
    }

    /**
     * Use case: two components of a `SET` and two alternatives of a `CHOICE` with the same tag, written or universal.
     * Expected: an error on the tag of the second one, or on its name if it is not tagged.
     */
    fun testDuplicateTagsInSetAndChoice() {
        assertEquals(listOf("[0]"), texts("x SET { a [0] INTEGER, b [0] BOOLEAN } ::= { a 1, b TRUE }"))
        assertEquals(listOf("b"), texts("x SET { a INTEGER, b INTEGER } ::= { a 1, b 2 }"))
        assertEquals(listOf("b"), texts("x CHOICE { a INTEGER, b INTEGER } ::= a: 1"))
        assertEquals(listOf("[APPLICATION 1]"), texts("x CHOICE { a [APPLICATION 1] INTEGER, b [APPLICATION 1] BOOLEAN } ::= a: 1"))
        assertEmpty(highlight("x SET { a [0] INTEGER, b [1] INTEGER } ::= { a 1, b 2 }"))
        assertEmpty(highlight("x CHOICE { a [0] INTEGER, b [APPLICATION 0] INTEGER } ::= a: 1"))
        assertEmpty(highlight("x SET { a INTEGER, b BOOLEAN } ::= { a 1, b TRUE }"))
    }

    /**
     * Use case: an untagged `CHOICE` inside a `SET`, whose alternatives clash with another component.
     * Expected: the tags of the alternatives count; a tagged `CHOICE` only counts with its own tag.
     */
    fun testUntaggedChoiceContributesItsAlternatives() {
        assertEquals(listOf("b"), texts("x SET { a INTEGER, b CHOICE { c BOOLEAN, d INTEGER } } ::= { a 1, b c: TRUE }"))
        assertEmpty(highlight("x SET { a INTEGER, b [0] CHOICE { c BOOLEAN, d INTEGER } } ::= { a 1, b c: TRUE }"))
    }

    /**
     * Use case: optional components of a `SEQUENCE` (X.680 (07/2002) clause 24.5.1).
     * Expected: an optional component and the component behind it must differ, two mandatory ones need not.
     */
    fun testDuplicateTagsInSequence() {
        assertEquals(listOf("b"), texts("x SEQUENCE { a INTEGER OPTIONAL, b INTEGER } ::= { b 1 }"))
        assertEquals(listOf("c"), texts("x SEQUENCE { a INTEGER OPTIONAL, b BOOLEAN DEFAULT TRUE, c INTEGER } ::= { c 1 }"))
        assertEquals(listOf("[0]"), texts("x SEQUENCE { a [0] INTEGER OPTIONAL, b [0] INTEGER } ::= { b 1 }"))
        assertEmpty(highlight("x SEQUENCE { a INTEGER, b INTEGER } ::= { a 1, b 2 }"))
        assertEmpty(highlight("x SEQUENCE { a INTEGER OPTIONAL, b BOOLEAN, c INTEGER } ::= { b TRUE, c 1 }"))
    }

    /**
     * Use case: lists without written tags in a module with `AUTOMATIC TAGS`, and the same lists with one written tag
     * (X.680 (07/2002) clauses 24.2 and 28.2).
     * Expected: automatic tagging makes the tags distinct; a written tag turns it off, so the clash is reported.
     */
    fun testAutomaticTagging() {
        val automatic = "AUTOMATIC TAGS "
        assertEmpty(highlight("x SET { a INTEGER, b INTEGER } ::= { a 1, b 2 }", automatic))
        assertEmpty(highlight("x CHOICE { a INTEGER, b INTEGER } ::= a: 1", automatic))
        assertEmpty(highlight("x SET { a INTEGER, b CHOICE { c INTEGER, d BOOLEAN } } ::= { a 1, b c: 1 }", automatic))
        assertEquals(listOf("c"), texts("x SET { a [5] INTEGER, b INTEGER, c INTEGER } ::= { a 1, b 2, c 3 }", automatic))
        assertEquals(listOf("b"), texts("x SET { a INTEGER, b INTEGER } ::= { a 1, b 2 }", "IMPLICIT TAGS "))
    }

    /**
     * Use case: `IMPLICIT` in front of an open type (X.681 clause 14.2 c), written out, named by type assignments and in
     * front of a further tag.
     * Expected: an error on `IMPLICIT` in front of an untagged open type only; a value field, an unknown field and a
     * tagged type in between are fine.
     */
    fun testImplicitOnOpenType() {
        val declarations = "OP ::= CLASS { &Arg, &code INTEGER } Open ::= OP.&Arg Tagged ::= [1] OP.&Arg "
        for (type in listOf("OP.&Arg", "Open")) {
            assertEquals(type, listOf("IMPLICIT"), texts("${declarations}A ::= [0] IMPLICIT $type"))
        }
        for (type in listOf("OP.&code", "OP.&Missing", "Tagged", "[1] OP.&Arg", "INTEGER")) {
            assertEmpty(highlight("${declarations}A ::= [0] IMPLICIT $type"))
        }
        assertEmpty(highlight("${declarations}A ::= [0] Open", "IMPLICIT TAGS "))
    }

    /**
     * Use case: components whose tags cannot be determined (a type reference, an unresolved tag number) and
     * incomplete lists.
     * Expected: they are not compared and nothing fails.
     */
    fun testUndeterminedTagsAreSkipped() {
        assertEmpty(highlight("x SET { a Unknown, b Unknown } ::= { }"))
        assertEmpty(highlight("x SET { a [n] INTEGER, b [n] INTEGER } ::= { }"))
        assertEmpty(highlight("x SET { a , b [0] INTEGER } ::= { }"))
        assertEmpty(highlight("x SET { a [ ] INTEGER, b [ ] INTEGER } ::= { }"))
    }
}
