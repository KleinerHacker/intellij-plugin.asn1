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

package org.pcsoft.intellij.plugin.asn1.language.parser

import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.testFramework.fixtures.BasePlatformTestCase

/**
 * Tests for [AsnNameHighlightingAnnotator]: colors of fields, constants and references.
 */
class AsnNameHighlightingAnnotatorTest : BasePlatformTestCase() {
    private val names = setOf(
        AsnSyntaxHighlighter.VALUE_NAME,
        AsnSyntaxHighlighter.FIELD_NAME,
        AsnSyntaxHighlighter.CONSTANT_NAME,
    )

    /**
     * The name colors of the module with [body], in text order, as pairs of the colored text and its key.
     */
    private fun colored(body: String): List<Pair<String, TextAttributesKey>> {
        myFixture.configureByText("test.asn", "M DEFINITIONS ::= BEGIN\n$body\nEND")
        return myFixture.doHighlighting()
            .filter { it.forcedTextAttributesKey in names }
            .sortedBy { it.startOffset }
            .map { myFixture.file.text.substring(it.startOffset, it.endOffset) to it.forcedTextAttributesKey }
    }

    private fun value(name: String) = name to AsnSyntaxHighlighter.VALUE_NAME

    private fun field(name: String) = name to AsnSyntaxHighlighter.FIELD_NAME

    private fun constant(name: String) = name to AsnSyntaxHighlighter.CONSTANT_NAME

    /**
     * Use case: a `SEQUENCE` and a `SET` type with a value naming their components.
     * Expected: the component names and the names in the value are colored as fields.
     */
    fun testSequenceAndSetFieldsAndReferences() {
        assertEquals(
            listOf(value("a"), field("x"), field("x"), value("b"), field("y"), field("y")),
            colored("a SEQUENCE { x INTEGER } ::= { x 1 }\nb SET { y BOOLEAN } ::= { y TRUE }"),
        )
    }

    /**
     * Use case: a `CHOICE` type with a value choosing an alternative.
     * Expected: the alternative names and the chosen name are colored as fields.
     */
    fun testChoiceAlternativesAndReference() {
        assertEquals(
            listOf(value("c"), field("p"), field("q"), field("q")),
            colored("c CHOICE { p INTEGER, q BOOLEAN } ::= q: TRUE"),
        )
    }

    /**
     * Use case: a `SEQUENCE OF` type with a named element and a value naming its elements.
     * Expected: the element name and its references are colored as fields.
     */
    fun testNamedElementOfCollection() {
        assertEquals(
            listOf(value("l"), field("port"), field("port"), field("port")),
            colored("l SEQUENCE OF port INTEGER ::= { port 80, port 443 }"),
        )
    }

    /**
     * Use case: an `ENUMERATED` type with a value and a component `DEFAULT` naming an item.
     * Expected: the items and their references are colored as constants.
     */
    fun testEnumerationItemsAndReferences() {
        assertEquals(
            listOf(value("e"), constant("yes"), constant("no"), constant("no")),
            colored("e ENUMERATED { yes, no } ::= no"),
        )
        assertEquals(
            listOf(value("s"), field("f"), constant("on"), constant("on")),
            colored("s SEQUENCE { f ENUMERATED { on } DEFAULT on } ::= { }"),
        )
    }

    /**
     * Use case: a `BIT STRING` with named bits and a value listing them.
     * Expected: the named bits and their references are colored as constants.
     */
    fun testNamedBitsAndReferences() {
        assertEquals(
            listOf(value("b"), constant("urgent"), constant("active"), constant("active")),
            colored("b BIT STRING { urgent(0), active(1) } ::= { active }"),
        )
    }

    /**
     * Use case: value assignments referenced as bit position, as `DEFAULT` value and as arc number.
     * Expected: every reference is colored like the name of the value assignment.
     */
    fun testValueAssignmentReferences() {
        assertEquals(
            listOf(
                value("n"),
                value("b"), constant("u"), value("n"),
                value("s"), field("f"), value("n"),
                value("o"), value("n"),
            ),
            colored(
                "n INTEGER ::= 1\n" +
                    "b BIT STRING { u(n) } ::= '1'B\n" +
                    "s SEQUENCE { f INTEGER DEFAULT n } ::= { }\n" +
                    "o OBJECT IDENTIFIER ::= { iso member(n) }",
            ),
        )
    }

    /**
     * Use case: references that cannot be resolved.
     * Expected: they get none of the name colors.
     */
    fun testUnresolvedReferencesStayUncolored() {
        assertEquals(
            listOf(value("e"), constant("yes")),
            colored("e ENUMERATED { yes } ::= maybe"),
        )
        assertEquals(
            listOf(value("s"), field("x")),
            colored("s SEQUENCE { x INTEGER } ::= { y 1 }"),
        )
    }

    /**
     * Use case: the user is still typing a structured type and its value.
     * Expected: no exception, whatever is already declared is colored.
     */
    fun testIncompleteInput() {
        val text = "s SEQUENCE { f ENUMERATED { on, off } DEFAULT on } ::= { f off }"
        for (length in 0..text.length) {
            colored(text.substring(0, length))
        }
        assertEquals(listOf(value("s"), field("f")), colored("s SEQUENCE { f INTEGER } ::= {"))
    }
}
