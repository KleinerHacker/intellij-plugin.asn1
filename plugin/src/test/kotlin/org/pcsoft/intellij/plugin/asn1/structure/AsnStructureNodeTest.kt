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
 * Tests for [AsnStructureNode]: which nodes exist and what their labels say.
 */
class AsnStructureNodeTest : BasePlatformTestCase() {
    private val withValues = AsnStructureOptions(values = true)
    private val compact = AsnStructureOptions(compact = true)

    private fun root(text: String): AsnStructureNode = AsnStructureNode.root(myFixture.configureByText("t.asn", text))

    private fun module(body: String): String = "M DEFINITIONS ::= BEGIN\n$body\nEND"

    private fun render(nodes: List<AsnStructureNode>, options: AsnStructureOptions, depth: Int): List<String> =
        nodes.flatMap { node ->
            val label = node.parts(options).joinToString("") { it.text }
            listOf("  ".repeat(depth) + label) + render(node.children(options), options, depth + 1)
        }

    /** Renders the tree below the only module of [body]. */
    private fun assertTree(body: String, options: AsnStructureOptions, vararg expected: String) {
        val moduleNode = root(module(body)).children(options).single()
        assertEquals(expected.joinToString("\n"), render(moduleNode.children(options), options, 0).joinToString("\n"))
    }

    /**
     * Use case: a file with two modules.
     * Expected: both modules are top level nodes, each with its own value assignments.
     */
    fun testModulesAreTopLevelNodes() {
        val text = "A DEFINITIONS ::= BEGIN x INTEGER ::= 1 END\nB DEFINITIONS ::= BEGIN y BOOLEAN ::= TRUE END"
        val options = AsnStructureOptions()
        assertEquals(
            listOf("A", "  x : INTEGER", "B", "  y : BOOLEAN"),
            render(root(text).children(options), options, 0),
        )
    }

    /**
     * Use case: a value assignment of a simple type, with the values switched off and on.
     * Expected: the type is always shown, the value only if asked for.
     */
    fun testSimpleValueAssignment() {
        assertTree("age INTEGER ::= 42", AsnStructureOptions(), "age : INTEGER")
        assertTree("age INTEGER ::= 42", withValues, "age : INTEGER  = 42")
    }

    /**
     * Use case: a `SEQUENCE` with a mandatory, an optional and a defaulted component, only one of them assigned.
     * Expected: all declared components are listed, with attributes unless switched off, and the assigned value.
     */
    fun testSequenceComponents() {
        val body = "p SEQUENCE { name UTF8String, age INTEGER OPTIONAL, nick UTF8String DEFAULT \"x\" } " +
                "::= { name \"Max\" }"
        assertTree(
            body, AsnStructureOptions(),
            "p : SEQUENCE", "  name : UTF8String", "  age : INTEGER  OPTIONAL", "  nick : UTF8String  DEFAULT \"x\"",
        )
        assertTree(
            body, AsnStructureOptions(attributes = false, values = true),
            "p : SEQUENCE", "  name : UTF8String  = \"Max\"", "  age : INTEGER", "  nick : UTF8String",
        )
    }

    /**
     * Use case: a `CHOICE` value choosing the second alternative.
     * Expected: only the chosen alternative shows a value.
     */
    fun testChoiceShowsTheChosenValue() {
        assertTree(
            "c CHOICE { tel UTF8String, code INTEGER } ::= code: 5", withValues,
            "c : CHOICE", "  tel : UTF8String", "  code : INTEGER  = 5",
        )
    }

    /**
     * Use case: a `SEQUENCE` nested in a `SET`.
     * Expected: the nested components are nodes of their own with their values.
     */
    fun testNestedStructures() {
        assertTree(
            "s SET { inner SEQUENCE { a INTEGER, b BOOLEAN } } ::= { inner { a 1, b TRUE } }", withValues,
            "s : SET", "  inner : SEQUENCE", "    a : INTEGER  = 1", "    b : BOOLEAN  = TRUE",
        )
    }

    /**
     * Use case: a list with a named element type and two values.
     * Expected: the element type is the first child; the elements appear only with values switched on.
     */
    fun testListElements() {
        val body = "ports SEQUENCE OF port INTEGER ::= { port 80, port 443 }"
        assertTree(body, AsnStructureOptions(), "ports : SEQUENCE OF", "  port : INTEGER")
        assertTree(
            body, withValues,
            "ports : SEQUENCE OF", "  port : INTEGER", "  [0] : INTEGER  = 80", "  [1] : INTEGER  = 443",
        )
    }

