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

import com.intellij.testFramework.fixtures.BasePlatformTestCase

/**
 * Tests for [AsnCompletionContributor]: the tag default of the module header.
 */
class AsnCompletionContributorTest : BasePlatformTestCase() {
    private val tagDefaults = listOf("EXPLICIT TAGS", "IMPLICIT TAGS", "AUTOMATIC TAGS")

    private fun complete(text: String): List<String> {
        myFixture.configureByText("test.asn", text)
        myFixture.completeBasic()
        return myFixture.lookupElementStrings ?: emptyList()
    }

    /**
     * Use case: completion directly behind `DEFINITIONS`.
     * Expected: all three tag defaults are offered.
     */
    fun testOfferedBehindDefinitions() {
        val items = complete("Mod DEFINITIONS <caret>::= BEGIN END")
        assertContainsElements(items, tagDefaults)
    }

    /**
     * Use case: completion behind the encoding reference default `XER INSTRUCTIONS`.
     * Expected: all three tag defaults are offered.
     */
    fun testOfferedBehindInstructions() {
        val items = complete("Mod DEFINITIONS XER INSTRUCTIONS <caret>::= BEGIN END")
        assertContainsElements(items, tagDefaults)
    }

    /**
     * Use case: the module has an object identifier and the user completes behind `DEFINITIONS`.
     * Expected: the tag defaults are offered; comments and line breaks in between do not matter.
     */
    fun testOfferedWithObjectIdentifierAndComments() {
        val items = complete("Mod { iso(1) 3 } DEFINITIONS -- comment\n /* c */ <caret>::= BEGIN END")
        assertContainsElements(items, tagDefaults)
    }

    /**
     * Use case: the user has typed the start of one tag default.
     * Expected: the single matching phrase replaces the typed part completely.
     */
    fun testPrefixCompletesWholePhrase() {
        myFixture.configureByText("test.asn", "Mod DEFINITIONS EXP<caret> ::= BEGIN END")
        val items = myFixture.completeBasic()
        if (items != null) {
            assertTrue(myFixture.lookupElementStrings!!.contains("EXPLICIT TAGS"))
            assertFalse(myFixture.lookupElementStrings!!.contains("IMPLICIT TAGS"))
            myFixture.type('\n')
        }
        myFixture.checkResult("Mod DEFINITIONS EXPLICIT TAGS ::= BEGIN END")
    }

    /**
     * Use case: the module header has a tag default already, the caret stands in front of it.
     * Expected: no second tag default is offered.
     */
    fun testNotOfferedWhenTagDefaultExists() {
        val items = complete("Mod DEFINITIONS <caret> AUTOMATIC TAGS ::= BEGIN END")
        tagDefaults.forEach { assertFalse(items.contains(it)) }
    }

    /**
     * Use case: completion at positions that are not behind `DEFINITIONS` or `INSTRUCTIONS`: behind `::=`,
     * inside the object identifier, in the module name and in the body.
     * Expected: no tag default is offered.
     */
    fun testNotOfferedAtOtherPositions() {
        listOf(
            "Mod DEFINITIONS ::= <caret>BEGIN END",
            "Mod { <caret> } DEFINITIONS ::= BEGIN END",
            "<caret>Mod DEFINITIONS ::= BEGIN END",
            "Mod DEFINITIONS ::= BEGIN <caret> END",
            "Mod DEFINITIONS AUTOMATIC TAGS <caret>::= BEGIN END",
        ).forEach { text ->
            val items = complete(text)
            tagDefaults.forEach { assertFalse("$it offered in: $text", items.contains(it)) }
        }
    }

    /**
     * Use case: completion in incomplete text, such as a file that ends right behind `DEFINITIONS`.
     * Expected: the tag defaults are offered and nothing fails.
     */
    fun testIncompleteText() {
        assertContainsElements(complete("Mod DEFINITIONS <caret>"), tagDefaults)
        assertContainsElements(complete("Mod { 1 } DEFINITIONS <caret>"), tagDefaults)
        complete("<caret>")
        complete("{ <caret>")
        complete("/* <caret>")
    }

