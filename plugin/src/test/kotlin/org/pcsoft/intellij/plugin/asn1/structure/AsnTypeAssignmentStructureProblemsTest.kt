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
 * Tests for the problem markers of the structure view on type assignments: a cycle is marked as error, an unused
 * type assignment is not, and incomplete type assignments never make the structure fail.
 */
class AsnTypeAssignmentStructureProblemsTest : BasePlatformTestCase() {
    private val options = AsnStructureOptions(values = true)

    private fun severities(body: String): Map<String, AsnStructureSeverity?> {
        val file = myFixture.configureByText("t.asn", "M DEFINITIONS ::= BEGIN\n$body\nEND")
        myFixture.doHighlighting()
        val problems = AsnStructureProblems(file)
        val result = linkedMapOf<String, AsnStructureSeverity?>()
        fun walk(node: AsnStructureNode, path: String) {
            node.children(options).forEach {
                val childPath = "$path/${it.name ?: "?"}"
                result[childPath] = problems.severityOf(it.ranges())
                walk(it, childPath)
            }
        }
        walk(AsnStructureNode.root(file), "")
        return result
    }

    /**
     * Use case: two type assignments name each other.
     * Expected: both and the module are marked as error.
     */
    fun testCycleIsMarked() {
        val result = severities("A ::= B\nB ::= A")
        assertEquals(AsnStructureSeverity.ERROR, result["/M/A"])
        assertEquals(AsnStructureSeverity.ERROR, result["/M/B"])
        assertEquals(AsnStructureSeverity.ERROR, result["/M"])
    }

    /**
     * Use case: a type assignment that nothing refers to, next to a used one.
     * Expected: neither is marked as error (an unused declaration is only a hint).
     */
    fun testUnusedIsNoError() {
        val result = severities("Used ::= INTEGER\nUnused ::= INTEGER\nx Used ::= 1")
        assertNull(result["/M/Used"])
        assertNull(result["/M/Unused"])
        assertNull(result["/M"])
    }

    /**
     * Use case: a value that does not fit the type it names, through a type assignment.
     * Expected: the value assignment is marked as error, the type assignment is not.
     */
    fun testValueMismatchMarksValueAssignment() {
        val result = severities("Level ::= INTEGER\nx Level ::= \"text\"")
        assertEquals(AsnStructureSeverity.ERROR, result["/M/x"])
        assertNull(result["/M/Level"])
    }

    /**
     * Use case: the structure of every prefix of a module with type assignments is built.
     * Expected: no exception for any of them.
     */
    fun testIncompleteTypeAssignments() {
        val text = "M DEFINITIONS ::= BEGIN A ::= SEQUENCE { a B, b SEQUENCE OF A } B ::= A x B ::= { a 1 } END"
        for (length in 0..text.length) {
            val file = myFixture.configureByText("t.asn", text.substring(0, length))
            myFixture.doHighlighting()
            val problems = AsnStructureProblems(file)
            // A recursive type has an endless tree, the structure view only builds the levels that are opened.
            fun walk(node: AsnStructureNode, depth: Int) {
                if (depth > 6) return
                node.children(options).forEach {
                    problems.severityOf(it.ranges())
                    walk(it, depth + 1)
                }
            }
            walk(AsnStructureNode.root(file), 0)
        }
    }
}
