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
 * Tests for the completion of information object classes: `CLASS` behind `::=`, the types of value fields (not of type
 * fields), `UNIQUE`, `OPTIONAL` and `DEFAULT` behind a field, `WITH SYNTAX` behind the field list and the fields of the
 * class inside the `WITH SYNTAX` list, which are inserted with their ampersand.
 */
class AsnClassCompletionTest : BasePlatformTestCase() {
    private fun complete(body: String): List<String> {
        myFixture.configureByText("test.asn", "M DEFINITIONS ::= BEGIN $body END")
        myFixture.completeBasic()
        return myFixture.lookupElementStrings ?: emptyList()
    }

    private val head = "OP ::= CLASS { &code INTEGER, &Arg } WITH SYNTAX"

    /**
     * Use case: completion behind `::=` of a type assignment, and behind `::=` of a value assignment.
     * Expected: `CLASS` is offered for the type assignment, never for a value.
     */
    fun testClassKeywordBehindAssign() {
        assertContainsElements(complete("OP ::= <caret>"), "CLASS", "INTEGER")
        assertDoesntContain(complete("x INTEGER ::= <caret>"), "CLASS")
    }

    /**
     * Use case: completion behind the name of a value field and behind the name of a type field.
     * Expected: the builtin types and the type assignments of the module are offered for the value field only.
     */
    fun testTypesOnlyForValueFields() {
        val valueField = complete("Level ::= INTEGER OP ::= CLASS { &code <caret> }")
        assertContainsElements(valueField, "INTEGER", "UTF8String", "Level")
        val typeField = complete("Level ::= INTEGER OP ::= CLASS { &Arg <caret> }")
        assertDoesntContain(typeField, "INTEGER", "UTF8String", "Level")
    }

    /**
     * Use case: completion behind the complete type of a value field, a type that is a defined type and one that has a
     * constraint, but also behind the first word of a type of several words.
     * Expected: no type is offered again behind a complete type, only the keywords; behind `OCTET` the type is still due.
     */
    fun testNoTypesBehindCompleteType() {
        for (type in listOf("INTEGER", "UTF8String", "Level", "INTEGER (0..9)", "BOOLEAN", "OCTET STRING", "SEQUENCE OF INTEGER")) {
            val items = complete("Level ::= INTEGER OP ::= CLASS { &code $type <caret> }")
            assertDoesntContain(items, "INTEGER", "UTF8String", "Level", "BOOLEAN")
            assertContainsElements(items, "OPTIONAL", "DEFAULT")
        }
        assertContainsElements(complete("OP ::= CLASS { &code OCTET <caret> }"), "OCTET STRING")
    }

    /**
     * Use case: completion behind the type of a value field in the middle of the list and in front of a `WITH SYNTAX`.
     * Expected: the keywords of the field, no type.
     */
    fun testKeywordsBehindTypeInContext() {
        val items = complete("OP ::= CLASS { &a INTEGER <caret>, &b INTEGER } WITH SYNTAX { A &a B &b }")
        assertContainsElements(items, "UNIQUE", "OPTIONAL", "DEFAULT")
        assertDoesntContain(items, "INTEGER", "UTF8String")
    }

    /**
     * Use case: the user types a field into the `WITH SYNTAX` list step by step, with value fields and type fields, in
     * an empty list, behind a word, behind a field and inside a group, with and without ampersand and prefix.
     * Expected: at every step both kinds of fields that are not used are offered, or the only match was inserted.
     */
    fun testSyntaxFieldsAtEveryTypingStep() {
        val fields = "OP ::= CLASS { &code INTEGER, &name UTF8String, &Arg, &Res OPTIONAL }"
        val prefixes = listOf("", "&", "c", "&c", "co", "&co", "n", "&n", "A", "&A", "Ar", "&Ar", "R", "&R")
        val expected = mapOf("c" to "code", "co" to "code", "n" to "name", "A" to "Arg", "Ar" to "Arg", "R" to "Res")
        val starts = listOf("{ <P><caret> }", "{\n    <P><caret>\n}", "{ WORD <P><caret> }", "{ WORD &code <P><caret> }", "{ [ <P><caret> ] }", "{ [WORD <P><caret>] }")
        val problems = ArrayList<String>()
        for (start in starts) {
            for (prefix in prefixes) {
                val text = "$fields WITH SYNTAX " + start.replace("<P>", prefix)
                myFixture.configureByText("test.asn", "M DEFINITIONS ::= BEGIN $text END")
                myFixture.completeBasic()
                val items = myFixture.lookupElementStrings
                // `code` is referenced in front of the caret in the starts with `&code`, so it is not offered again.
                val wanted = expected[prefix.removePrefix("&")]?.takeUnless { it == "code" && "&code" in start }
                val ok = if (items == null) {
                    wanted == null || myFixture.file.text.contains("&$wanted")
                } else {
                    wanted?.let { it in items } ?: (items.containsAll(listOf("name", "Arg", "Res")) || prefix.isNotEmpty())
                }
                if (!ok) problems += "'$text' -> $items"
            }
        }
        assertEquals(problems.joinToString("\n"), 0, problems.size)
    }

