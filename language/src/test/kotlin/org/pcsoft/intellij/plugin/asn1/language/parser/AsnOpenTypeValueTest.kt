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
 * Tests for the value of an open type, which names its type in front of the value (`INTEGER : 5`, X.681 clause 14.6).
 */
class AsnOpenTypeValueTest : BasePlatformTestCase() {
    private val declarations =
        "OPERATION ::= CLASS { &Argument, &code INTEGER } Argument ::= OPERATION.&Argument Color ::= ENUMERATED { red } "

    private fun parserErrors(body: String): List<String> {
        val file = myFixture.configureByText(AsnFileType, "M DEFINITIONS ::= BEGIN $declarations$body END")
        return PsiTreeUtil.findChildrenOfType(file, PsiErrorElement::class.java).map { it.errorDescription }
    }

    private fun errors(body: String): List<String> {
        myFixture.configureByText(AsnFileType, "M DEFINITIONS ::= BEGIN $declarations$body END")
        return myFixture.doHighlighting().filter { it.severity == HighlightSeverity.ERROR }.mapNotNull { it.description }
    }

    /**
     * Use case: values of an open type for builtin, referenced, tagged, constrained, structured and collection types.
     * Expected: they parse and no error is reported.
     */
    fun testOpenTypeValuesAreAccepted() {
        for (value in listOf(
            "INTEGER : 5", "NULL : NULL", "BOOLEAN : TRUE", "Color : red", "OCTET STRING : '00'H",
            "[0] INTEGER : 5", "INTEGER (0..9) : 5", "SEQUENCE OF INTEGER : { 1, 2 }", "SEQUENCE OF INTEGER : { 1 }",
            "SEQUENCE { a INTEGER } : { a 1 }", "CHOICE { a INTEGER } : a : 1", "ENUMERATED { e } : e",
        )) {
            val body = "x Argument ::= $value y INTEGER ::= 4 t Argument ::= INTEGER : y"
            assertEquals(value, emptyList<String>(), parserErrors(body))
            assertEquals(value, emptyList<String>(), errors(body))
        }
    }

    /**
     * Use case: an open type value as the value of a component, a `DEFAULT` value and a list element.
     * Expected: no error.
     */
    fun testNestedOpenTypeValues() {
        val body = "S ::= SEQUENCE { a Argument DEFAULT INTEGER : 1 } L ::= SEQUENCE OF Argument " +
            "s S ::= { a BOOLEAN : TRUE } l L ::= { INTEGER : 1, BOOLEAN : FALSE } " +
            "F ::= SEQUENCE OF OPERATION.&Argument f F ::= { INTEGER : 1 }"
        assertEquals(emptyList<String>(), parserErrors(body))
        assertEquals(emptyList<String>(), errors(body))
    }

    /**
     * Use case: the value behind the colon does not fit the type written in front of it, and a type is written in front
     * of the value of a type that is no open type.
     * Expected: the type mismatch is reported once each.
     */
    fun testMismatches() {
        val mismatch = AsnBundle.message("annotator.value.type-mismatch")
        assertEquals(listOf(mismatch), errors("x Argument ::= BOOLEAN : 5"))
        assertEquals(listOf(mismatch), errors("x INTEGER ::= INTEGER : 5"))
    }

    /**
     * Use case: every prefix of an open type value is typed.
     * Expected: nothing fails, whatever is missing.
     */
    fun testIncompleteInput() {
        val value = "x Argument ::= SEQUENCE OF INTEGER : { 1, 2 }"
        for (length in 0..value.length) {
            myFixture.configureByText(AsnFileType, "M DEFINITIONS ::= BEGIN $declarations${value.take(length)}")
            myFixture.doHighlighting()
        }
    }
}
