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
 * Tests for the tags and the constraints of type assignments (`Name ::= [0] INTEGER (1..5)`): the tags and constraints
 * of a type assignment are parsed, checked and followed through references exactly like the ones of the type of a
 * value assignment, in every tag default.
 */
class AsnTypeAssignmentTagConstraintTest : BasePlatformTestCase() {
    private val violated = AsnBundle.message("annotator.constraint.violated", "\u0000").substringBefore('\u0000')

    private val duplicate = AsnBundle.message("annotator.tag.duplicate", "\u0000", "").substringBefore('\u0000')

    private fun errors(body: String, header: String = ""): List<String> {
        myFixture.configureByText(AsnFileType, "M DEFINITIONS $header::= BEGIN $body END")
        return myFixture.doHighlighting().filter { it.severity == HighlightSeverity.ERROR }.mapNotNull { it.description }
    }

    /**
     * Use case: a constrained type assignment of every kind of constraint, and a value assignment of the same type.
     * Expected: the same errors are reported for the type assignment's values as for the value assignment's.
     */
    fun testConstraintsOfTypeAssignmentActLikeThoseOfValueAssignment() {
        val cases = listOf(
            "INTEGER (1..5)" to listOf("0" to true, "3" to false, "6" to true),
            "INTEGER (1 | 5 | 9)" to listOf("4" to true, "5" to false),
            "INTEGER (MIN..10)" to listOf("11" to true, "-4" to false),
            "UTF8String (SIZE (2..4))" to listOf("\"a\"" to true, "\"abc\"" to false, "\"abcde\"" to true),
            "UTF8String (FROM (\"a\"..\"z\"))" to listOf("\"abc\"" to false, "\"ABC\"" to true),
        )
        for ((type, values) in cases) {
            for ((value, isViolated) in values) {
                val viaType = errors("T ::= $type x T ::= $value").any { it.startsWith(violated) }
                val direct = errors("x $type ::= $value").any { it.startsWith(violated) }
                assertEquals("$type = $value (direct)", isViolated, direct)
                assertEquals("$type = $value (type assignment)", direct, viaType)
            }
        }
    }

    /**
     * Use case: constraints written on every level of a chain of five type assignments.
     * Expected: a value must satisfy all of them, the tightest one decides.
     */
    fun testConstraintsOnEveryLevelOfFiveLevels() {
        val body = "A ::= INTEGER (0..100) B ::= A (1..90) C ::= B (2..80) D ::= C (3..70) E ::= D (4..60) "
        for (value in listOf("4", "30", "60")) {
            assertEquals(value, emptyList<String>(), errors(body + "x E ::= $value"))
        }
        for (value in listOf("0", "3", "61", "100")) {
            assertTrue(value, errors(body + "x E ::= $value").any { it.startsWith(violated) })
        }
    }

    /**
     * Use case: every prefix of type assignments with constraints is typed.
     * Expected: the parser never fails and the tree covers the text.
     */
    fun testEveryPrefixOfConstrainedTypeAssignment() {
        val text = "M DEFINITIONS ::= BEGIN T ::= UTF8String (SIZE (1..5) ^ FROM (\"a\"..\"z\")) U ::= T (SIZE (2)) END"
        for (length in 0..text.length) {
            val prefix = text.substring(0, length)
            val file = myFixture.configureByText(AsnFileType, prefix)
            assertEquals(prefix, file.text)
            PsiTreeUtil.findChildrenOfType(file, PsiErrorElement::class.java)
        }
    }

    /**
     * Use case: tags on type assignments and behind references, in every tag default.
     * Expected: no error for plain, `IMPLICIT`, `EXPLICIT` and nested tags, wherever they stand.
     */
    fun testTagsAreAcceptedInEveryDefault() {
        for (header in listOf("", "EXPLICIT TAGS ", "IMPLICIT TAGS ", "AUTOMATIC TAGS ")) {
            val body = "A ::= [0] INTEGER B ::= [1] IMPLICIT A C ::= [2] EXPLICIT B D ::= [3] [4] C " +
                "P ::= SEQUENCE { a [5] D, b [6] IMPLICIT B OPTIONAL } x P ::= { a 1 }"
            assertEquals(header, emptyList<String>(), errors(body, header))
        }
    }

    /**
     * Use case: the components of a `SET` have the same tag, written on the type assignment they name.
     * Expected: the duplicate is found through the reference, a different tag or `AUTOMATIC TAGS` clears it.
     */
    fun testDuplicateTagThroughReferences() {
        val same = "T ::= [0] INTEGER S ::= SET { a T, b T }"
        assertTrue(errors(same).any { it.startsWith(duplicate) })
        assertFalse(errors("T ::= [0] INTEGER S ::= SET { a T, b [1] T }").any { it.startsWith(duplicate) })
        assertFalse(errors(same, "AUTOMATIC TAGS ").any { it.startsWith(duplicate) })
    }

    /**
     * Use case: a `CHOICE` whose alternatives are the same untagged type, behind a reference.
     * Expected: the duplicate is reported for the type the references end in.
     */
    fun testDuplicateChoiceAlternativesThroughReferences() {
        assertTrue(errors("T ::= INTEGER C ::= CHOICE { a T, b T }").any { it.startsWith(duplicate) })
        assertFalse(errors("T ::= INTEGER C ::= CHOICE { a T, b BOOLEAN }").any { it.startsWith(duplicate) })
    }
}
