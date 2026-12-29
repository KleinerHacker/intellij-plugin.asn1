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

package org.pcsoft.intellij.plugin.asn1.language.parser.psi

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDocCommentSupport.CompletionContext
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDocCommentSupport.CompletionKind
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocTag

/**
 * Tests for [AsnDocCommentSupport]: reading the tags of a documentation comment.
 */
class AsnDocCommentSupportTest : BasePlatformTestCase() {
    private fun tags(text: String) = AsnDocCommentSupport.tagsOf(text)

    private fun words(text: String) = tags(text).map { it.word }

    private fun contextOf(beforeCaret: String) = AsnDocCommentSupport.completionContextAt(beforeCaret)

    /**
     * Use case: every known tag is written at the start of a line, with and without asterisk and colon.
     * Expected: each is read as its tag, upper and lower case do not matter.
     */
    fun testEveryKnownTag() {
        val text = "/**\n" + AsnDocTag.entries.joinToString("\n") { " * @${it.word}: text" } + "\n */"

        assertEquals(AsnDocTag.entries.toList(), tags(text).map { it.tag })
        assertEquals(listOf(AsnDocTag.NOTE), tags("/**\n@Note text */").map { it.tag })
        assertEquals(listOf(AsnDocTag.BRIEF), tags("/** @brief: text */").map { it.tag })
    }

    /**
     * Use case: tags which are not supported, `@unit` among them.
     * Expected: they are read without a known tag, their word is kept.
     */
    fun testUnknownTags() {
        val found = tags("/**\n * @unit: metre\n * @no-such-tag\n */")

        assertEquals(listOf("unit", "no-such-tag"), found.map { it.word })
        assertTrue(found.all { it.tag == null })
    }

    /**
     * Use case: "@" in a running text, as in an e-mail address or an operation code in braces.
     * Expected: it is no tag.
     */
    fun testAtSignInRunningText() {
        assertEquals(emptyList<String>(), words("/** send to jane@example.org or use {@opcode}, see @other */"))
        assertEquals(emptyList<String>(), words("/** jane@ref.org */"))
    }

    /**
     * Use case: `@ref` stands in the middle of a text and at the start of a line.
     * Expected: both are read, the one at the start of the line only once.
     */
    fun testReferencesInTheMiddleOfAText() {
        val found = tags("/** Like @ref First and {@ref Second}.\n * @ref Third\n */")

        assertEquals(listOf("First", "Second", "Third"), found.map { it.value })
        assertEquals(listOf(true, true, false), found.map { it.inline })
    }

    /**
     * Use case: the names behind `@ref` and `@field`, with colon or ampersand.
     * Expected: the name and its range; the ampersand, the colon and a trailing hyphen do not belong to it.
     */
    fun testValuesAndRanges() {
        val text = "/**\n * @field &code: the code\n * @field: name\n * @ref Type-Name-\n * @param value\n */"
        val found = tags(text)

        assertEquals(listOf("code", "name", "Type-Name", "value"), found.map { it.value })
        for (tag in found) {
            assertEquals("@${tag.word}", tag.tagRange.substring(text))
            assertEquals(tag.value, tag.valueRange?.substring(text))
        }
    }

    /**
     * Use case: the name is missing or stands on the next line.
     * Expected: the tag has no value.
     */
    fun testMissingValue() {
        assertEquals(listOf(null, null), tags("/**\n * @ref\n * @field\n * name\n */").map { it.value })
    }

    /**
     * Use case: comments which are no documentation comments.
     * Expected: no tags.
     */
    fun testOtherCommentsHaveNoTags() {
        assertEquals(emptyList<String>(), words("/* @field a */"))
        assertEquals(emptyList<String>(), words("-- @field a"))
        assertEquals(emptyList<String>(), words("/**/"))
    }

