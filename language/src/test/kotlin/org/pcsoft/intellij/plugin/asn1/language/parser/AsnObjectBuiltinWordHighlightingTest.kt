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

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType

/**
 * Tests the keyword highlighting of the words of a builtin type in the body of an object, where the notation of
 * `WITH SYNTAX` writes a type as plain words (`ARGUMENT INTEGER`), also in an inline object of an object set.
 */
class AsnObjectBuiltinWordHighlightingTest : BasePlatformTestCase() {
    private val head = "OP ::= CLASS { &code INTEGER, &Arg } WITH SYNTAX { CODE &code ARGUMENT &Arg } " +
        "plain OP ::= { CODE 1 ARGUMENT INTEGER } bits OP ::= { CODE 2 ARGUMENT OCTET STRING } " +
        "user OP ::= { CODE 3 ARGUMENT Level } Level ::= INTEGER "

    private fun keywords(body: String): List<String> {
        val text = "M DEFINITIONS ::= BEGIN $head $body END"
        myFixture.configureByText(AsnFileType, text)
        return myFixture.doHighlighting()
            .filter { it.forcedTextAttributesKey?.externalName == "ASN1_KEYWORD" }
            .map { text.substring(it.startOffset, it.endOffset) }
    }

    /**
     * Use case: objects in the notation of `WITH SYNTAX` whose type is written as words: one word, two words and a
     * user defined type.
     * Expected: the words of the builtin types are keywords, the user defined type and the literals of the class are not.
     */
    fun testBuiltinTypeWordsOfAnObject() {
        val found = keywords("")

        // the field of the class, the word of the object and the type assignment
        assertEquals(3, found.count { it == "INTEGER" })
        assertTrue(found.toString(), found.containsAll(listOf("OCTET", "STRING")))
        assertFalse(found.toString(), found.any { it == "CODE" || it == "ARGUMENT" || it == "Level" })
    }

    /**
     * Use case: an inline object inside an object set names its type as a word.
     * Expected: the word is a keyword there as well.
     */
    fun testBuiltinTypeWordOfAnInlineObject() {
        val without = keywords("").count { it == "INTEGER" }
        val with = keywords("Ops OP ::= { { CODE 9 ARGUMENT INTEGER } | plain }").count { it == "INTEGER" }

        assertEquals(without + 1, with)
    }
}
