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
 * Tests for the completion inside of a complete, multi line information object class, in which every field is declared
 * with its keywords and every field is used by the `WITH SYNTAX` list. The caret is put into the existing text, as the
 * user does it when he changes a class: in front of an existing keyword, behind an existing `&` and so on. The text
 * that stands behind the caret must never hide a suggestion.
 */
class AsnClassSampleCompletionTest : BasePlatformTestCase() {
    private val sample = """
        OPERATION ::= CLASS {
            &code INTEGER UNIQUE,
            &name UTF8String OPTIONAL,
            &retries INTEGER DEFAULT 3,
            &Argument,
            &Result OPTIONAL,
            &Fallback DEFAULT INTEGER
        }
        WITH SYNTAX {
            CODE &code
            [NAME &name [RETRIES &retries]]
            ARGUMENT &Argument
            [RESULT &Result, FALLBACK &Fallback]
        }
    """.trimIndent()

    /** The result of a completion: the offered items, or `inserted` if the only candidate was inserted at once. */
    private data class Offer(val items: List<String>, val inserted: Boolean, val text: String)

    private fun offer(body: String): Offer {
        val text = "Test DEFINITIONS ::= BEGIN\n$body\nEND"
        myFixture.configureByText("test.asn", text)
        val before = myFixture.file.text
        myFixture.completeBasic()
        val items = myFixture.lookupElementStrings
        return Offer(items ?: emptyList(), items == null && myFixture.file.text != before, myFixture.file.text)
    }

    /** The sample with the caret directly behind the first occurrence of [anchor]. */
    private fun caretAfter(anchor: String): String {
        val index = sample.indexOf(anchor)
        check(index >= 0) { "no '$anchor' in the sample" }
        val gap = if (anchor.last().isWhitespace()) "" else " "
        return sample.substring(0, index + anchor.length) + gap + "<caret>" + sample.substring(index + anchor.length)
    }

    /** The sample with the written reference `&name` of the `WITH SYNTAX` list replaced by [replacement]. */
    private fun withReplaced(name: String, replacement: String): String {
        val start = sample.indexOf("WITH SYNTAX")
        val index = sample.indexOf("&$name", start)
        check(index >= 0) { "no reference '&$name' in the sample" }
        return sample.substring(0, index) + replacement + sample.substring(index + name.length + 1)
    }

    private val types = listOf("INTEGER", "UTF8String", "BOOLEAN", "OCTET STRING", "SEQUENCE")

    /**
     * Use case: the caret stands behind the type of every value field, in front of the keyword that is written there
     * already (`UNIQUE`, `OPTIONAL`, `DEFAULT 3`).
     * Expected: the keywords of a field are offered, `UNIQUE` as well, as none stands in front of the caret; no type is
     * offered again.
     */
    fun testKeywordsBehindTypeOfValueFields() {
        for (anchor in listOf("&code INTEGER", "&name UTF8String", "&retries INTEGER")) {
            val offer = offer(caretAfter(anchor))
            assertContainsElements(offer.items, "UNIQUE", "OPTIONAL", "DEFAULT")
            assertDoesntContain(offer.items, *types.toTypedArray())
        }
    }

    /**
     * Use case: the caret stands behind the name of every type field, in front of the keyword that is written there
     * already (`OPTIONAL`, `DEFAULT INTEGER`) or of the comma.
     * Expected: `OPTIONAL` and `DEFAULT` are offered, never `UNIQUE` or a type.
     */
    fun testKeywordsBehindNameOfTypeFields() {
        for (anchor in listOf("&Argument", "&Result", "&Fallback")) {
            val offer = offer(caretAfter(anchor))
            assertContainsElements(offer.items, "OPTIONAL", "DEFAULT")
            assertDoesntContain(offer.items, "UNIQUE")
            assertDoesntContain(offer.items, *types.toTypedArray())
        }
    }

