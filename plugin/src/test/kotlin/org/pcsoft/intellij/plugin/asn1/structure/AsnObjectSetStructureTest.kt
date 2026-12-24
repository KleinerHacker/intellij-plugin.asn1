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
 * Tests for information object sets in the structure view and in the breadcrumbs: a set assignment is a node of its own
 * kind with its own icon, labelled `Name : Class`, its elements are its children, and incomplete sets never break the
 * tree. A set is a crumb, but no sticky line.
 */
class AsnObjectSetStructureTest : BasePlatformTestCase() {
    private val declarations = "OP ::= CLASS { &code INTEGER }\na OP ::= { &code 1 }\nb OP ::= { &code 2 }\n"

    private fun nodes(text: String): List<AsnStructureNode> =
        AsnStructureNode.root(myFixture.configureByText("t.asn", "Test DEFINITIONS ::= BEGIN\n$text\nEND"))
            .children(AsnStructureOptions()).single().children(AsnStructureOptions())

    private fun label(node: AsnStructureNode) = node.parts(AsnStructureOptions()).joinToString("") { it.text }

    /**
     * Use case: a class, two objects and a set that contains one object and another set.
     * Expected: the sets are nodes of kind `OBJECT_SET` with the label `Name : OP` and the set icon; the children of a set
     * are its elements, an object with the kind of an object, a set with the kind of a set.
     */
    fun testSetNodesAndElements() {
        val result = nodes("${declarations}A OP ::= { a }\nB OP ::= { A | b }")
        val sets = result.filter { it.kind == AsnStructureKind.OBJECT_SET }
        val children = sets.last().children(AsnStructureOptions())

        assertEquals(listOf("A : OP", "B : OP"), sets.map(::label))
        assertSame(AsnIcons.OBJECT_SET, AsnStructureKind.OBJECT_SET.icon)
        assertEquals(listOf("A", "b"), children.map { it.name })
        assertEquals(listOf(AsnStructureKind.OBJECT_SET, AsnStructureKind.OBJECT), children.map { it.kind })
    }

    /**
     * Use case: a set whose class or body is incomplete.
     * Expected: no exception, the node is still shown.
     */
    fun testIncompleteSet() {
        val result = nodes("${declarations}A OP ::= {")

        assertTrue(result.any { it.kind == AsnStructureKind.OBJECT_SET })
    }

    /**
     * Use case: the breadcrumbs and the sticky lines for a set.
     * Expected: the set is a crumb with its name and its icon, but it is not shown as a sticky line.
     */
    fun testBreadcrumbAndSticky() {
        myFixture.configureByText("t.asn", "Test DEFINITIONS ::= BEGIN\n${declarations}A OP ::= { <caret>a }\nEND")
        val provider = AsnBreadcrumbsProvider()
        val set = generateSequence(myFixture.file.findElementAt(myFixture.caretOffset)) { it.parent }
            .first { provider.acceptElement(it) && provider.getElementInfo(it) == "A" }

        assertSame(AsnIcons.OBJECT_SET, provider.getElementIcon(set))
        assertFalse(provider.acceptStickyElement(set))
    }
}
