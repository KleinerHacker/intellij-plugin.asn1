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
 * Tests for type assignments (`Name ::= Type`, X.680 clause 16.1) in the highlighting and the annotators: the colors
 * of names and references, unresolved and cyclic references, duplicate and reserved names, unused type assignments,
 * and the checks of values, components (`DEFAULT`/`OPTIONAL`), tags and constraints through chains of type
 * assignments up to five levels.
 */
class AsnTypeAssignmentAnnotatorTest : BasePlatformTestCase() {
    private val chain = "TypeA ::= INTEGER TypeB ::= TypeA TypeC ::= TypeB TypeD ::= TypeC TypeE ::= TypeD"

    private fun highlight(body: String, header: String = ""): List<HighlightInfo> {
        myFixture.configureByText(AsnFileType, "M DEFINITIONS $header::= BEGIN $body END")
        return myFixture.doHighlighting()
    }

    private fun errors(body: String, header: String = ""): List<String> =
        highlight(body, header).filter { it.severity == HighlightSeverity.ERROR }.mapNotNull { it.description }

    private fun colors(body: String): List<Pair<String, String>> {
        val text = "M DEFINITIONS ::= BEGIN $body END"
        return highlight(body).filter { it.forcedTextAttributesKey != null }
            .sortedBy { it.startOffset }
            .map { text.substring(it.startOffset, it.endOffset) to it.forcedTextAttributesKey.externalName }
    }

    private fun violated(): String = AsnBundle.message("annotator.constraint.violated", "\u0000").substringBefore('\u0000')

    /**
     * Use case: the name of a type assignment and all its references, in a chain and in a value assignment.
     * Expected: the declaration and every resolved reference use the type name color (the class color of Java).
     */
    fun testNameAndReferencesAreColoredAsClass() {
        val typeColored = colors("Level ::= INTEGER Mark ::= Level x Mark ::= 1")
            .filter { it.second == AsnSyntaxHighlighter.TYPE_NAME.externalName }
            .map { it.first }
        assertEquals(listOf("Level", "Mark", "Level", "Mark"), typeColored)
    }

    /**
     * Use case: the type name color is derived from the class color.
     * Expected: the attribute falls back to the class name attribute of the language defaults.
     */
    fun testTypeNameFallsBackToClassName() {
        assertSame(
            com.intellij.openapi.editor.DefaultLanguageHighlighterColors.CLASS_NAME,
            AsnSyntaxHighlighter.TYPE_NAME.fallbackAttributeKey,
        )
    }

    /**
     * Use case: builtin words of a type assignment and of a reference.
     * Expected: written builtin words are keywords, the referenced name is never a keyword.
     */
    fun testBuiltinWordsStayKeywordsReferencesDoNot() {
        val colored = colors("Level ::= INTEGER x Level ::= 1")
        assertFalse(colored.any { it.first == "Level" && it.second == AsnSyntaxHighlighter.KEYWORD.externalName })
    }

    /**
     * Use case: a reference to a type nobody declares.
     * Expected: red letters (unresolved reference color) and no error underline, nothing is colored as a type.
     */
    fun testUnresolvedReferenceIsRedLetters() {
        val body = "A ::= Missing"
        assertEquals(listOf("Missing" to AsnSyntaxHighlighter.UNRESOLVED_REFERENCE.externalName),
            colors(body).filter { it.first == "Missing" })
        assertEquals(emptyList<String>(), errors(body))
    }

    /**
     * Use case: type assignments that refer to each other in a ring, to themselves, and over five levels.
     * Expected: every reference of the ring is underlined as an error with the cycle message, a plain chain is not.
     */
    fun testCyclesAreErrors() {
        val message = AsnBundle.message("annotator.defined-type.cyclic")
        assertEquals(listOf(message, message), errors("A ::= B B ::= A"))
        assertEquals(listOf(message), errors("A ::= A"))
        assertEquals(5, errors("A ::= B B ::= C C ::= D D ::= E E ::= A").size)
        assertFalse(errors("$chain x TypeE ::= 1").contains(message))
    }

    /**
     * Use case: two type assignments with the same name.
     * Expected: an error on the duplicate declaration; a value assignment of the same spelling is no duplicate.
     */
    fun testDuplicateName() {
        val message = AsnBundle.message("annotator.type-assignment.name.duplicate")
        assertTrue(errors("A ::= INTEGER A ::= BOOLEAN").contains(message))
        assertFalse(errors("A ::= INTEGER").contains(message))
    }