    /**
     * Use case: a documentation comment is typed character by character.
     * Expected: every beginning of it is read without failure.
     */
    fun testEveryPrefixIsRead() {
        val text = "/**\n * See @ref A.\n * @field &b: c\n * @unit\n */"
        for (end in 0..text.length) {
            val prefix = text.substring(0, end)
            tags(prefix).forEach { assertTrue(prefix, it.tagRange.endOffset <= end) }
            contextOf(prefix)
        }
    }

    /**
     * Use case: a tag is removed: on the opening line, in the middle, at the end, with a description over two lines.
     * Expected: the tag and its whole description are gone, the rest and the closing of the comment stay.
     */
    fun testWithoutTag() {
        fun removed(text: String) = AsnDocCommentSupport.withoutTag(text, tags(text).first { it.word == "field" })

        assertEquals("/** */", removed("/** @field a */"))
        assertEquals("/** */", removed("/**\n * @field a */"))
        assertEquals("/**\n */", removed("/**\n * @field a: x\n */"))
        assertEquals("/**\n * @note n\n */", removed("/** @field a\n * @note n\n */"))
        assertEquals(
            "/**\n * Text\n * @note y\n */",
            removed("/**\n * Text\n * @field a: x\n *   more\n * @note y\n */"),
        )
        assertEquals("/** Text */", removed("/** Text\n * @field a: x **/").replace("**/", "*/"))
    }

    /**
     * Use case: the caret stands where a tag or the name of a tag is written.
     * Expected: the kind of what is written there and the part typed already.
     */
    fun testCompletionContext() {
        assertEquals(CompletionContext(CompletionKind.TAG, ""), contextOf("/** @"))
        assertEquals(CompletionContext(CompletionKind.TAG, "fi"), contextOf("/**\n * @fi"))
        assertEquals(CompletionContext(CompletionKind.INLINE_TAG, "r"), contextOf("/** like @r"))
        assertEquals(CompletionContext(CompletionKind.INLINE_TAG, ""), contextOf("/** {@"))
        assertEquals(CompletionContext(CompletionKind.REF, ""), contextOf("/** like @ref "))
        assertEquals(CompletionContext(CompletionKind.REF, "Ty"), contextOf("/** {@ref Ty"))
        assertEquals(CompletionContext(CompletionKind.FIELD, "na"), contextOf("/**\n * @field: na"))
        assertEquals(CompletionContext(CompletionKind.FIELD, "co"), contextOf("/**\n * @field &co"))
        assertEquals(CompletionContext(CompletionKind.FIELD, ""), contextOf("/**\n * @param "))
    }

    /**
     * Use case: the caret stands in plain text, behind the name of a tag, or in an ordinary comment.
     * Expected: nothing of a tag is written there.
     */
    fun testNoCompletionContext() {
        assertNull(contextOf("/** text"))
        assertNull(contextOf("/** jane@"))
        assertNull(contextOf("/** @ref A "))
        assertNull(contextOf("/** @see the "))
        assertNull(contextOf("/* @"))
    }

    /**
     * Use case: `@see` with a name, with free text, with a web address and with a reference in braces.
     * Expected: only a first word which stands for itself is a name; `@see` itself keeps having no value.
     */
    fun testNamesBehindSee() {
        val text = "/**\n * @see Level\n * @see: Speed, too\n * @see ITU-T X.680\n * @see https://example.org\n" +
            " * @see www.example.org\n * @see {@ref A}\n * @see\n */"

        assertEquals(listOf("Level", "Speed", "ITU-T"), AsnDocCommentSupport.seeNamesOf(text).map { it.value })
        assertEquals(listOf("Level"), AsnDocCommentSupport.seeNamesOf("/** @see Level*/").map { it.value })
        assertTrue(tags(text).filter { it.tag == AsnDocTag.SEE }.all { it.value == null })
    }

    /**
     * Use case: the caret stands in the first word behind `@see`.
     * Expected: a name may be completed there.
     */
    fun testCompletionBehindSee() {
        assertEquals(CompletionContext(CompletionKind.SEE, ""), contextOf("/** @see "))
        assertEquals(CompletionContext(CompletionKind.SEE, "Le"), contextOf("/**\n * @see: Le"))
    }
}
