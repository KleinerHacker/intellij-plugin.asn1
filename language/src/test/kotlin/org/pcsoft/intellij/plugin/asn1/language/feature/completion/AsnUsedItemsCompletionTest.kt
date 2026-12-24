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

import com.intellij.codeInsight.lookup.LookupElement
import com.intellij.codeInsight.lookup.LookupElementPresentation
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.ui.JBColor

/**
 * Whether [element] is shown as a name that is used already: in red letters.
 */
internal fun isShownAsUsed(element: LookupElement): Boolean {
    val presentation = LookupElementPresentation()
    element.renderElement(presentation)
    return presentation.itemTextForeground == JBColor.RED
}

/**
 * Tests for the entries of the completion that are written already, in a place where a name may be written only once:
 * they stay in the list, in red letters and behind the free ones. The places are the fields of an object (both
 * notations), the fields of a `WITH SYNTAX` list, the components of a `SEQUENCE`/`SET` value, the named bits of a
 * `BIT STRING` value and the components of `WITH COMPONENTS`. Everything where a name may be repeated or where no name
 * can be used before stays as it was.
 */
class AsnUsedItemsCompletionTest : BasePlatformTestCase() {
    private val head = "OP ::= CLASS { &code INTEGER, &flag BOOLEAN OPTIONAL, &Arg } WITH SYNTAX { CODE &code [FLAG &flag] ARG &Arg }"

    private fun complete(body: String): List<LookupElement> {
        myFixture.configureByText("test.asn", "M DEFINITIONS ::= BEGIN $body END")
        myFixture.completeBasic()
        return myFixture.lookupElements?.toList().orEmpty()
    }

    private fun used(items: List<LookupElement>): List<String> = items.filter { isShownAsUsed(it) }.map { it.lookupString }

    private fun assertUsed(body: String, offered: List<String>, expectedUsed: List<String>) {
        val items = complete(body)
        val names = items.map { it.lookupString }
        assertTrue("$body: $names", names.containsAll(offered))
        assertEquals("$body: $names", expectedUsed.sorted(), used(items).sorted())
        // The names that are used come behind all others, unless a typed prefix puts the best match first (a platform rule).
        val firstUsed = names.indexOfFirst { it in expectedUsed }
        val prefixTyped = Regex("[A-Za-z0-9_-]<caret>").containsMatchIn(body)
        if (firstUsed >= 0 && !prefixTyped) {
            assertTrue("$body: $names", names.drop(firstUsed).none { it in offered && it !in expectedUsed })
        }
    }

    /**
     * Use case: completion where a new setting of an object in the raw notation starts, after one setting.
     * Expected: all fields of the class stay in the list, the one that is set is in red letters and the others are not.
     */
    fun testRawObjectKeepsUsedFields() {
        assertUsed("$head a OP ::= { &code 1, <caret> }", listOf("code", "flag", "Arg"), listOf("code"))
    }

    /**
     * Use case: completion behind the ampersand in the body of an object in the raw notation.
     * Expected: all fields stay in the list, the field that is set is in red letters.
     */
    fun testFieldsBehindAmpersandKeepUsedFields() {
        assertUsed("$head a OP ::= { &code 1, &<caret> }", listOf("code", "flag", "Arg"), listOf("code"))
    }

    /**
     * Use case: completion where a new phrase of an object in the notation of `WITH SYNTAX` starts, after one phrase.
     * Expected: all words of the syntax stay in the list, the word of the field that is set is in red letters.
     */
    fun testSyntaxObjectKeepsUsedWords() {
        assertUsed("$head a OP ::= { CODE 1 <caret> }", listOf("CODE", "FLAG", "ARG"), listOf("CODE"))
        assertUsed("$head a OP ::= { CODE 1 ARG INTEGER <caret> }", listOf("CODE", "FLAG", "ARG"), listOf("CODE", "ARG"))
    }

    /**
     * Use case: completion in a body whose fields are all unused, in the empty body of an object.
     * Expected: nothing is in red letters.
     */
    fun testNothingIsUsedInAnEmptyBody() {
        assertUsed("$head a OP ::= { <caret> }", listOf("code", "flag", "Arg", "CODE", "FLAG", "ARG"), emptyList())
    }

    /**
     * Use case: completion inside the `WITH SYNTAX` list of a class where one field is referenced.
     * Expected: both fields of the class stay in the list, the referenced one is in red letters, a field of another class
     * is never offered.
     */
    fun testSyntaxListKeepsUsedFields() {
        assertUsed(
            "OTHER ::= CLASS { &foreign INTEGER } OP ::= CLASS { &code INTEGER, &Arg } WITH SYNTAX { CODE &code ARG <caret> }",
            listOf("code", "Arg"),
            listOf("code"),
        )
        assertFalse(complete("OTHER ::= CLASS { &foreign INTEGER } OP ::= CLASS { &code INTEGER, &Arg } WITH SYNTAX { CODE &code ARG <caret> }")
            .any { it.lookupString == "foreign" })
    }

