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

package org.pcsoft.intellij.plugin.asn1.language.feature.quickfix

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.PluginBundle

/**
 * Tests for [AsnAddMissingMandatoryComponentsFix]: inserting placeholder values for the missing mandatory
 * components of a `SEQUENCE`/`SET` value, including recursively filled nested structures.
 */
class AsnAddMissingMandatoryComponentsFixTest : BasePlatformTestCase() {
    private fun applyFirstFix(text: String): String {
        myFixture.configureByText("test.asn", text)
        myFixture.doHighlighting()
        val fix = myFixture.getAllQuickFixes()
            .first { it.text == PluginBundle.message("quickfix.named-value-list.add-missing-mandatory") }
        myFixture.launchAction(fix)
        return myFixture.file.text
    }

    /**
     * Use case: a `SEQUENCE` value missing a mandatory `INTEGER` component, with another mandatory component
     * already given a value.
     * Expected: the missing component is appended with a `0` placeholder, separated by a comma from the
     * existing value.
     */
    fun testMissingSimpleComponentIsAppendedWithPlaceholder() {
        val result = applyFirstFix("M DEFINITIONS ::= BEGIN x SEQUENCE { a INTEGER, b INTEGER } ::= { a -1 } END")
        assertTrue(result.contains("{ a -1, b 0 }"))
    }

    /**
     * Use case: a `SET` value missing every one of its two mandatory components, none given a value yet.
     * Expected: both are inserted without a leading comma, each with its own category's placeholder.
     */
    fun testAllMissingComponentsAreInsertedWithoutLeadingComma() {
        val result = applyFirstFix("M DEFINITIONS ::= BEGIN x SET { a INTEGER, b BOOLEAN } ::= { } END")
        assertTrue(result.contains("{ a 0, b FALSE }"))
    }

    /**
     * Use case: a `SEQUENCE` missing a mandatory component that is itself a nested `SEQUENCE` with its own
     * mandatory components.
     * Expected: the nested structure is filled in completely by the same fix, not left for a second pass.
     */
    fun testMissingNestedSequenceComponentIsFilledCompletely() {
        val result = applyFirstFix(
            "M DEFINITIONS ::= BEGIN x SEQUENCE { inner SEQUENCE { a INTEGER, b UTF8String } } ::= { } END",
        )
        assertTrue(result.contains("{ inner { a 0, b \"\" } }"))
    }

    /**
     * Use case: a `SEQUENCE` missing a mandatory `CHOICE` component.
     * Expected: the first declared alternative is chosen and filled with its own placeholder value.
     */
    fun testMissingChoiceComponentChoosesFirstAlternative() {
        val result = applyFirstFix(
            "M DEFINITIONS ::= BEGIN x SEQUENCE { pick CHOICE { a INTEGER, b BOOLEAN } } ::= { } END",
        )
        assertTrue(result.contains("{ pick a: 0 }"))
    }

    /**
     * Use case: missing components whose constraints exclude the usual placeholder.
     * Expected: a value written in the constraint is inserted instead, a permitted usual placeholder stays.
     */
    fun testPlaceholderSatisfiesConstraint() {
        val result = applyFirstFix(
            "M DEFINITIONS ::= BEGIN x SEQUENCE { a INTEGER (5..9), b INTEGER (0..9), c UTF8String (\"on\" | \"off\") } " +
                    "::= { } END",
        )
        assertTrue(result, result.contains("{ a 5, b 0, c \"on\" }"))
    }
}
