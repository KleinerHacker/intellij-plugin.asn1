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

import com.intellij.psi.SyntaxTraverser
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Tests for [AsnExtractTypeMatcher]: which places of a module write the same type as the type to extract, and which
 * only contain it with further tags and constraints.
 */
class AsnExtractTypeMatcherTest : BasePlatformTestCase() {
    private fun module(body: String) = "M DEFINITIONS ::= BEGIN $body END"

    /**
     * Configures [text] and returns the matches for the type of the assignment named [sourceName], each as its kind and
     * the text that would be replaced.
     */
    private fun matches(text: String, sourceName: String): List<Pair<AsnExtractMatchKind, String>> {
        myFixture.configureByText("test.asn", text)
        val source = SyntaxTraverser.psiTraverser(myFixture.file)
            .filter { type ->
                type.node?.elementType == AsnTypes.TYPE_NOTATION &&
                        AsnExtractTypeSupport.assignmentAt(type).let { owner ->
                            owner != null && type.parent === owner && AsnExtractTypeSupport.nameOf(owner) == sourceName
                        }
            }
            .first()
        assertNotNull("No type of $sourceName", source)
        return AsnExtractTypeMatcher.matchesOf(source!!).map { it.kind to it.range.substring(myFixture.file.text) }
    }

    private val identical = AsnExtractMatchKind.IDENTICAL
    private val complete = AsnExtractMatchKind.COMPLETE

    /**
     * Use case: the same plain type is written in several assignments, as the type of a value assignment and of a type
     * assignment.
     * Expected: every other place is an identical match, in the order of the text; the source itself is none.
     */
    fun testSamePlainTypeIsFound() {
        val result = matches(module("P ::= INTEGER a INTEGER ::= 1 B ::= INTEGER b B ::= 2 c BOOLEAN ::= TRUE"), "P")
        assertEquals(listOf(identical to "INTEGER", identical to "INTEGER"), result)
    }

    /**
     * Use case: the same structure is written with another layout, a comment inside and other blanks.
     * Expected: it is found; the layout, the blanks and the comments do not matter, the component names do.
     */
    fun testLayoutAndCommentsDoNotMatterButNamesDo() {
        val result = matches(
            module(
                "T ::= SEQUENCE { a INTEGER } x SEQUENCE{ a   INTEGER -- c\n } ::= { a 1 } " +
                    "y SEQUENCE { b INTEGER } ::= { b 1 }",
            ),
            "T",
        )
        assertEquals(1, result.size)
        assertEquals(identical, result.single().first)
        assertTrue(result.single().second.startsWith("SEQUENCE{"))
    }

    /**
     * Use case: constraints are part of the type (X.680): `INTEGER (1..9)` against `INTEGER (1 .. 9)`, against
     * `INTEGER (1..8)` and against `INTEGER`.
     * Expected: only the one with the same tokens matches as identical; a different constraint and a missing one do not
     * match at all, as the type to extract is not part of a smaller one.
     */
    fun testConstraintIsPartOfTheType() {
        val result = matches(
            module("T ::= INTEGER (1..9) a INTEGER (1 .. 9) ::= 1 b INTEGER (1..8) ::= 1 c INTEGER ::= 1"),
            "T",
        )
        assertEquals(listOf(identical to "INTEGER (1 .. 9)"), result)
    }

    /**
     * Use case: the type `INTEGER` is extracted, and the module writes `INTEGER (1..9)`, `[0] INTEGER`, both together
     * and a constraint after a constraint.
     * Expected: each is a complete match; only the word `INTEGER` is replaced, the tags and constraints around it stay.
     */
    fun testTypeWithFurtherTagsAndConstraintsIsComplete() {
        val result = matches(
            module("T ::= INTEGER a INTEGER (1..9) ::= 1 b [0] INTEGER ::= 1 c [1] INTEGER (1..9) (2..3) ::= 1"),
            "T",
        )
        assertEquals(listOf(complete to "INTEGER", complete to "INTEGER", complete to "INTEGER"), result)
    }

    /**
     * Use case: the type to extract has a constraint of its own, and the module writes it with a further constraint.
     * Expected: the place is a complete match, and the range replaced covers the type with its own constraint only.
     */
    fun testOwnConstraintIsReplacedWithTheType() {
        val result = matches(module("T ::= INTEGER (1..9) a INTEGER (1..9) (2..3) ::= 1"), "T")
        assertEquals(listOf(complete to "INTEGER (1..9)"), result)
    }

    /**
     * Use case: the type is written where it is a component, a list element, or the type of a value assignment.
     * Expected: all of these places are found.
     */
    fun testNestedPlacesAreFound() {
        val result = matches(
            module("T ::= INTEGER S ::= SEQUENCE { a INTEGER, b BOOLEAN } L ::= SEQUENCE OF INTEGER x INTEGER ::= 1"),
            "T",
        )
        assertEquals(List(3) { identical to "INTEGER" }, result)
    }

    /**
     * Use case: the same structure is written twice, once inside of the other place that matches.
     * Expected: the outer place matches, the one inside of it is no further match.
     */
    fun testOutermostPlaceWins() {
        val result = matches(
            module("T ::= SEQUENCE { a INTEGER } U ::= SEQUENCE { b SEQUENCE { a INTEGER } }"),
            "T",
        )
        assertEquals(1, result.size)
        assertEquals(identical, result.single().first)
        assertEquals("SEQUENCE { a INTEGER }", result.single().second)
    }

    /**
     * Use case: the type to extract contains a type that is written in the module as well; another module writes the
     * same type.
     * Expected: nothing of the type itself and nothing of the other module is a match.
     */
    fun testOnlyTheOwnModuleOutsideTheSource() {
        val result = matches(
            "M DEFINITIONS ::= BEGIN P ::= SEQUENCE { a INTEGER, b INTEGER } END " +
                "N DEFINITIONS ::= BEGIN Q ::= SEQUENCE { a INTEGER, b INTEGER } r INTEGER ::= 1 END",
            "P",
        )
        assertTrue(result.toString(), result.isEmpty())
    }

    /**
     * Use case: the type to extract is incomplete, or the place that writes it is.
     * Expected: nothing matches and nothing is thrown.
     */
    fun testIncompleteTypesNeverMatch() {
        assertTrue(matches(module("P ::= SEQUENCE { a INTEGER Q ::= SEQUENCE { a INTEGER }"), "P").isEmpty())
        val withBrokenPlace = matches(module("P ::= INTEGER Q ::= SEQUENCE { a INTEGER x ::= 1"), "P")
        assertTrue(withBrokenPlace.toString(), withBrokenPlace.none { it.second.contains("{") })
    }
}