    /**
     * Use case: completion for a further component in the value of a `SEQUENCE` and of a `SET`.
     * Expected: all components stay in the list, the ones that are written are in red letters.
     */
    fun testStructureValueKeepsUsedComponents() {
        for (kind in listOf("SEQUENCE", "SET")) {
            val type = "x $kind { a INTEGER, b INTEGER, c INTEGER }"
            assertUsed("$type ::= { a 1, <caret> }", listOf("a", "b", "c"), listOf("a"))
            assertUsed("$type ::= { a 1, c 3, <caret> }", listOf("a", "b", "c"), listOf("a", "c"))
        }
    }

    /**
     * Use case: completion for a further named bit in the value of a `BIT STRING`.
     * Expected: all named bits stay in the list, the ones that are written are in red letters.
     */
    fun testBitStringValueKeepsUsedBits() {
        val type = "x BIT STRING { read(0), write(1), exec(2) }"
        assertUsed("$type ::= { read, <caret> }", listOf("read", "write", "exec"), listOf("read"))
        assertUsed("$type ::= { read, exec, <caret> }", listOf("read", "write", "exec"), listOf("read", "exec"))
    }

    /**
     * Use case: a component that is written inside a nested value has the name of a component of the outer value.
     * Expected: only what stands directly in the braces counts, so the outer component is not in red letters.
     */
    fun testNestedNamesDoNotCount() {
        assertUsed(
            "x SEQUENCE { a INTEGER, n SEQUENCE { a INTEGER }, b INTEGER } ::= { n { a 1 }, <caret> }",
            listOf("a", "n", "b"),
            listOf("n"),
        )
    }

    /**
     * Use case: completion of a component name inside `WITH COMPONENTS`, behind one that is written already.
     * Expected: all components stay in the list, the written one is in red letters, the presence keywords are not.
     */
    fun testWithComponentsKeepsUsedComponents() {
        val type = "x SEQUENCE { alpha INTEGER, beta INTEGER OPTIONAL }"
        assertUsed("$type (WITH COMPONENTS { alpha PRESENT, <caret> }) ::= { }", listOf("alpha", "beta"), listOf("alpha"))
        assertUsed("$type (WITH COMPONENTS { ..., beta ABSENT, <caret> }) ::= { }", listOf("alpha", "beta"), listOf("beta"))
        assertUsed("$type (WITH COMPONENTS { alpha <caret> }) ::= { }", listOf("PRESENT", "ABSENT", "OPTIONAL"), emptyList())
    }

    /**
     * Use case: the names that are written already stand behind the caret, not in front of it, in every place that marks
     * used names: the body of an object, a `WITH SYNTAX` list, the value of a `SEQUENCE`, a `SET` and a `BIT STRING` and
     * `WITH COMPONENTS`.
     * Expected: they are in red letters exactly as if they stood in front of the caret.
     */
    fun testNamesBehindTheCaretCountAsUsed() {
        assertUsed("$head a OP ::= { <caret>, &code 1 }", listOf("code", "flag", "Arg"), listOf("code"))
        assertUsed("$head a OP ::= { <caret>, CODE 1 }", listOf("CODE", "FLAG", "ARG"), listOf("CODE"))
        assertUsed(
            "OP ::= CLASS { &code INTEGER, &Arg } WITH SYNTAX { CODE <caret> ARG &Arg }",
            listOf("code", "Arg"),
            listOf("Arg"),
        )
        for (kind in listOf("SEQUENCE", "SET")) {
            assertUsed("x $kind { a INTEGER, b INTEGER, c INTEGER } ::= { a 1, <caret>, c 3 }", listOf("a", "b", "c"), listOf("a", "c"))
        }
        assertUsed("x BIT STRING { read(0), write(1), exec(2) } ::= { read, <caret>, exec }", listOf("read", "write", "exec"), listOf("read", "exec"))
        val type = "x SEQUENCE { alpha INTEGER, beta INTEGER OPTIONAL }"
        assertUsed("$type (WITH COMPONENTS { alpha PRESENT, <caret>, beta ABSENT }) ::= { }", listOf("alpha", "beta"), listOf("alpha", "beta"))
    }