    private val moduleKeywords = listOf("DEFINITIONS", "BEGIN", "END")

    /**
     * Use case: completion directly behind the module name, with and without object identifier, comments and line
     * breaks in between.
     * Expected: `DEFINITIONS` is offered, `BEGIN` and `END` are not.
     */
    fun testDefinitionsOfferedBehindModuleName() {
        listOf(
            "Mod <caret>",
            "Mod <caret>::= BEGIN END",
            "Mod { iso(1) 3 } <caret>",
            "Mod { iso(1) 3 } -- c\n /* c */ <caret>",
        ).forEach { text ->
            val items = complete(text)
            assertTrue("DEFINITIONS missing in: $text", items.contains("DEFINITIONS"))
            assertFalse("BEGIN offered in: $text", items.contains("BEGIN"))
            assertFalse("END offered in: $text", items.contains("END"))
        }
    }

    /**
     * Use case: completion at positions where `DEFINITIONS` does not belong: at the start of the file, inside the
     * object identifier, behind `DEFINITIONS`, behind a complete module header and in the body.
     * Expected: `DEFINITIONS` is not offered.
     */
    fun testDefinitionsNotOfferedAtOtherPositions() {
        listOf(
            "<caret>",
            "<caret>Mod DEFINITIONS ::= BEGIN END",
            "Mod { <caret> } DEFINITIONS ::= BEGIN END",
            "Mod { 1 <caret>",
            "Mod DEFINITIONS <caret>",
            "Mod DEFINITIONS ::= <caret>",
            "Mod DEFINITIONS ::= BEGIN <caret>",
            "Mod DEFINITIONS ::= BEGIN END <caret>",
        ).forEach { text ->
            assertFalse("DEFINITIONS offered in: $text", complete(text).contains("DEFINITIONS"))
        }
    }

    /**
     * Use case: completion in front of an already written `DEFINITIONS`.
     * Expected: it is not offered a second time.
     */
    fun testDefinitionsNotOfferedTwice() {
        assertFalse(complete("Mod <caret> DEFINITIONS ::= BEGIN END").contains("DEFINITIONS"))
    }

    /**
     * Use case: completion directly behind `::=`, also with a comment in between.
     * Expected: `BEGIN` is offered, `DEFINITIONS` and `END` are not.
     */
    fun testBeginOfferedBehindAssign() {
        listOf("Mod DEFINITIONS ::= <caret>", "Mod DEFINITIONS ::= -- c\n <caret>").forEach { text ->
            val items = complete(text)
            assertTrue("BEGIN missing in: $text", items.contains("BEGIN"))
            assertFalse("DEFINITIONS offered in: $text", items.contains("DEFINITIONS"))
            assertFalse("END offered in: $text", items.contains("END"))
        }
    }

    /**
     * Use case: completion where `BEGIN` does not belong: in front of `::=`, behind a complete `BEGIN` and in
     * front of an existing `BEGIN`.
     * Expected: `BEGIN` is not offered.
     */
    fun testBeginNotOfferedAtOtherPositions() {
        listOf(
            "Mod DEFINITIONS <caret>::= BEGIN END",
            "Mod DEFINITIONS ::= BEGIN <caret>",
            "Mod DEFINITIONS ::= <caret> BEGIN END",
        ).forEach { text ->
            assertFalse("BEGIN offered in: $text", complete(text).contains("BEGIN"))
        }
    }

    /**
     * Use case: completion behind `BEGIN` and inside a module body that has no `END` yet.
     * Expected: `END` is offered, `DEFINITIONS` and `BEGIN` are not.
     */
    fun testEndOfferedInModuleBody() {
        listOf(
            "Mod DEFINITIONS ::= BEGIN <caret>",
            "Mod DEFINITIONS ::= BEGIN -- c\n <caret>",
            "Mod DEFINITIONS ::= BEGIN Foo ::= INTEGER <caret>",
        ).forEach { text ->
            val items = complete(text)
            assertTrue("END missing in: $text", items.contains("END"))
            assertFalse("BEGIN offered in: $text", items.contains("BEGIN"))
            assertFalse("DEFINITIONS offered in: $text", items.contains("DEFINITIONS"))
        }
    }

