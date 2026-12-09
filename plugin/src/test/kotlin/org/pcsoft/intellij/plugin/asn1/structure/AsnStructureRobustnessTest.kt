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

import com.intellij.psi.PsiFileFactory
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType

/**
 * Error tolerance of the structure view: whatever text is in the editor, building the tree never fails.
 */
class AsnStructureRobustnessTest : BasePlatformTestCase() {
    private val allOptions: List<AsnStructureOptions> = (0 until 16).map {
        AsnStructureOptions(it and 1 != 0, it and 2 != 0, it and 4 != 0, it and 8 != 0)
    }

    private fun assertBuildsTree(text: String) {
        val file = PsiFileFactory.getInstance(project).createFileFromText("t.asn", AsnFileType, text)
        val problems = AsnStructureProblems(file)
        for (options in allOptions) {
            fun walk(node: AsnStructureNode) {
                node.parts(options)
                node.sortKey
                node.kind
                problems.severityOf(node.ranges())
                node.children(options).forEach(::walk)
            }
            walk(AsnStructureNode.root(file))
        }
    }

    /**
     * Use case: the user types a module with every kind of node character by character.
     * Expected: every prefix yields a tree without exception.
     */
    fun testEveryPrefix() {
        val text = "M DEFINITIONS ::= BEGIN p SEQUENCE { a INTEGER (0..9) OPTIONAL, c CHOICE { d NULL }, " +
                "l SEQUENCE SIZE(1..2) OF row SET OF SEQUENCE { e BOOLEAN DEFAULT TRUE } } " +
                "::= { a 1, c d: NULL, l { row { { e FALSE } } } } END"
        for (length in 0..text.length) {
            assertBuildsTree(text.substring(0, length))
        }
    }

    /**
     * Use case: unusual files: empty, only a comment, only braces, text ending inside a comment.
     * Expected: no exception.
     */
    fun testUnusualFiles() {
        listOf("", " ", "-- only a comment", "/* open", "{", "M {", "BEGIN END", "::=", "M DEFINITIONS ::= BEGIN {")
            .forEach(::assertBuildsTree)
    }
}