    /**
     * Use case: the caret stands in or touches an entry that is written already, with a prefix that other names share
     * (`a` and `ab`, `code` and `codex`), in every place that marks used names.
     * Expected: the entry the caret is in is in red letters like every other written one, the other name is not.
     */
    fun testEntryAtTheCaretIsUsed() {
        val twoFields = "OP2 ::= CLASS { &code INTEGER, &codex INTEGER OPTIONAL } WITH SYNTAX { CODE &code CODEX &codex }"
        assertUsed("$twoFields a OP2 ::= { &code<caret> 1 }", listOf("code", "codex"), listOf("code"))
        assertUsed("$twoFields a OP2 ::= { CODE<caret> 1 }", listOf("CODE", "CODEX"), listOf("CODE"))
        assertUsed(
            "OP3 ::= CLASS { &arg INTEGER, &argument INTEGER } WITH SYNTAX { ARG &arg<caret> }",
            listOf("arg", "argument"),
            listOf("arg"),
        )
        for (kind in listOf("SEQUENCE", "SET")) {
            assertUsed("x $kind { a INTEGER, ab INTEGER } ::= { a<caret> 1 }", listOf("a", "ab"), listOf("a"))
        }
        assertUsed("x BIT STRING { re(0), read(1) } ::= { re<caret> }", listOf("re", "read"), listOf("re"))
        assertUsed(
            "x SEQUENCE { a INTEGER, ab INTEGER } (WITH COMPONENTS { a<caret> }) ::= { }",
            listOf("a", "ab"),
            listOf("a"),
        )
    }

    /**
     * Use case: the caret stands directly in front of an entry that is written already, with no comma in between.
     * Expected: that entry is in red letters, the same in every place that marks used names.
     */
    fun testEntryBehindTheCaretIsUsed() {
        assertUsed("$head a OP ::= { <caret>&code 1 }", listOf("code", "flag", "Arg"), listOf("code"))
        assertUsed("$head a OP ::= { <caret>CODE 1 }", listOf("CODE", "FLAG", "ARG"), listOf("CODE"))
        for (kind in listOf("SEQUENCE", "SET")) {
            assertUsed("x $kind { a INTEGER, b INTEGER, c INTEGER } ::= { <caret>a 1, c 3 }", listOf("a", "b", "c"), listOf("a", "c"))
        }
        assertUsed("x BIT STRING { read(0), write(1), exec(2) } ::= { <caret>read }", listOf("read", "write", "exec"), listOf("read"))
        assertUsed(
            "x SEQUENCE { alpha INTEGER, beta INTEGER OPTIONAL } (WITH COMPONENTS { <caret>alpha PRESENT }) ::= { }",
            listOf("alpha", "beta"),
            listOf("alpha"),
        )
    }

    /**
     * Use case: a component behind the caret has the name of a component of the outer value but stands in a nested value.
     * Expected: only what stands directly in the braces counts, so nothing is marked because of the nested one.
     */
    fun testNestedNamesBehindTheCaretDoNotCount() {
        assertUsed(
            "x SEQUENCE { a INTEGER, n SEQUENCE { a INTEGER }, b INTEGER } ::= { <caret>, n { a 1 } }",
            listOf("a", "n", "b"),
            listOf("n"),
        )
    }

    /**
     * Use case: a list that is not closed stands in front of another assignment.
     * Expected: the names of the next assignment are not read as written in the list.
     */
    fun testNextAssignmentIsNotRead() {
        assertUsed(
            "x SEQUENCE { a INTEGER, b INTEGER } ::= { a 1, <caret> y SEQUENCE { p INTEGER, b INTEGER } ::= { p 1, b 2 }",
            listOf("a", "b"),
            listOf("a"),
        )
    }

    /**
     * Use case: completion where a name may be repeated or no name can be used before: elements of a `SEQUENCE OF` and a
     * `SET OF`, an `ENUMERATED` value, a `CHOICE` value and the keywords of a constraint.
     * Expected: everything is offered as before, nothing is in red letters.
     */
    fun testRepeatableAndSingleValuesAreNotMarked() {
        assertUsed("x SEQUENCE OF ENUMERATED { off, on } ::= { off, <caret> }", listOf("off", "on"), emptyList())
        assertUsed("x SET OF ENUMERATED { off, on } ::= { on, <caret> }", listOf("off", "on"), emptyList())
        assertUsed("x ENUMERATED { off, on } ::= <caret>", listOf("off", "on"), emptyList())
        assertUsed("x CHOICE { a INTEGER, b BOOLEAN } ::= <caret>", listOf("a", "b"), emptyList())
        assertUsed("x UTF8String (<caret>) ::= \"\"", listOf("SIZE", "FROM"), emptyList())
        assertUsed("x ENUMERATED { off, on } (off | <caret>) ::= off", listOf("off", "on"), emptyList())
    }
}
