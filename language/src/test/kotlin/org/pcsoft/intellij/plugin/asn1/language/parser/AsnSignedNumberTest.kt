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

import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.psi.PsiErrorElement
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType

/**
 * Tests the sign of the numbers of enumeration items and named bits (ITU-T X.680): the value of an `ENUMERATED` item is a
 * signed number (clauses 19.1 and 20.1), the bit number of a named bit is a plain number (clause 22.1). The parser accepts a
 * sign in both places, the annotator reports the one that is wrong.
 */
class AsnSignedNumberTest : BasePlatformTestCase() {
    private fun errors(body: String): List<String> {
        myFixture.configureByText(AsnFileType, "M DEFINITIONS ::= BEGIN $body END")
        return myFixture.doHighlighting().filter { it.severity == HighlightSeverity.ERROR }.mapNotNull { it.description }
    }

    private fun parserErrors(body: String) =
        PsiTreeUtil.findChildrenOfType(
            myFixture.configureByText(AsnFileType, "M DEFINITIONS ::= BEGIN $body END"), PsiErrorElement::class.java,
        ).toList()

    /**
     * Use case: an enumeration with negative values, with and without a space behind the minus.
     * Expected: no parser error and no error of the annotator.
     */
    fun testNegativeEnumerationValues() {
        val body = "x ENUMERATED { low(-1), mid(0), high(1) } ::= low y ENUMERATED { a(- 5), b(-6) } ::= a"

        assertEquals(emptyList<PsiErrorElement>(), parserErrors(body))
        assertEquals(emptyList<String>(), errors(body))
    }

    /**
     * Use case: two items with the same value, with and without the same sign, and the same value with a space.
     * Expected: only the real duplicates (`-1` and `-1`, `-1` and `- 1`) are reported, `-1` and `1` are different values.
     */
    fun testDuplicateValueRespectsTheSign() {
        val duplicate = AsnBundle.message("annotator.enumeration-item.value.duplicate")

        assertTrue(errors("x ENUMERATED { a(-1), b(-1) } ::= a").contains(duplicate))
        assertTrue(errors("x ENUMERATED { a(-1), b(- 1) } ::= a").contains(duplicate))
        assertFalse(errors("x ENUMERATED { a(-1), b(1) } ::= a").contains(duplicate))
    }

    /**
     * Use case: a named bit with a negative bit number, and one with a plain number.
     * Expected: the negative one is reported, without a parser error; the plain one is not.
     */
    fun testNegativeBitNumberIsAnError() {
        val negative = AsnBundle.message("annotator.named-bit.number.negative")

        assertEquals(emptyList<PsiErrorElement>(), parserErrors("x BIT STRING { a(-1) } ::= '0'B"))
        assertTrue(errors("x BIT STRING { a(-1) } ::= '0'B").contains(negative))
        assertFalse(errors("x BIT STRING { a(1) } ::= '0'B").contains(negative))
    }

    private val places = listOf(
        "x BIT STRING { a(##) } ::= '0'B",
        "x ENUMERATED { a(##) } ::= a",
        "x [##] INTEGER ::= 1",
        "x OBJECT IDENTIFIER ::= { 1 ## }",
        "x OBJECT IDENTIFIER ::= { iso(##) }",
    )

    private val forms = listOf("5", "-5", "- 5", "1.5", "-1.5", "0", "007")

    /**
     * Use case: every place that takes a number is written with every form of a number: plain, negative, with a space
     * behind the minus, real, negative real and with a leading zero.
     * Expected: the parser accepts each of them without an error element; whether the form is allowed there is the
     * business of the annotator.
     */
    fun testEveryPlaceAcceptsEveryFormOfANumber() {
        for (place in places) {
            for (form in forms) {
                val body = place.replace("##", form)
                assertEquals(body, emptyList<PsiErrorElement>(), parserErrors(body))
            }
        }
    }

