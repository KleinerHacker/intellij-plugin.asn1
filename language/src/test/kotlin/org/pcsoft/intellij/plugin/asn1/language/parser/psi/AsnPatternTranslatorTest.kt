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

/**
 * Tests for [AsnPatternTranslator], the ASN.1 regular expressions of ITU-T X.680 annex A.
 */
class AsnPatternTranslatorTest : BasePlatformTestCase() {
    private fun assertMatches(pattern: String, vararg matching: String) {
        val translated = AsnPatternTranslator.translate(pattern) as? AsnPattern.Valid
        assertNotNull(pattern, translated)
        for (text in matching) assertTrue("$pattern: $text", translated!!.regex.matches(text))
    }

    private fun assertRejects(pattern: String, vararg other: String) {
        val translated = AsnPatternTranslator.translate(pattern) as AsnPattern.Valid
        for (text in other) assertFalse("$pattern: $text", translated.regex.matches(text))
    }

    /**
     * Use case: the examples of the annex.
     * Expected: they match as described there, always as a whole string.
     */
    fun testExamples() {
        assertMatches("fred", "fred")
        assertRejects("fred", "freddy", "afred")
        assertMatches("\\d#3-\\d#4", "555-1212")
        assertMatches("\$\\d#(1,)(\\.\\d#(1,2))?", "\$12345.90", "\$1")
        assertMatches("\\d#3-?\\d#2-?\\d#4", "123-45-5678", "123455678")
        assertMatches("\\w+(\\s\\w+)*\\.", "a sentence of words.")
        assertMatches(".*\\bfred\\b.*", "I am fred the first")
        assertRejects(".*\\bfred\\b.*", "My name is freddy")
    }

    /**
     * Use case: character lists with ranges, complements and literal metacharacters.
     * Expected: they match like in the annex.
     */
    fun testCharacterLists() {
        assertMatches("[0-9]", "5")
        assertMatches("[^0]", "1")
        assertRejects("[^0]", "0")
        assertMatches("[\\d^.-]+", "1^.-")
        assertMatches("[]a]+", "]a")
        assertMatches("[a-]+", "a-")
    }

    /**
     * Use case: repetitions, alternatives, quadruples, escapes and the line break characters.
     * Expected: each is translated.
     */
    fun testOperators() {
        assertMatches("a#(2,3)", "aa", "aaa")
        assertRejects("a#(2,3)", "a", "aaaa")
        assertMatches("a#(,2)b", "b", "aab")
        assertMatches("ab|cd", "ab", "cd")
        assertMatches("{0,0,0,65}", "A")
        assertMatches("[{0,0,0,65}]", "A")
        assertMatches("\\.\\)\\\\", ".)\\")
        assertMatches("\\t\\r\\n", "\t\r\n")
        assertRejects(".", "\n")
    }

    /**
     * Use case: notations naming characters of another definition.
     * Expected: they are valid but not evaluated.
     */
    fun testUnsupportedNotations() {
        assertSame(AsnPattern.Unsupported, AsnPatternTranslator.translate("\\N{BasicLatin}+"))
        assertSame(AsnPattern.Unsupported, AsnPatternTranslator.translate("{name}"))
    }

    /**
     * Use case: broken expressions.
     * Expected: they are invalid, nothing throws.
     */
    fun testInvalidExpressions() {
        for (pattern in listOf(
            "(", ")", "()", "[a", "*a", "a**", "#2", "a#", "a#(3,2)", "a#(,)", "a|", "a\\", "{", "[\\b]", "[z-a]",
        )) {
            assertSame(pattern, AsnPattern.Invalid, AsnPatternTranslator.translate(pattern))
        }
    }
}
