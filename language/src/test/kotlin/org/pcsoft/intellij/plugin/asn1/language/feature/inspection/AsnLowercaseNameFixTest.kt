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
 * Tests for the quickfixes of the spelling errors of names: [AsnLowercaseNameFix] for the name of a value assignment, a
 * component, an enumeration item and a named bit that starts with an uppercase letter, and [AsnCapitalizeTypeNameFix]
 * with the references to the renamed type assignment.
 */
class AsnLowercaseNameFixTest : BasePlatformTestCase() {
    private val names = mapOf("Limit" to "limit", "L" to "l", "Max-Value" to "max-Value", "LIMIT" to "lIMIT")
    private val places = listOf(
        "<caret>NAME INTEGER ::= 5",
        "S ::= SEQUENCE { <caret>NAME INTEGER, b BOOLEAN }",
        "S ::= CHOICE { <caret>NAME INTEGER, b BOOLEAN }",
        "E ::= ENUMERATED { <caret>NAME, green(1) }",
        "E ::= ENUMERATED { red, <caret>NAME(2) }",
        "B ::= BIT STRING { <caret>NAME(0), b(1) }",
    )

    private fun module(body: String) = "M DEFINITIONS ::= BEGIN $body END"

    private fun errors(): List<String> =
        myFixture.doHighlighting().filter { it.severity == HighlightSeverity.ERROR }.mapNotNull { it.description }

    private fun fixes(newName: String) =
        myFixture.availableIntentions.filter { it.text == AsnBundle.message("quickfix.name.lowercase", newName) }

    /**
     * Use case: the name of a value assignment, a component, an enumeration item and a named bit starts with an uppercase
     * letter, for every spelling, the caret stands in the name.
     * Expected: the quickfix is offered with the new name, renames only the name, and no error is left.
     */
    fun testNameIsLowercased() {
        for ((name, expected) in names) {
            for (place in places) {
                myFixture.configureByText("test.asn", module(place.replace("NAME", name)))
                myFixture.doHighlighting()
                myFixture.launchAction(fixes(expected).single())
                assertEquals("'$place' with $name", module(place.replace("NAME", expected).replace("<caret>", "")), myFixture.file.text)
                assertEquals("'$place' with $name", emptyList<String>(), errors())
            }
        }
    }

    /**
     * Use case: the name starts with a lowercase letter already, the caret stands in the name.
     * Expected: the quickfix is not offered.
     */
    fun testNotOfferedForALowercaseName() {
        for (place in places) {
            myFixture.configureByText("test.asn", module(place.replace("NAME", "limit")))
            myFixture.doHighlighting()
            assertTrue(place, myFixture.availableIntentions.none { it.familyName == AsnBundle.message("quickfix.name.lowercase.family") })
        }
    }

    /**
     * Use case: the preview of the fix is requested, then the fix is not executed.
     * Expected: the preview shows the new name and the document stays unchanged.
     */
    fun testPreviewDoesNotChangeTheDocument() {
        myFixture.configureByText("test.asn", module("<caret>Limit INTEGER ::= 5"))
        myFixture.doHighlighting()
        val before = myFixture.file.text
        val preview = myFixture.getIntentionPreviewText(fixes("limit").single())
        assertNotNull(preview)
        assertTrue(preview!!.contains("limit INTEGER ::= 5"))
        assertEquals(before, myFixture.file.text)
    }

    /**
     * Use case: a type assignment with a lowercase name is used as a type in a value assignment, a component and a
     * collection, then the name is capitalized by the quickfix.
     * Expected: the declaration and every reference to it are renamed, no error is left (no reference is cut off).
     */
    fun testReferencesAreRenamedWithTheTypeAssignment() {
        myFixture.configureByText(
            "test.asn",
            module("<caret>person ::= INTEGER x person ::= 5 S ::= SEQUENCE { a person } T ::= SEQUENCE OF person"),
        )
        myFixture.doHighlighting()
        myFixture.launchAction(myFixture.availableIntentions.single { it.text == AsnBundle.message("quickfix.type-assignment.capitalize", "Person") })
        assertEquals(
            module("Person ::= INTEGER x Person ::= 5 S ::= SEQUENCE { a Person } T ::= SEQUENCE OF Person"),
            myFixture.file.text,
        )
        assertEquals(emptyList<String>(), errors())
    }
}