    /**
     * Use case: completion behind the type of a value field, in the middle and at the first field.
     * Expected: `UNIQUE`, `OPTIONAL` and `DEFAULT` are offered.
     */
    fun testKeywordsBehindValueField() {
        assertContainsElements(complete("OP ::= CLASS { &code INTEGER <caret> }"), "UNIQUE", "OPTIONAL", "DEFAULT")
        assertContainsElements(complete("OP ::= CLASS { &a UTF8String <caret>, &b INTEGER }"), "UNIQUE", "OPTIONAL", "DEFAULT")
    }

    /**
     * Use case: completion behind a type field, which has no type, and behind a field that is `UNIQUE` already.
     * Expected: `UNIQUE` is not offered for a type field, `OPTIONAL` and `DEFAULT` are; behind `UNIQUE` no second one.
     */
    fun testKeywordsBehindTypeField() {
        val typeField = complete("OP ::= CLASS { &Arg <caret> }")
        assertContainsElements(typeField, "OPTIONAL", "DEFAULT")
        assertDoesntContain(typeField, "UNIQUE")
        val unique = complete("OP ::= CLASS { &code INTEGER UNIQUE <caret> }")
        assertContainsElements(unique, "OPTIONAL", "DEFAULT")
        assertDoesntContain(unique, "UNIQUE")
    }

    /**
     * Use case: completion behind a field that has its optionality already.
     * Expected: nothing of the field keywords is offered a second time.
     */
    fun testNoKeywordsBehindOptionality() {
        val items = complete("OP ::= CLASS { &code INTEGER OPTIONAL <caret> }")
        assertDoesntContain(items, "UNIQUE", "DEFAULT")
    }

    /**
     * Use case: completion behind the field list, and behind `WITH`.
     * Expected: `WITH SYNTAX` is offered once behind the list and not when the clause is there; `SYNTAX` is offered behind `WITH`.
     */
    fun testWithSyntaxKeywords() {
        assertContainsElements(complete("OP ::= CLASS { &code INTEGER } <caret>"), "WITH SYNTAX")
        assertDoesntContain(complete("OP ::= CLASS { &code INTEGER } WITH SYNTAX { } <caret>"), "WITH SYNTAX")
        assertContainsElements(complete("OP ::= CLASS { &code INTEGER } WITH <caret>"), "SYNTAX")
    }

    /**
     * Use case: completion inside the `WITH SYNTAX` list, with and without a group around the caret.
     * Expected: every field of the class is offered by name, value fields and type fields.
     */
    fun testFieldsInSyntaxList() {
        assertContainsElements(complete("$head { CODE <caret> }"), "code", "Arg")
        assertContainsElements(complete("$head { CODE &code [ARG <caret>] }"), "Arg")
    }

    /**
     * Use case: completion inside the list where one field is used already.
     * Expected: both fields of the class stay in the list (the used one is shown in red letters, see
     * [AsnUsedItemsCompletionTest]); the field of another class is never offered.
     */
    fun testUsedFieldsStayInTheList() {
        val items = complete("OTHER ::= CLASS { &foreign INTEGER } $head { CODE &code ARG <caret> }")
        assertContainsElements(items, "code", "Arg")
        assertDoesntContain(items, "foreign")
    }

    /**
     * Use case: a prefix of a field name is typed in the list, without an ampersand, and the completion is accepted.
     * Expected: the field is inserted with its ampersand.
     */
    fun testInsertWritesAmpersand() {
        myFixture.configureByText("test.asn", "M DEFINITIONS ::= BEGIN OP ::= CLASS { &code INTEGER } WITH SYNTAX { CODE co<caret> } END")
        myFixture.completeBasic()
        assertTrue(myFixture.file.text, myFixture.file.text.contains("CODE &code"))
        assertFalse(myFixture.file.text, myFixture.file.text.contains("&&"))
    }

    /**
     * Use case: the ampersand is typed already and the prefix follows it.
     * Expected: the field is completed without a second ampersand.
     */
    fun testInsertKeepsTypedAmpersand() {
        myFixture.configureByText("test.asn", "M DEFINITIONS ::= BEGIN OP ::= CLASS { &Arg } WITH SYNTAX { ARG &Ar<caret> } END")
        myFixture.completeBasic()
        assertTrue(myFixture.file.text, myFixture.file.text.contains("ARG &Arg"))
        assertFalse(myFixture.file.text, myFixture.file.text.contains("&&"))
    }

    /**
     * Use case: completion at every place of an incomplete class: only `CLASS`, an open brace, an open group.
     * Expected: no exception, whatever is offered.
     */
    fun testIncompleteTextsDoNotFail() {
        for (body in listOf(
            "OP ::= CLASS<caret>", "OP ::= CLASS { <caret>", "OP ::= CLASS { &<caret>", "OP ::= CLASS { &a INTEGER, <caret>",
            "OP ::= CLASS { &a } WITH SYNTAX { [ <caret>", "OP ::= CLASS { &a } WITH SYNTAX { & <caret>",
        )) {
            complete(body)
        }
    }
}