    /**
     * Use case: a real number where a whole number is required (named bit, enumeration item, tag, arc).
     * Expected: each is reported as not whole; a whole number is not.
     */
    fun testRealNumberIsReported() {
        val message = AsnBundle.message("annotator.number.not-whole")

        for (place in places) {
            assertTrue(place, errors(place.replace("##", "1.5")).contains(message))
            assertFalse(place, errors(place.replace("##", "5")).contains(message))
        }
    }

    /**
     * Use case: a negative number as the number of an arc, of an enumeration item and of a tag.
     * Expected: the arc and the tag report it, the enumeration item does not.
     */
    fun testNegativeNumberPerPlace() {
        val arc = AsnBundle.message("annotator.oid.number.negative")

        assertTrue(errors("x OBJECT IDENTIFIER ::= { 1 -2 }").contains(arc))
        assertTrue(errors("x OBJECT IDENTIFIER ::= { iso(-2) }").contains(arc))
        assertTrue(errors("x [-1] INTEGER ::= 1").contains(AsnBundle.message("annotator.tag.number.negative")))
        assertFalse(errors("x ENUMERATED { a(-1) } ::= a").contains(arc))
    }

    private fun negativeZeroWarnings(body: String): List<String> {
        myFixture.configureByText(AsnFileType, "M DEFINITIONS ::= BEGIN $body END")
        val text = myFixture.file.text
        return myFixture.doHighlighting()
            .filter { it.severity == HighlightSeverity.WEAK_WARNING && it.description == AsnBundle.message("annotator.number.negative-zero") }
            .map { text.substring(it.startOffset, it.endOffset) }
    }

    /**
     * Use case: a zero with a minus sign in the places that take a number (value, tag, enumeration item, bit number,
     * arc), with a space behind the minus, and numbers that are no zero.
     * Expected: every negative zero is a weak warning on the minus sign and the zero together; `-5`, `0` and `10` are not.
     */
    fun testNegativeZeroIsAWeakWarning() {
        assertEquals(listOf("-0"), negativeZeroWarnings("x INTEGER ::= -0"))
        assertEquals(listOf("- 0"), negativeZeroWarnings("x INTEGER ::= - 0"))
        assertEquals(listOf("-0"), negativeZeroWarnings("x [-0] INTEGER ::= 1"))
        assertEquals(listOf("-0"), negativeZeroWarnings("x ENUMERATED { a(-0) } ::= a"))
        assertEquals(listOf("-0"), negativeZeroWarnings("x BIT STRING { a(-0) } ::= '0'B"))
        assertEquals(listOf("-0"), negativeZeroWarnings("x OBJECT IDENTIFIER ::= { 1 -0 }"))
        assertEquals(emptyList<String>(), negativeZeroWarnings("x INTEGER ::= -5 y INTEGER ::= 0 z INTEGER ::= 10"))
    }

    /**
     * Use case: the quickfix of a negative zero is applied, with and without a space behind the minus.
     * Expected: the minus sign (and the space) is gone, the zero stays.
     */
    fun testQuickfixRemovesTheMinus() {
        for ((before, after) in listOf("x INTEGER ::= -0" to "x INTEGER ::= 0", "x INTEGER ::= - 0" to "x INTEGER ::= 0")) {
            myFixture.configureByText(AsnFileType, "M DEFINITIONS ::= BEGIN $before END")
            val fix = myFixture.getAllQuickFixes().first { it.text == AsnBundle.message("quickfix.number.remove-minus") }
            myFixture.launchAction(fix)

            assertEquals("M DEFINITIONS ::= BEGIN $after END", myFixture.file.text)
        }
    }

    /**
     * Use case: the minus of a number is written without a number behind it.
     * Expected: the text stays complete and the parser never throws.
     */
    fun testMinusWithoutNumberKeepsTheText() {
        for (body in listOf("x ENUMERATED { a(-) } ::= a", "x BIT STRING { a(-) } ::= '0'B", "x ENUMERATED { a(-, b) } ::= a")) {
            assertEquals(body, "M DEFINITIONS ::= BEGIN $body END", myFixture.configureByText(AsnFileType, "M DEFINITIONS ::= BEGIN $body END").text)
        }
    }
}