    /**
     * Use case: a list of lists.
     * Expected: the element types nest, the elements nest, and an element repeats no element type.
     */
    fun testNestedLists() {
        val body = "m SEQUENCE OF SET OF INTEGER ::= { { 1, 2 }, { 3 } }"
        assertTree(body, AsnStructureOptions(), "m : SEQUENCE OF", "  SET OF", "    INTEGER")
        assertTree(
            body, withValues,
            "m : SEQUENCE OF", "  SET OF", "    INTEGER",
            "  [0] : SET OF", "    [0] : INTEGER  = 1", "    [1] : INTEGER  = 2",
            "  [1] : SET OF", "    [0] : INTEGER  = 3",
        )
    }

    /**
     * Use case: constraints on a list and on its element type, switched off and on.
     * Expected: every constraint stands at the node of its level.
     */
    fun testConstraints() {
        val body = "ports SEQUENCE SIZE(1..3) OF port INTEGER (1..65535) ::= { port 80 }"
        assertTree(body, AsnStructureOptions(), "ports : SEQUENCE OF", "  port : INTEGER")
        assertTree(
            body, AsnStructureOptions(constraints = true),
            "ports : SEQUENCE OF SIZE(1..3)", "  port : INTEGER (1..65535)",
        )
    }

    /**
     * Use case: compact nested lists with constraints on every level, as an optional component.
     * Expected: one line in ASN.1 notation with the optionality at the end, without element type nodes.
     */
    fun testCompactNestedList() {
        val body = "s SEQUENCE { matrix SEQUENCE SIZE(1..3) OF row SET SIZE(1..5) OF INTEGER (0..9) OPTIONAL } ::= { }"
        assertTree(
            body, AsnStructureOptions(constraints = true, compact = true),
            "s : SEQUENCE",
            "  matrix : SEQUENCE SIZE(1..3) OF row SET SIZE(1..5) OF INTEGER (0..9)  OPTIONAL",
        )
        assertTree(body, compact, "s : SEQUENCE", "  matrix : SEQUENCE OF row SET OF INTEGER  OPTIONAL")
    }

    /**
     * Use case: compact list of a structured element type.
     * Expected: the components hang directly below the list, the elements stay nested.
     */
    fun testCompactListOfStructure() {
        val body = "l SEQUENCE OF SEQUENCE { a INTEGER } ::= { { a 1 } }"
        assertTree(body, compact, "l : SEQUENCE OF SEQUENCE", "  a : INTEGER")
        assertTree(
            body, AsnStructureOptions(values = true, compact = true),
            "l : SEQUENCE OF SEQUENCE", "  a : INTEGER", "  [0] : SEQUENCE", "    a : INTEGER  = 1",
        )
        assertTree(
            body, withValues,
            "l : SEQUENCE OF", "  SEQUENCE", "    a : INTEGER", "  [0] : SEQUENCE", "    a : INTEGER  = 1",
        )
    }

    /**
     * Use case: structured types whose value cannot be broken down: a value reference and an empty list.
     * Expected: the node itself shows the value.
     */
    fun testValueWithoutChildNodes() {
        assertTree("p SEQUENCE { a INTEGER } ::= other", withValues, "p : SEQUENCE  = other", "  a : INTEGER")
        assertTree("l SEQUENCE OF INTEGER ::= { }", withValues, "l : SEQUENCE OF  = { }", "  INTEGER")
    }

    /**
     * Use case: a very long value spread over lines with a comment.
     * Expected: one line without the comment, cut off with an ellipsis.
     */
    fun testLongTextsAreCutOff() {
        assertTree(
            "t UTF8String ::= -- c\n \"${"a".repeat(50)}\"", withValues,
            "t : UTF8String  = \"${"a".repeat(39)}…",
        )
    }

    /**
     * Use case: the icons and the alphabetical sorting need to know what a node is.
     * Expected: the kind follows the type; an element type sorts first, elements sort by their index.
     */
    fun testKindsAndSortKeys() {
        val moduleNode = root(
            module(
                "a INTEGER ::= 1 b SEQUENCE { c SET { d INTEGER } } ::= { } e CHOICE { f INTEGER } ::= f: 1 " +
                        "g SET OF INTEGER ::= { 1, 2 }"
            )
        ).children(withValues).single()
        assertEquals(AsnStructureKind.MODULE, moduleNode.kind)
        val (a, b, e, g) = moduleNode.children(withValues)
        assertEquals(
            listOf(
                AsnStructureKind.VALUE, AsnStructureKind.SEQUENCE, AsnStructureKind.CHOICE, AsnStructureKind.SET_OF,
            ),
            listOf(a, b, e, g).map { it.kind },
        )
        assertEquals(AsnStructureKind.SET, b.children(withValues).single().kind)
        assertEquals(AsnStructureKind.COMPONENT, e.children(withValues).single().kind)
        assertEquals(listOf("", "[0000000000", "[0000000001"), g.children(withValues).map { it.sortKey })
        assertEquals("a", a.sortKey)
    }
}