    /**
     * Use case: completion where `END` does not belong: in the module header, behind `::=` and in a module that
     * has its `END` already.
     * Expected: `END` is not offered.
     */
    fun testEndNotOfferedAtOtherPositions() {
        listOf(
            "Mod <caret>",
            "Mod DEFINITIONS <caret>",
            "Mod DEFINITIONS ::= <caret>",
            "Mod DEFINITIONS ::= BEGIN <caret> END",
            "Mod DEFINITIONS ::= BEGIN Foo ::= 1 <caret> END",
        ).forEach { text ->
            assertFalse("END offered in: $text", complete(text).contains("END"))
        }
    }

    /**
     * Use case: the user has typed the start of a structural keyword.
     * Expected: the keyword is completed.
     */
    fun testPrefixCompletesKeyword() {
        listOf(
            "Mod DEF<caret>" to "Mod DEFINITIONS",
            "Mod DEFINITIONS ::= BEG<caret>" to "Mod DEFINITIONS ::= BEGIN",
            "Mod DEFINITIONS ::= BEGIN EN<caret>" to "Mod DEFINITIONS ::= BEGIN END",
        ).forEach { (text, expected) ->
            myFixture.configureByText("test.asn", text)
            val items = myFixture.completeBasic()
            if (items != null) myFixture.type('\n')
            myFixture.checkResult(expected)
        }
    }

    /**
     * Use case: completion in a comment, in incomplete text and in a second module of the file.
     * Expected: nothing fails, no keyword is offered inside a comment and the second module is judged on its own.
     */
    fun testKeywordsInIncompleteAndSpecialText() {
        moduleKeywords.forEach { assertFalse(complete("Mod DEFINITIONS ::= BEGIN /* <caret>").contains(it)) }
        moduleKeywords.forEach { assertFalse(complete("Mod -- <caret>").contains(it)) }
        assertTrue(complete("A DEFINITIONS ::= BEGIN END\nB <caret>").contains("DEFINITIONS"))
        assertTrue(complete("A DEFINITIONS ::= BEGIN END\nB DEFINITIONS ::= BEGIN <caret>").contains("END"))
        complete("Mod {<caret>")
        complete("Mod { iso(<caret>")
    }

    /**
     * Use case: completion directly behind the name of a value assignment.
     * Expected: every builtin type is offered, e.g. `OBJECT IDENTIFIER` and `INTEGER`.
     */
    fun testBuiltinTypeOfferedBehindValueName() {
        val items = complete("Mod DEFINITIONS ::= BEGIN myOid <caret> END")
        assertTrue(items.contains("OBJECT IDENTIFIER"))
        assertTrue(items.contains("INTEGER"))
        assertTrue(items.contains("SEQUENCE OF"))
    }

    /**
     * Use case: completion while a multi word type is still being typed.
     * Expected: the builtin types are still offered after the first word.
     */
    fun testBuiltinTypeOfferedWhileTypingMultiWordType() {
        val items = complete("Mod DEFINITIONS ::= BEGIN myOid OBJECT <caret> END")
        assertTrue(items.contains("OBJECT IDENTIFIER"))
    }

    /**
     * Use case: completion at positions that are not a type notation: the value name itself, behind `::=`, inside
     * the value and in the module header.
     * Expected: no builtin type is offered.
     */
    fun testBuiltinTypeNotOfferedAtOtherPositions() {
        listOf(
            "Mod DEFINITIONS ::= BEGIN <caret>myOid OBJECT IDENTIFIER ::= { 1 } END",
            "Mod DEFINITIONS ::= BEGIN myOid OBJECT IDENTIFIER ::= <caret>{ 1 } END",
            "Mod DEFINITIONS ::= BEGIN myOid OBJECT IDENTIFIER ::= { <caret>1 } END",
            "Mod <caret>DEFINITIONS ::= BEGIN END",
        ).forEach { text ->
            val items = complete(text)
            assertFalse("OBJECT IDENTIFIER offered in: $text", items.contains("OBJECT IDENTIFIER"))
        }
    }