    /**
     * Use case: a type assignment named like a builtin type.
     * Expected: an error with the reserved name message.
     */
    fun testReservedName() {
        assertTrue(errors("UTF8String ::= INTEGER").contains(AsnBundle.message("annotator.type-assignment.name.reserved", "UTF8String")))
    }

    /**
     * Use case: a type assignment that no type reference uses, and one that is used. There is no export yet.
     * Expected: the unused one is reported as weak warning with the unused color and a fix, the used one is not.
     */
    fun testUnusedTypeAssignment() {
        val infos = highlight("Used ::= INTEGER Unused ::= INTEGER x Used ::= 1")
            .filter { it.severity == HighlightSeverity.WEAK_WARNING && it.description?.startsWith("Type assignment") == true }
        assertEquals(listOf(AsnBundle.message("annotator.type-assignment.unused", "Unused")), infos.map { it.description })
        assertSame(AsnSyntaxHighlighter.UNUSED_DECLARATION, infos.single().forcedTextAttributesKey)
        assertNotNull(infos.single().findRegisteredQuickFix<Boolean> { _, _ -> true })
    }

    /**
     * Use case: the five level chain, of which only the last level is used by a value.
     * Expected: every level is used through the one above it, only the last one is used by the value; none is unused.
     */
    fun testChainIsUsedCompletely() {
        fun unusedTypes(body: String) = highlight(body)
            .filter { it.severity == HighlightSeverity.WEAK_WARNING && it.description?.startsWith("Type assignment") == true }
            .mapNotNull { it.description }
        assertEquals(emptyList<String>(), unusedTypes("$chain x TypeE ::= 1").filterNot { it.contains("TypeE") })
        val outermost = unusedTypes(chain)
        assertEquals(listOf(AsnBundle.message("annotator.type-assignment.unused", "TypeE")), outermost)
    }

    /**
     * Use case: values checked against a type that is reached through one up to five levels.
     * Expected: a fitting value is fine at every level, a value of another kind is a type mismatch at every level.
     */
    fun testValueCheckThroughFiveLevels() {
        val mismatch = AsnBundle.message("annotator.value.type-mismatch")
        for (name in listOf("TypeA", "TypeB", "TypeC", "TypeD", "TypeE")) {
            assertEquals(name, emptyList<String>(), errors("$chain x $name ::= 1"))
            assertTrue(name, errors("$chain x $name ::= \"text\"").contains(mismatch))
            assertTrue(name, errors("$chain x $name ::= TRUE").contains(mismatch))
        }
    }

    /**
     * Use case: a value of an unresolved or cyclic type.
     * Expected: no type mismatch is reported, the reference itself is reported instead.
     */
    fun testNoMismatchForUnresolvedType() {
        assertFalse(errors("x Missing ::= 1").contains(AsnBundle.message("annotator.value.type-mismatch")))
        assertFalse(errors("A ::= B B ::= A x A ::= 1").contains(AsnBundle.message("annotator.value.type-mismatch")))
    }

    /**
     * Use case: enumeration, structure, list and choice values of types that are reached through five levels.
     * Expected: the right value forms are fine, items unknown to the enumeration are red letters.
     */
    fun testStructuredValuesThroughFiveLevels() {
        val body = "A ::= ENUMERATED { red, green } B ::= A C ::= B D ::= C E ::= D " +
            "P ::= SEQUENCE { n INTEGER, e E } Q ::= P R ::= Q S ::= R T ::= S " +
            "L ::= SEQUENCE OF INTEGER L2 ::= L L3 ::= L2 L4 ::= L3 L5 ::= L4 " +
            "K ::= CHOICE { a INTEGER, b BOOLEAN } K2 ::= K K3 ::= K2 K4 ::= K3 K5 ::= K4 "
        assertEquals(emptyList<String>(), errors(body + "v1 E ::= green v2 T ::= { n 1, e red } v3 L5 ::= { 1, 2 } v4 K5 ::= a: 1"))
        assertEquals("blue", colors(body + "v1 E ::= blue").single { it.first == "blue" }.first)
        assertEquals(
            AsnSyntaxHighlighter.UNRESOLVED_REFERENCE.externalName,
            colors(body + "v1 E ::= blue").single { it.first == "blue" }.second,
        )
    }

