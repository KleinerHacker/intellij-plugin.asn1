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

import com.intellij.psi.PsiElement
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType
import org.pcsoft.intellij.plugin.asn1.language.types.AsnBuiltinType

/**
 * Tests of [AsnExpectedTypeScanner] and the type index behind it with a type assignment whose name starts with a
 * lowercase letter (see skill `parser`): such a declaration is a type assignment like any other, it neither ends up
 * as a value assignment nor changes the types of the assignments around it.
 */
class AsnExpectedTypeScannerSpellingTest : BasePlatformTestCase() {
    private val wrongNames = listOf("person", "p", "person-type", "pERSON")

    private fun module(body: String) = "M DEFINITIONS ::= BEGIN $body END"

    /** The type of the value that starts at `<caret>` in [text], `null` if there is none. */
    private fun typeAt(text: String): AsnExpectedType? {
        myFixture.configureByText(AsnFileType, text)
        val position: PsiElement = checkNotNull(myFixture.file.findElementAt(myFixture.caretOffset))
        lastTokens = generateSequence(com.intellij.psi.util.PsiTreeUtil.prevLeaf(position, true)) { com.intellij.psi.util.PsiTreeUtil.prevLeaf(it, true) }
            .filterNot { it is com.intellij.psi.PsiWhiteSpace }
            .take(14).joinToString(" ") { "${it.node?.elementType}:'${it.text}'" }
        return AsnExpectedTypeScanner.typeOfValueAt(AsnPrecedingTokens.of(position))
    }

    /** The tokens in front of the caret of the last [typeAt], for the message of a failed assertion. */
    private var lastTokens = ""

    /**
     * Use case: a wrongly spelled type assignment stands in front of the type that types a value.
     * Expected: the value is still typed with the type behind it, the wrong name is not taken for a value assignment.
     */
    fun testWrongNameInFrontOfTheTypeOfAValue() {
        for (name in wrongNames) {
            val type = typeAt(module("$name ::= BOOLEAN TypeA ::= INTEGER x TypeA ::= <caret>1"))
            assertEquals(name, AsnBuiltinType.INTEGER, type?.builtinType)
        }
    }

    /**
     * Use case: a value assignment whose name starts with an uppercase letter stands behind a type assignment, in front
     * of or behind the type that types a value.
     * Expected: the type assignment before it keeps its type, and the value is typed with the type assignment behind.
     */
    fun testUppercaseValueNameBehindATypeAssignment() {
        for (name in listOf("Limit", "L", "Max-Value", "LIMIT")) {
            val type = typeAt(module("TypeA ::= INTEGER $name BOOLEAN ::= TRUE x TypeA ::= <caret>1"))
            assertEquals(name, AsnBuiltinType.INTEGER, type?.builtinType)
            val own = typeAt(module("TypeA ::= INTEGER $name TypeA ::= <caret>1"))
            assertEquals(name, AsnBuiltinType.INTEGER, own?.builtinType)
        }
    }

    /**
     * Use case: a wrongly spelled type assignment stands directly behind the type that types a value.
     * Expected: the type of the value ends in front of the wrong name, it does not swallow the following assignment.
     */
    fun testWrongNameBehindTheTypeOfAValue() {
        for (name in wrongNames) {
            val type = typeAt(module("TypeA ::= INTEGER $name ::= BOOLEAN x TypeA ::= <caret>1"))
            assertEquals(name, AsnBuiltinType.INTEGER, type?.builtinType)
        }
    }

    /**
     * Use case: a wrongly spelled type assignment stands between a structure and the value that is typed with it.
     * Expected: the names declared in the structure are still found for the value that starts at the caret.
     */
    fun testWrongNameBehindAStructure() {
        for (name in wrongNames) {
            val type = typeAt(module("TypeA ::= SEQUENCE { name UTF8String } $name ::= BOOLEAN x TypeA ::= <caret>{ }"))
            assertEquals("$name, tokens in front: $lastTokens, type: ${type?.builtinType}", listOf("name"), type?.declaredNames)
        }
    }

    /**
     * Use case: the caret stands behind the `::=` of a wrongly spelled type assignment.
     * Expected: that is no value position, there is no value to check.
     */
    fun testAssignOfAWronglySpelledTypeAssignmentIsNoValuePosition() {
        for (name in wrongNames) {
            assertNull(name, typeAt(module("$name ::= <caret>INTEGER")))
        }
    }
}