    /**
     * Use case: completion in incomplete text, such as a file that ends right behind the name of a value
     * assignment.
     * Expected: the builtin types are offered and nothing fails.
     */
    fun testBuiltinTypeInIncompleteText() {
        assertTrue(complete("Mod DEFINITIONS ::= BEGIN myOid <caret>").contains("OBJECT IDENTIFIER"))
        complete("Mod DEFINITIONS ::= BEGIN myOid<caret>")
    }

    /**
     * Use case: completion directly behind the `::=` of a `BOOLEAN` value assignment.
     * Expected: `TRUE` and `FALSE` are offered.
     */
    fun testBooleanLiteralsOfferedBehindAssign() {
        val items = complete("Mod DEFINITIONS ::= BEGIN flag BOOLEAN ::= <caret> END")
        assertTrue(items.contains("TRUE"))
        assertTrue(items.contains("FALSE"))
    }

    /**
     * Use case: completion directly behind the `::=` of a `NULL` value assignment.
     * Expected: `NULL` is offered.
     */
    fun testNullLiteralOfferedBehindAssign() {
        val items = complete("Mod DEFINITIONS ::= BEGIN n NULL ::= <caret> END")
        assertTrue(items.contains("NULL"))
    }

    /**
     * Use case: completion behind the `::=` of a value assignment whose type is neither `BOOLEAN` nor `NULL`, and
     * at positions that are not behind `::=` at all.
     * Expected: neither `TRUE`, `FALSE` nor `NULL` is offered.
     */
    fun testLiteralsNotOfferedAtOtherPositions() {
        listOf(
            "Mod DEFINITIONS ::= BEGIN x INTEGER ::= <caret> END",
            "Mod DEFINITIONS ::= BEGIN flag BOOLEAN ::= TRUE <caret> END",
            "Mod <caret>DEFINITIONS ::= BEGIN flag BOOLEAN ::= TRUE END",
        ).forEach { text ->
            val items = complete(text)
            assertFalse("TRUE offered in: $text", items.contains("TRUE"))
            assertFalse("FALSE offered in: $text", items.contains("FALSE"))
            assertFalse("NULL offered in: $text", items.contains("NULL"))
        }
    }

    /**
     * Use case: completion directly behind the complete type notation of a `SEQUENCE`/`SET` component.
     * Expected: `OPTIONAL` and `DEFAULT` are both offered.
     */
    fun testOptionalAndDefaultOfferedBehindSequenceOrSetComponent() {
        listOf(
            "Mod DEFINITIONS ::= BEGIN x SEQUENCE { age INTEGER <caret> } ::= 1 END",
            "Mod DEFINITIONS ::= BEGIN x SET { age INTEGER <caret> } ::= 1 END",
        ).forEach { text ->
            val items = complete(text)
            assertTrue("OPTIONAL missing in: $text", items.contains("OPTIONAL"))
            assertTrue("DEFAULT missing in: $text", items.contains("DEFAULT"))
        }
    }

    /**
     * Use case: completion directly behind the complete type notation of a `CHOICE` component, which X.680
     * clause 29.1 forbids `OPTIONAL`/`DEFAULT` on entirely.
     * Expected: neither is offered.
     */
    fun testOptionalAndDefaultNotOfferedBehindChoiceComponent() {
        val items = complete("Mod DEFINITIONS ::= BEGIN x CHOICE { age INTEGER <caret> } ::= 1 END")
        assertFalse(items.contains("OPTIONAL"))
        assertFalse(items.contains("DEFAULT"))
    }

    /**
     * Use case: completion at positions that are not directly behind a component's type notation: inside the
     * component list braces, behind the component's name, and outside of any `SEQUENCE`/`SET`/`CHOICE` at all.
     * Expected: neither `OPTIONAL` nor `DEFAULT` is offered.
     */
    fun testOptionalAndDefaultNotOfferedAtOtherPositions() {
        listOf(
            "Mod DEFINITIONS ::= BEGIN x SEQUENCE { <caret>age INTEGER } ::= 1 END",
            "Mod DEFINITIONS ::= BEGIN x SEQUENCE { age <caret>INTEGER } ::= 1 END",
            "Mod DEFINITIONS ::= BEGIN x INTEGER <caret> END",
        ).forEach { text ->
            val items = complete(text)
            assertFalse("OPTIONAL offered in: $text", items.contains("OPTIONAL"))
            assertFalse("DEFAULT offered in: $text", items.contains("DEFAULT"))
        }
    }