    /**
     * Use case: the caret stands behind the keyword that is written already.
     * Expected: `UNIQUE` is not offered a second time, behind `OPTIONAL` or `DEFAULT` nothing of the field is offered,
     * and never a type.
     */
    fun testNothingTwiceBehindTheKeywords() {
        val behindUnique = offer(caretAfter("&code INTEGER UNIQUE"))
        assertContainsElements(behindUnique.items, "OPTIONAL", "DEFAULT")
        assertDoesntContain(behindUnique.items, "UNIQUE", *types.toTypedArray())

        for (anchor in listOf("&name UTF8String OPTIONAL", "&retries INTEGER DEFAULT 3", "&Result OPTIONAL")) {
            val offer = offer(caretAfter(anchor))
            assertDoesntContain(offer.items, "UNIQUE", "OPTIONAL", "DEFAULT", *types.toTypedArray())
        }
    }

    /**
     * Use case: the caret stands behind the name of a value field.
     * Expected: the types are due there.
     */
    fun testTypesBehindNameOfValueField() {
        val offer = offer(caretAfter("&name "))
        assertContainsElements(offer.items, "INTEGER", "UTF8String", "BOOLEAN")
    }

    /**
     * Use case: the caret stands behind `::=` of the class, behind its field list and behind `WITH`.
     * Expected: `CLASS`, `WITH SYNTAX` and `SYNTAX`, none of them when it is written.
     */
    fun testKeywordsOfTheClass() {
        assertContainsElements(offer(caretAfter("OPERATION ::=")).items, "CLASS")
        assertDoesntContain(offer(caretAfter("}\n")).items, "WITH SYNTAX")
        val withoutSyntax = sample.substringBefore("WITH SYNTAX").trimEnd() + " <caret>"
        assertContainsElements(offer(withoutSyntax).items, "WITH SYNTAX")
        assertContainsElements(offer(sample.substringBefore("SYNTAX") + "<caret>").items, "SYNTAX")
    }

    /**
     * Use case: a reference of the `WITH SYNTAX` list is completed in place, for every field: directly behind the `&`, behind
     * the first letter, without the `&` at the beginning of the word and behind its first letter, with the rest of the
     * word still standing behind the caret.
     * Expected: the field is suggested at every one of these places (or inserted, if it is the only candidate), for value
     * fields and type fields alike.
     */
    fun testReferenceIsCompletedInPlaceWhileTheRestStands() {
        val problems = ArrayList<String>()
        for (name in listOf("code", "name", "retries", "Argument", "Result", "Fallback")) {
            val first = name.take(1)
            val rest = name.drop(1)
            val variants = mapOf(
                "after &" to "&<caret>$name", "after &$first" to "&$first<caret>$rest", "before &" to "<caret>&$name",
                "word start" to "<caret>$name", "after $first" to "$first<caret>$rest",
            )
            for ((label, replacement) in variants) {
                val offer = offer(withReplaced(name, replacement))
                if (!offer.inserted && name !in offer.items) problems += "$name, $label: ${offer.items}"
            }
        }
        assertEquals(emptyList<String>(), problems)
    }

    /**
     * Use case: a reference of the `WITH SYNTAX` list is written new, for every field: only the `&`, the `&` and the first
     * letter, nothing, the first letter without `&`.
     * Expected: the field is suggested at every one of these places.
     */
    fun testReferenceIsCompletedWhileItIsTyped() {
        val problems = ArrayList<String>()
        for (name in listOf("code", "name", "retries", "Argument", "Result", "Fallback")) {
            val first = name.take(1)
            val variants = mapOf(
                "only &" to "&<caret>", "& and first letter" to "&$first<caret>", "nothing" to "<caret>", "first letter" to "$first<caret>",
            )
            for ((label, replacement) in variants) {
                val offer = offer(withReplaced(name, replacement))
                if (!offer.inserted && name !in offer.items) problems += "$name, $label: ${offer.items}"
            }
        }
        assertEquals(emptyList<String>(), problems)
    }

    /**
     * Use case: a reference is completed in place and the field is the only candidate, so it is inserted.
     * Expected: it is written with its `&`, once, and nothing else of the list changes.
     */
    fun testInsertedReferenceKeepsTheAmpersandOnce() {
        for (name in listOf("code", "Argument")) {
            val offer = offer(withReplaced(name, "<caret>"))
            if (offer.inserted) {
                assertTrue(offer.text, offer.text.contains("&$name"))
                assertFalse(offer.text, offer.text.contains("&&"))
            }
        }
    }
}
