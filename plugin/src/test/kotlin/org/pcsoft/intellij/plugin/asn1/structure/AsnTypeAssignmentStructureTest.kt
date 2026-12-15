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

import com.intellij.ide.projectView.PresentationData
import com.intellij.ide.structureView.StructureViewTreeElement
import com.intellij.openapi.util.Disposer
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.AsnIcons
import javax.swing.Icon

/**
 * Tests for type assignments (`Name ::= Type`) in the structure view, the breadcrumbs and the sticky lines: they have
 * a node, a crumb and a sticky line of their own, always with the icon of a type assignment, whatever type they
 * assign, also if the type only names another type assignment.
 */
class AsnTypeAssignmentStructureTest : BasePlatformTestCase() {
    private val all = AsnStructureOptions(constraints = true, values = true)

    private fun module(body: String): String = "Test DEFINITIONS ::= BEGIN\n$body\nEND"

    private fun root(body: String): AsnStructureNode =
        AsnStructureNode.root(myFixture.configureByText("t.asn", module(body)))

    private fun render(nodes: List<AsnStructureNode>, options: AsnStructureOptions, depth: Int): List<String> =
        nodes.flatMap { node ->
            val label = node.parts(options).joinToString("") { it.text }
            listOf("  ".repeat(depth) + label) + render(node.children(options), options, depth + 1)
        }

    private fun tree(body: String, options: AsnStructureOptions = AsnStructureOptions()): List<String> {
        val moduleNode = root(body).children(options).single()
        return render(moduleNode.children(options), options, 0)
    }

    private fun assertCrumbs(text: String, vararg expected: String) {
        myFixture.configureByText("test.asn", text)
        assertEquals(expected.toList(), myFixture.breadcrumbsAtCaret.map { it.text })
    }

    private fun assertIcons(text: String, vararg expected: Icon?) {
        myFixture.configureByText("test.asn", text)
        assertEquals(expected.toList(), myFixture.breadcrumbsAtCaret.map { it.icon })
    }

    private fun assertStickyLines(text: String, vararg expected: String) {
        val file = myFixture.configureByText("test.asn", text.trimIndent())
        val document = myFixture.editor.document
        val provider = AsnBreadcrumbsProvider()
        val actual = PsiTreeUtil.collectElements(file) { provider.acceptStickyElement(it) }
            .map { document.getLineNumber(it.textOffset) }
            .distinct()
            .map { document.text.lines()[it].trim() }
        assertEquals(expected.toList(), actual)
    }

    private fun StructureViewTreeElement.childElements() = children.map { it as AsnStructureViewElement }

    private fun StructureViewTreeElement.data() = (this as AsnStructureViewElement).presentation as PresentationData

    /**
     * Use case: a module with value and type assignments mixed.
     * Expected: both kinds are nodes of the module, in the order of the file, a type assignment shows `name : type`.
     */
    fun testTypeAssignmentsAreNodesNextToValueAssignments() {
        assertEquals(
            listOf("Level : INTEGER", "x : Level", "Mark : Level"),
            tree("Level ::= INTEGER\nx Level ::= 1\nMark ::= Level"),
        )
    }

    /**
     * Use case: a type assignment of every kind of type.
     * Expected: the node of a type assignment has the kind `TYPE`, the kind of a value assignment of the same type
     * does not.
     */
    fun testKindOfTypeAssignmentIsAlwaysType() {
        val body = "A ::= INTEGER\nB ::= SEQUENCE { a INTEGER }\nC ::= CHOICE { a INTEGER }\nD ::= SET OF INTEGER\n" +
            "E ::= ENUMERATED { x }\nF ::= B\nv SEQUENCE { a INTEGER } ::= { a 1 }"
        val nodes = root(body).children(all).single().children(all)
        assertEquals(
            List(6) { AsnStructureKind.TYPE } + AsnStructureKind.SEQUENCE,
            nodes.map { it.kind },
        )
    }

    /**
     * Use case: a type assignment of a structure, and one that only names it.
     * Expected: the components are shown below the structure that is written out, nothing is shown below the one that
     * only names it, whose label names the referenced type.
     */
    fun testComponentsOnlyWhereWrittenOut() {
        assertEquals(
            listOf("Person : SEQUENCE", "  name : UTF8String", "  age : INTEGER  OPTIONAL", "Alias : Person"),
            tree("Person ::= SEQUENCE { name UTF8String, age INTEGER OPTIONAL }\nAlias ::= Person"),
        )
    }

    /**
     * Use case: a type assignment that is a list, with the compact option, and one that only names it.
     * Expected: the list is written in one line like the type of a value assignment, the reference shows its name.
     */
    fun testCompactListAndReference() {
        val compact = AsnStructureOptions(compact = true)
        assertEquals(
            listOf("L : SEQUENCE OF INTEGER", "M : L"),
            tree("L ::= SEQUENCE OF INTEGER\nM ::= L", compact),
        )
    }