    /**
     * Use case: completion behind a nested component's own type, e.g. the inner `SEQUENCE` of a `CHOICE`
     * component.
     * Expected: `OPTIONAL`/`DEFAULT` are offered for the nested `SEQUENCE`'s component, not forbidden just
     * because the outer type is a `CHOICE`.
     */
    fun testOptionalAndDefaultOfferedBehindNestedSequenceComponent() {
        val items = complete(
            "Mod DEFINITIONS ::= BEGIN x CHOICE { a SEQUENCE { b INTEGER <caret> } } ::= 1 END",
        )
        assertTrue(items.contains("OPTIONAL"))
        assertTrue(items.contains("DEFAULT"))
    }

    /**
     * Use case: completion inside the open braces of a `SEQUENCE`/`SET` value.
     * Expected: the declared component names are offered.
     */
    fun testNamedValueRefOfferedInsideSequenceValueBraces() {
        val items = complete(
            "Mod DEFINITIONS ::= BEGIN x SEQUENCE { a INTEGER, b INTEGER } ::= { a 1, <caret> } END",
        )
        assertTrue(items.contains("b"))
    }

    /**
     * Use case: completion inside the open braces of a component's own `DEFAULT` value, a nested
     * `SEQUENCE`/`SET` value.
     * Expected: the declared component names of that nested type are offered.
     */
    fun testNamedValueRefOfferedInsideDefaultValueBraces() {
        val items = complete(
            "Mod DEFINITIONS ::= BEGIN " +
                "x SEQUENCE { addr SEQUENCE { street UTF8String, zip UTF8String } DEFAULT { <caret> } } ::= 1 END",
        )
        assertTrue(items.contains("street"))
        assertTrue(items.contains("zip"))
    }

    /**
     * Use case: completion inside the open braces of a named value's own value, itself a nested
     * `SEQUENCE`/`SET` value.
     * Expected: the declared component names of that nested type are offered, resolved via the enclosing named
     * value's own name.
     */
    fun testNamedValueRefOfferedInsideNestedNamedValueBraces() {
        val items = complete(
            "Mod DEFINITIONS ::= BEGIN " +
                "x SEQUENCE { addr SEQUENCE { street UTF8String, zip UTF8String } } ::= { addr { <caret> } } END",
        )
        assertTrue(items.contains("street"))
        assertTrue(items.contains("zip"))
    }

    /**
     * Use case: completion inside the open braces of a chosen `CHOICE` alternative's own value, itself a nested
     * `SEQUENCE`/`SET` value.
     * Expected: the declared component names of that nested type are offered, resolved via the enclosing
     * `choiceValueRef`'s own name.
     */
    fun testNamedValueRefOfferedInsideChoiceValueBraces() {
        val items = complete(
            "Mod DEFINITIONS ::= BEGIN " +
                "x CHOICE { telephone NumericString, address SEQUENCE { street UTF8String, zip NumericString } } " +
                "::= address: { <caret> } END",
        )
        assertTrue(items.contains("street"))
        assertTrue(items.contains("zip"))
    }

    /**
     * Use case: completion inside the braces of a `SEQUENCE`'s own type definition (its componentTypeList, not a
     * value), and inside an unrelated `OBJECT IDENTIFIER` value.
     * Expected: no component name is offered at either position.
     */
    fun testNamedValueRefNotOfferedAtOtherPositions() {
        listOf(
            "Mod DEFINITIONS ::= BEGIN x SEQUENCE { <caret>a INTEGER, b INTEGER } ::= 1 END",
            "Mod DEFINITIONS ::= BEGIN x OBJECT IDENTIFIER ::= { iso <caret> } END",
        ).forEach { text ->
            val items = complete(text)
            assertFalse("a offered in: $text", items.contains("a"))
            assertFalse("b offered in: $text", items.contains("b"))
        }
    }

