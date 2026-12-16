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

package org.pcsoft.intellij.plugin.asn1.language.feature.inspection

import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.AsnBundle

/**
 * Tests for the quickfix [AsnCapitalizeTypeNameFix] of the error for a type assignment name that does not start with an
 * uppercase letter: it makes the first letter an uppercase one, for every spelling and every kind of type.
 */
class AsnCapitalizeTypeNameFixTest : BasePlatformTestCase() {
    private val names = mapOf("person" to "Person", "p" to "P", "person-type" to "Person-type", "pERSON" to "PERSON")
    private val types = listOf("INTEGER", "INTEGER (1..9)", "SEQUENCE { a INTEGER }", "CHOICE { a INTEGER, b BOOLEAN }")

    private fun module(body: String) = "M DEFINITIONS ::= BEGIN $body END"

    private fun configure(name: String, type: String, rest: String = "Next ::= INTEGER") =
        myFixture.configureByText("test.asn", module("<caret>$name ::= $type $rest"))

    private fun errors(): List<String> =
        myFixture.doHighlighting().filter { it.severity == HighlightSeverity.ERROR }.mapNotNull { it.description }

    private fun fixes(newName: String) =
        myFixture.availableIntentions.filter { it.text == AsnBundle.message("quickfix.type-assignment.capitalize", newName) }

    /**
     * Use case: every spelling with a lowercase first letter in front of every kind of type, the caret in the name.
     * Expected: the quickfix is offered with the new name in its label and renames the name, nothing else changes, and
     * no error is left.
     */
    fun testNameIsCapitalized() {
        for ((name, expected) in names) {
            for (type in types) {
                configure(name, type)
                myFixture.doHighlighting()
                myFixture.launchAction(fixes(expected).single())
                assertEquals("'$name ::= $type'", module("$expected ::= $type Next ::= INTEGER"), myFixture.file.text)
                assertEquals("'$name ::= $type'", emptyList<String>(), errors())
            }
        }
    }

    /**
     * Use case: the name is correct already, the caret stands in the name.
     * Expected: the quickfix is not offered.
     */
    fun testNotOfferedForAnUppercaseName() {
        configure("Person", "INTEGER")
        myFixture.doHighlighting()
        assertTrue(myFixture.availableIntentions.none { it.familyName == AsnBundle.message("quickfix.type-assignment.capitalize.family") })
    }

    /**
     * Use case: the capitalized name is taken by another type assignment already.
     * Expected: the fix still renames, the duplicate name is then reported by the annotator.
     */
    fun testTakenNameIsReportedAsDuplicate() {
        configure("person", "INTEGER", "Person ::= BOOLEAN")
        myFixture.doHighlighting()
        myFixture.launchAction(fixes("Person").single())
        assertEquals(listOf(AsnBundle.message("annotator.type-assignment.name.duplicate")), errors())
    }

    /**
     * Use case: the preview of the fix is requested, then the fix is not executed.
     * Expected: the preview shows the new name and the document stays unchanged.
     */
    fun testPreviewDoesNotChangeTheDocument() {
        configure("person", "INTEGER")
        myFixture.doHighlighting()
        val before = myFixture.file.text
        val preview = myFixture.getIntentionPreviewText(fixes("Person").single())
        assertNotNull(preview)
        assertTrue(preview!!.contains("Person ::= INTEGER"))
        assertEquals(before, myFixture.file.text)
    }

    /**
     * Use case: the caret stands somewhere else, not at the name.
     * Expected: the fix is offered on the error only; elsewhere in the file it is not.
     */
    fun testOnlyOfferedAtTheName() {
        // On another line: the quickfixes of the errors of a line are offered anywhere in that line.
        myFixture.configureByText("test.asn", "M DEFINITIONS ::= BEGIN\n person ::= INTEGER\n Next ::= <caret>INTEGER\nEND")
        myFixture.doHighlighting()
        assertTrue(fixes("Person").isEmpty())
    }
}
