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

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.AsnBundle

/**
 * Tests for the quick fixes of information object classes: [AsnAddAmpersandFix], [AsnRemoveFieldTypeFix] and
 * [AsnRemoveUniqueFix], each for every place it is offered at, and the previews of them.
 */
class AsnClassFixesTest : BasePlatformTestCase() {
    private fun module(body: String) = "M DEFINITIONS ::= BEGIN $body END"

    private fun apply(body: String, fixText: String): String {
        myFixture.configureByText("test.asn", module(body))
        myFixture.doHighlighting()
        val fix = myFixture.getAllQuickFixes().firstOrNull { it.text == fixText }
            ?: error("No fix '$fixText' in ${myFixture.getAllQuickFixes().map { it.text }}")
        myFixture.launchAction(fix)
        return myFixture.file.text.removePrefix("M DEFINITIONS ::= BEGIN ").removeSuffix(" END")
    }

    private fun fixes(body: String): List<String> {
        myFixture.configureByText("test.asn", module(body))
        myFixture.doHighlighting()
        return myFixture.getAllQuickFixes().map { it.text }
    }

    private fun ampersand(name: String) = AsnBundle.message("quickfix.class-field.add-ampersand", name)

    /**
     * Use case: a field of the field list is written without ampersand, as value field and as type field, with the caret
     * on the name.
     * Expected: the fix writes the ampersand in front of the name, the rest stays.
     */
    fun testAddAmpersandInFieldList() {
        assertEquals("OP ::= CLASS { &code INTEGER }", apply("OP ::= CLASS { <caret>code INTEGER }", ampersand("code")))
        assertEquals("OP ::= CLASS { &Arg, &x INTEGER }", apply("OP ::= CLASS { <caret>Arg, &x INTEGER }", ampersand("Arg")))
    }

    /**
     * Use case: a field of the `WITH SYNTAX` list is written without ampersand: a lowercase word (value field) and an
     * uppercase word that is a type field of the class.
     * Expected: the fix writes the ampersand in front of the word, so the reference resolves afterwards.
     */
    fun testAddAmpersandInSyntaxList() {
        val head = "OP ::= CLASS { &code INTEGER, &Arg } WITH SYNTAX"
        assertEquals("$head { CODE &code }", apply("$head { CODE <caret>code }", ampersand("code")))
        assertEquals("$head { ARG &Arg }", apply("$head { ARG <caret>Arg }", ampersand("Arg")))
        assertEquals("$head { X [ARG &Arg] }", apply("$head { X [ARG <caret>Arg] }", ampersand("Arg")))
    }

    /**
     * Use case: a type field declares a type, with and without `OPTIONAL` behind it.
     * Expected: the fix removes the type with the blank in front of it, the optionality stays.
     */
    fun testRemoveFieldType() {
        val text = AsnBundle.message("quickfix.class-field.remove-type")
        assertEquals("OP ::= CLASS { &Arg }", apply("OP ::= CLASS { &Arg <caret>INTEGER }", text))
        assertEquals("OP ::= CLASS { &Arg OPTIONAL }", apply("OP ::= CLASS { &Arg <caret>INTEGER OPTIONAL }", text))
        assertEquals("OP ::= CLASS { &a INTEGER, &Arg }", apply("OP ::= CLASS { &a INTEGER, &Arg <caret>UTF8String }", text))
    }

    /**
     * Use case: `UNIQUE` stands behind a type field, alone and behind a type that is removed by the other fix as well.
     * Expected: the fix removes the keyword with the blank in front of it and nothing else.
     */
    fun testRemoveUnique() {
        val text = AsnBundle.message("quickfix.class-field.remove-unique")
        assertEquals("OP ::= CLASS { &Arg }", apply("OP ::= CLASS { &Arg <caret>UNIQUE }", text))
        assertEquals("OP ::= CLASS { &Arg INTEGER }", apply("OP ::= CLASS { &Arg INTEGER <caret>UNIQUE }", text))
        assertEquals("OP ::= CLASS { &Arg OPTIONAL }", apply("OP ::= CLASS { &Arg <caret>UNIQUE OPTIONAL }", text))
    }

    /**
     * Use case: a correct field, and a value field that is `UNIQUE`.
     * Expected: no fix of the three is offered, as nothing is wrong.
     */
    fun testNoFixForCorrectFields() {
        val offered = fixes("OP ::= CLASS { <caret>&code INTEGER UNIQUE, &Arg } WITH SYNTAX { C &code A &Arg }")
        val own = listOf(
            AsnBundle.message("quickfix.class-field.remove-type"), AsnBundle.message("quickfix.class-field.remove-unique"),
            ampersand("code"), ampersand("Arg"),
        )
        assertTrue(offered.toString(), offered.none { it in own })
    }

    /**
     * Use case: the previews of the fixes, as the IDE shows them in the popup, are asked for.
     * Expected: every fix has a text and a family name, the family names are the ones of the bundle.
     */
    fun testTextsAndFamilies() {
        myFixture.configureByText("test.asn", module("OP ::= CLASS { code INTEGER, &Arg INTEGER UNIQUE }"))
        myFixture.doHighlighting()
        val actions = myFixture.getAllQuickFixes()
        val families = actions.map { it.familyName }
        assertTrue(families.toString(), families.contains(AsnBundle.message("quickfix.class-field.add-ampersand.family")))
        assertTrue(families.toString(), families.contains(AsnBundle.message("quickfix.class-field.remove-type.family")))
        assertTrue(families.toString(), families.contains(AsnBundle.message("quickfix.class-field.remove-unique.family")))
    }
}