    /**
     * Use case: constraints written on a type assignment and further down the chain, values checked against them.
     * Expected: a value outside any constraint of the chain violates it, values inside all of them do not.
     */
    fun testConstraintsThroughChain() {
        val body = "A ::= INTEGER (0..100) B ::= A (1..50) C ::= B (2..10) D ::= C E ::= D "
        assertEquals(emptyList<String>(), errors(body + "x E ::= 5"))
        for (value in listOf("1", "11", "51", "101")) {
            assertTrue(value, errors(body + "x E ::= $value").any { it.startsWith(violated()) })
        }
        assertTrue(errors("A ::= INTEGER (0..100) x A ::= 101").any { it.startsWith(violated()) })
    }

    /**
     * Use case: constraints that do not fit a type assignment, directly and through a reference.
     * Expected: the not applicable error is reported the same way as for a value assignment.
     */
    fun testNotApplicableConstraint() {
        val direct = errors("A ::= BOOLEAN (SIZE (1..2))")
        assertEquals(1, direct.size)
        assertEquals(direct, errors("x BOOLEAN (SIZE (1..2)) ::= TRUE"))
        assertEquals(1, errors("A ::= BOOLEAN B ::= A (SIZE (1..2))").size)
    }

    /**
     * Use case: a structure with a component of a type assignment: `OPTIONAL` and `DEFAULT` on it, and a `CHOICE`.
     * Expected: both are fine in `SEQUENCE`/`SET`, the default is checked as the resolved type, and a `CHOICE`
     * rejects them as for builtin component types.
     */
    fun testOptionalAndDefaultOfComponentWithTypeReference() {
        val body = "$chain C ::= ENUMERATED { red, green } S ::= C "
        // The components of one structure need distinct tags, so every type is used once per structure.
        assertEquals(emptyList<String>(), errors(body + "P ::= SEQUENCE { a TypeE OPTIONAL, c S DEFAULT red } x P ::= { }"))
        assertEquals(emptyList<String>(), errors(body + "Q ::= SEQUENCE { b TypeE DEFAULT 5 } y Q ::= { }"))
        assertTrue(errors(body + "K ::= CHOICE { a TypeE OPTIONAL }")
            .contains(AsnBundle.message("annotator.component-type.optionality-not-allowed-in-choice")))
        assertEquals("blue", colors(body + "P ::= SEQUENCE { c S DEFAULT blue }").single { it.first == "blue" }.first)
    }

    /**
     * Use case: a value of a structure type that is only named, with a mandatory component left out.
     * Expected: the missing mandatory component is reported through the reference, an optional one is not.
     */
    fun testMissingMandatoryThroughReference() {
        val message = AsnBundle.message("annotator.named-value-list.missing-mandatory", "b")
        val body = "P ::= SEQUENCE { a INTEGER, b BOOLEAN } Q ::= P R ::= SEQUENCE { a INTEGER, b BOOLEAN OPTIONAL } "
        assertTrue(errors(body + "x Q ::= { a 1 }").contains(message))
        assertFalse(errors(body + "x R ::= { a 1 }").contains(message))
    }

    /**
     * Use case: tags on a type assignment, behind a tag and on a referenced type, in every tag default.
     * Expected: tags are accepted in every tag default, and a `UNIVERSAL` class is warned as for a value assignment.
     */
    fun testTags() {
        for (header in listOf("", "EXPLICIT TAGS ", "IMPLICIT TAGS ", "AUTOMATIC TAGS ")) {
            assertEquals(header, emptyList<String>(), errors("A ::= [0] INTEGER B ::= [1] A x B ::= 1", header))
        }
        val warnings = highlight("A ::= [UNIVERSAL 2] INTEGER x A ::= 1")
            .filter { it.severity == HighlightSeverity.WARNING }.mapNotNull { it.description }
        assertEquals(listOf(AsnBundle.message("annotator.tag.universal")), warnings)
    }

    /**
     * Use case: the user types a module with type assignments character by character.
     * Expected: highlighting never fails for any prefix.
     */
    fun testIncompleteTextNeverFails() {
        val text = "M DEFINITIONS ::= BEGIN $chain P ::= SEQUENCE { a TypeE OPTIONAL, b [0] TypeA (1..2) } x P ::= { a 1 } END"
        for (length in 0..text.length step 2) {
            myFixture.configureByText(AsnFileType, text.substring(0, length))
            myFixture.doHighlighting()
        }
    }
}