    /**
     * Use case: the type of a type assignment has a constraint and the constraints are switched on.
     * Expected: the constraint is part of the label.
     */
    fun testConstraintInLabel() {
        assertEquals(listOf("Level : INTEGER (0..9)"), tree("Level ::= INTEGER (0..9)", all))
    }

    /**
     * Use case: a value of a type that names a type assignment, with the values switched on.
     * Expected: no components are shown below it, so the node shows the value itself.
     */
    fun testValueOfReferencedStructure() {
        assertEquals(
            listOf("P : SEQUENCE", "  a : INTEGER", "x : P  = { a 1 }"),
            tree("P ::= SEQUENCE { a INTEGER }\nx P ::= { a 1 }", all),
        )
    }

    /**
     * Use case: incomplete type assignments while typing.
     * Expected: no exception, the nodes show what is typed.
     */
    fun testIncompleteTypeAssignments() {
        for (body in listOf("A ::=", "A ::= SEQUENCE {", "A ::= B\nB ::= A", "A ::= [", "A ::= SEQUENCE OF", "A ::= A")) {
            val text = module(body)
            for (length in 0..text.length) {
                val file = myFixture.configureByText("t.asn", text.substring(0, length))
                val moduleNodes = AsnStructureNode.root(file).children(all)
                moduleNodes.forEach { render(it.children(all), all, 0) }
            }
        }
    }

    /**
     * Use case: the structure view asks for the icon of a type assignment of every kind, next to a value assignment.
     * Expected: every type assignment has the type icon, the value assignment keeps the one of its type.
     */
    fun testStructureViewIcons() {
        val file = myFixture.configureByText(
            "t.asn",
            module("A ::= INTEGER\nB ::= SEQUENCE { a INTEGER }\nC ::= A\nv SEQUENCE { a INTEGER } ::= { a 1 }"),
        )
        val model = AsnStructureViewModel(file, myFixture.editor).also { Disposer.register(testRootDisposable, it) }
        val moduleNode = model.root.childElements().single()
        assertEquals(
            listOf(AsnIcons.TYPE, AsnIcons.TYPE, AsnIcons.TYPE, AsnIcons.SEQUENCE),
            moduleNode.childElements().map { it.data().getIcon(false) },
        )
    }

    /**
     * Use case: the caret is inside a type assignment of a simple type and of a structure.
     * Expected: the module and the type assignment are crumbs, the components below it as well.
     */
    fun testBreadcrumbs() {
        assertCrumbs(module("Level ::= INTE<caret>GER"), "Test", "Level")
        assertCrumbs(module("P ::= SEQUENCE { address SET { zip INTE<caret>GER } }"), "Test", "P", "address", "zip")
    }

    /**
     * Use case: the caret is inside a type assignment of a structure, a simple type and a reference.
     * Expected: the crumb of the type assignment has the type icon, whatever type it assigns; the components keep
     * theirs.
     */
    fun testBreadcrumbIcons() {
        assertIcons(module("A ::= INTE<caret>GER"), AsnIcons.MODULE, AsnIcons.TYPE)
        assertIcons(module("A ::= SEQUENCE { b INTE<caret>GER }"), AsnIcons.MODULE, AsnIcons.TYPE, AsnIcons.COMPONENT)
        assertIcons(module("B ::= INTEGER\nA ::= B<caret>"), AsnIcons.MODULE, AsnIcons.TYPE)
    }

    /**
     * Use case: the tooltip of the crumb of a type assignment.
     * Expected: it shows the written type, for a reference the name of the referenced type assignment.
     */
    fun testBreadcrumbTooltip() {
        myFixture.configureByText("test.asn", module("B ::= SEQUENCE { a INTEGER }\nA ::= B<caret>"))
        val crumb = myFixture.breadcrumbsAtCaret.last()
        assertEquals("A : B", crumb.tooltip)
    }

    /**
     * Use case: type assignments of a structure, a list of structures, a simple type and a reference to a structure.
     * Expected: the structures, the list of structures and the reference to a structure are sticky lines, the simple
     * type assignment is not; the icon is nevertheless always the one of a type assignment.
     */
    fun testStickyLines() {
        assertStickyLines(
            """
            Test DEFINITIONS ::= BEGIN
              P ::= SEQUENCE {
                name UTF8String
              }
              L ::= SEQUENCE OF SET {
                a INTEGER
              }
              S ::= INTEGER
              R ::= P
            END
            """,
            "Test DEFINITIONS ::= BEGIN", "P ::= SEQUENCE {", "L ::= SEQUENCE OF SET {", "R ::= P",
        )
    }
}
