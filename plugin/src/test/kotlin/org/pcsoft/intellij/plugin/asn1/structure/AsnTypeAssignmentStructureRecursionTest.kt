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

/**
 * Tests that the structure view shows a structure only where it is written out: the tree of a recursive type is
 * finite, because the type that is merely named is not expanded.
 */
class AsnTypeAssignmentStructureRecursionTest : BasePlatformTestCase() {
    private val all = AsnStructureOptions(constraints = true, values = true)

    private fun count(node: AsnStructureNode): Int = 1 + node.children(all).sumOf(::count)

    private fun nodesOf(body: String): Int {
        val file = myFixture.configureByText("t.asn", "M DEFINITIONS ::= BEGIN\n$body\nEND")
        return count(AsnStructureNode.root(file))
    }

    /**
     * Use case: a type that contains itself, as list element, as component and in a ring of two types.
     * Expected: the whole tree is built and finite, no matter how deep it is walked.
     */
    fun testRecursiveTypesHaveFiniteTrees() {
        for (body in listOf(
            "Tree ::= SEQUENCE { value INTEGER, children SEQUENCE OF Tree }",
            "Node ::= SEQUENCE { next Node OPTIONAL }",
            "A ::= SEQUENCE { b B } B ::= SEQUENCE { a A }",
            "x SEQUENCE OF x2 ::= { }",
        )) {
            assertTrue(body, nodesOf(body) < 30)
        }
    }

    /**
     * Use case: a component, a list element and a value assignment whose type is only the name of a structure.
     * Expected: nothing is shown below them, the components appear once, below the type assignment that declares them.
     */
    fun testNamedStructuresAreNotExpanded() {
        val file = myFixture.configureByText(
            "t.asn",
            "M DEFINITIONS ::= BEGIN\nP ::= SEQUENCE { a INTEGER }\nQ ::= SEQUENCE { p P, l SEQUENCE OF P }\nx P ::= { a 1 }\nEND",
        )
        val module = AsnStructureNode.root(file).children(all).single()
        val labels = module.children(all).flatMap { node ->
            listOf(node.parts(all).joinToString("") { it.text }) +
                node.children(all).flatMap { child ->
                    listOf("  " + child.parts(all).joinToString("") { it.text }) +
                        child.children(all).map { "    " + it.parts(all).joinToString("") { part -> part.text } }
                }
        }
        assertEquals(
            listOf(
                "P : SEQUENCE", "  a : INTEGER",
                "Q : SEQUENCE", "  p : P", "  l : SEQUENCE OF", "    P",
                "x : P  = { a 1 }",
            ),
            labels,
        )
    }
}