    /**
     * Use case: completion directly behind the `::=` of a `CHOICE` value assignment.
     * Expected: the declared alternative names are offered.
     */
    fun testChoiceValueRefOfferedBehindAssign() {
        val items = complete(
            "Mod DEFINITIONS ::= BEGIN x CHOICE { telephone NumericString, email IA5String } ::= <caret> END",
        )
        assertTrue(items.contains("telephone"))
        assertTrue(items.contains("email"))
    }

    /**
     * Use case: completion behind the `::=` of a value assignment whose type is not `CHOICE`.
     * Expected: no alternative name is offered.
     */
    fun testChoiceValueRefNotOfferedForOtherTypes() {
        val items = complete("Mod DEFINITIONS ::= BEGIN x SEQUENCE { telephone NumericString } ::= <caret> END")
        assertFalse(items.contains("telephone"))
    }

    /**
     * Use case: completion is re-triggered with the caret inside an already typed component name, instead of at
     * an insertion point with nothing typed yet (e.g. the caret in `{ stre<caret>et "", zip "1" }`). In that case
     * the completion system's dummy identifier merges with the already typed prefix into a single, well formed
     * `IDENTIFIER` token, which makes the real parser build a proper `namedValueRef` PSI element around the
     * caret - complete with its own contributed reference (`AsnNamedValueReference`) - instead of discarding it
     * during error recovery as it would for an empty prefix. Before the fix, `NamedValueRefProvider`'s own leaf
     * level backward scan and that reference's own platform-driven `getVariants()` completion both fired for the
     * exact same position, offering every declared name twice. The loop stops one character short of the full
     * word: at that exact point the typed prefix already equals the only matching candidate with nothing left to
     * insert, which makes the test fixture finish the completion immediately without any lookup at all - an
     * unrelated, degenerate edge of the test harness, not a position this duplicate bug (or its fix) affects.
     * Expected: every declared component name is offered exactly once, no matter where inside the word the caret
     * sits (start through one before the end).
     */
    fun testNamedValueRefNotDuplicatedWhenCaretIsInsideExistingIdentifier() {
        val word = "street"
        for (splitAt in 0 until word.length) {
            val before = word.substring(0, splitAt)
            val after = word.substring(splitAt)
            val text = "Mod DEFINITIONS ::= BEGIN " +
                "x CHOICE { telephone NumericString, address SEQUENCE { street UTF8String, zip NumericString } } " +
                "::= address: { $before<caret>$after \"\", zip \"1\" } END"
            val items = complete(text)
            assertEquals("street offered more than once at splitAt=$splitAt in: $text", 1, items.count { it == "street" })
        }
    }

    /**
     * Use case: completion is re-triggered with the caret inside an already typed alternative name directly
     * behind the `::=` of a `CHOICE` value assignment (e.g. `::= tel<caret>ephone`), the same scenario as
     * [testNamedValueRefNotDuplicatedWhenCaretIsInsideExistingIdentifier] but for `ChoiceValueRefProvider` and
     * its own `choiceValueRef`/`AsnChoiceValueReference` pairing. The loop stops one character short of the full
     * word for the same reason as that test: the harness's own degenerate "nothing left to insert" edge, not the
     * duplicate bug.
     * Expected: every declared alternative name is offered exactly once, no matter where inside the word the
     * caret sits (start through one before the end).
     */
    fun testChoiceValueRefNotDuplicatedWhenCaretIsInsideExistingIdentifier() {
        val word = "telephone"
        for (splitAt in 0 until word.length) {
            val before = word.substring(0, splitAt)
            val after = word.substring(splitAt)
            val text = "Mod DEFINITIONS ::= BEGIN " +
                "x CHOICE { telephone NumericString, email IA5String } ::= $before<caret>$after END"
            val items = complete(text)
            assertEquals("telephone offered more than once at splitAt=$splitAt in: $text", 1, items.count { it == "telephone" })
        }
    }
}
