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

package org.pcsoft.intellij.plugin.asn1.language.feature.completion

import com.intellij.testFramework.fixtures.BasePlatformTestCase

/**
 * Tests for the completion of information object sets: the classes behind the name of a set, and in its body the objects
 * and sets of the class of the set, the operators behind an element and the extension marker.
 */
class AsnObjectSetCompletionTest : BasePlatformTestCase() {
    private val head = "OP ::= CLASS { &code INTEGER } WITH SYNTAX { CODE &code } OTHER ::= CLASS { &id INTEGER } " +
        "one OP ::= { CODE 1 } two OP ::= { CODE 2 } foreign OTHER ::= { &id 5 } A OP ::= { one }"

    private fun complete(body: String): List<String> {
        myFixture.configureByText("test.asn", "M DEFINITIONS ::= BEGIN $head $body END")
        myFixture.completeBasic()
        return myFixture.lookupElementStrings ?: emptyList()
    }

    /**
     * Use case: completion behind the uppercase name of an assignment.
     * Expected: the classes of the module are offered.
     */
    fun testClassBehindName() {
        assertContainsElements(complete("S <caret>"), "OP", "OTHER")
    }

    /**
     * Use case: completion in the empty body of a set.
     * Expected: the objects and the sets of the class of the set are offered, together with `ALL EXCEPT` and the extension
     * marker; an object of another class and the set itself are not.
     */
    fun testElementsAtTheStart() {
        val items = complete("S OP ::= { <caret> }")

        assertContainsElements(items, "one", "two", "A", "ALL EXCEPT", "...")
        assertDoesntContain(items, "foreign", "S")
    }

    /**
     * Use case: completion behind an operator.
     * Expected: the objects and the sets are offered again, `ALL EXCEPT` and the marker are not.
     */
    fun testElementsBehindOperator() {
        val items = complete("S OP ::= { one | <caret> }")

        assertContainsElements(items, "one", "two", "A")
        assertDoesntContain(items, "ALL EXCEPT", "...")
    }

    /**
     * Use case: completion behind an element.
     * Expected: the operators and the extension marker with its comma are offered, no element.
     */
    fun testOperatorsBehindElement() {
        val items = complete("S OP ::= { one <caret> }")

        assertContainsElements(items, "|", "UNION", "^", "INTERSECTION", "EXCEPT", ", ...")
        assertDoesntContain(items, "two", "A")
    }

    /**
     * Use case: completion behind an element in a set that has the extension marker already.
     * Expected: the operators are offered, the marker is not offered a second time.
     */
    fun testExtensionMarkerIsOfferedOnce() {
        assertDoesntContain(complete("S OP ::= { one <caret>, ... }"), ", ...")
    }
}
