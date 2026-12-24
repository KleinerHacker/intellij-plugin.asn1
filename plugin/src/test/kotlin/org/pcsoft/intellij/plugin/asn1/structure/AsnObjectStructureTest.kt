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

package org.pcsoft.intellij.plugin.asn1.structure

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.AsnIcons

/**
 * Tests for information objects in the structure view: an object assignment is a node of its own kind with its own
 * icon, labelled `name : Class`, and incomplete objects never break the tree.
 */
class AsnObjectStructureTest : BasePlatformTestCase() {
    private fun nodes(text: String): List<AsnStructureNode> =
        AsnStructureNode.root(myFixture.configureByText("t.asn", "Test DEFINITIONS ::= BEGIN\n$text\nEND"))
            .children(AsnStructureOptions()).single().children(AsnStructureOptions())

    /**
     * Use case: a class and two objects of it, one in raw and one in `WITH SYNTAX` notation.
     * Expected: the objects are nodes of kind `OBJECT` with the label `name : OP` and the object icon.
     */
    fun testObjectNodes() {
        val result = nodes("OP ::= CLASS { &code INTEGER }\na OP ::= { &code 1 }\nb OP ::= { }")
        val objects = result.filter { it.kind == AsnStructureKind.OBJECT }
        assertEquals(listOf("a : OP", "b : OP"), objects.map { it.parts(AsnStructureOptions()).joinToString("") { p -> p.text } })
        assertSame(AsnIcons.OBJECT, AsnStructureKind.OBJECT.icon)
    }

    /**
     * Use case: an object whose class or body is incomplete.
     * Expected: no exception, the node is still shown.
     */
    fun testIncompleteObject() {
        val result = nodes("OP ::= CLASS { &code INTEGER }\na OP ::= {")
        assertTrue(result.any { it.kind == AsnStructureKind.OBJECT })
    }
}
