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

import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.AsnPluginIcons
import javax.swing.Icon

/**
 * Tests for [AsnBreadcrumbsProvider], driven by the breadcrumbs the platform builds for the caret position.
 */
class AsnBreadcrumbsProviderTest : BasePlatformTestCase() {
    /**
     * Use case: the caret is inside the header of a module.
     * Expected: only the module is shown.
     */
    fun testModule() {
        assertCrumbs("Test DEFINITIONS <caret>::= BEGIN END", "Test")
    }

    /**
     * Use case: the caret is inside the value of a value assignment of a simple type.
     * Expected: module and value assignment.
     */
    fun testValueAssignment() {
        assertCrumbs(module("age INTEGER ::= 4<caret>2"), "Test", "age")
    }

    /**
     * Use case: the caret is inside a component of a component which is itself structured.
     * Expected: every level of the nesting has its own crumb.
     */
    fun testNestedComponents() {
        assertCrumbs(
            module("p SEQUENCE { address SET { zip INTE<caret>GER } } ::= {}"),
            "Test", "p", "address", "zip",
        )
    }

    /**
     * Use case: the caret is inside the named element type of a collection.
     * Expected: the element name is shown below the value assignment.
     */
    fun testNamedElementType() {
        assertCrumbs(module("ports SET OF port INTE<caret>GER ::= {}"), "Test", "ports", "port")
    }

    /**
     * Use case: the caret is inside a component of the unnamed element type of a collection.
     * Expected: the unnamed element type gets no crumb of its own.
     */
    fun testComponentOfUnnamedElementType() {
        assertCrumbs(module("l SEQUENCE OF SEQUENCE { a INTE<caret>GER } ::= {}"), "Test", "l", "a")
    }

    /**
     * Use case: the caret is on an enumeration item and on a named bit.
     * Expected: the item resp. the bit is the last crumb.
     */
    fun testEnumerationItemAndNamedBit() {
        assertCrumbs(module("e ENUMERATED { yes, n<caret>o } ::= yes"), "Test", "e", "no")
        assertCrumbs(module("b BIT STRING { urg<caret>ent(0) } ::= {}"), "Test", "b", "urgent")
    }

    /**
     * Use case: the caret is inside a nested value of a `SEQUENCE` with a chosen `CHOICE` alternative.
     * Expected: the named value and the alternative are crumbs.
     */
    fun testNamedValueAndChoiceValue() {
        assertCrumbs(
            module("p SEQUENCE { phone CHOICE { mobile UTF8String } } ::= { phone mobile: \"1<caret>\" }"),
            "Test", "p", "phone", "mobile",
        )
    }

    /**
     * Use case: the caret is inside the second element of a value list.
     * Expected: the element is shown with its position.
     */
    fun testValueListElement() {
        assertCrumbs(module("l SEQUENCE OF INTEGER ::= { 80, 4<caret>43 }"), "Test", "l", "[1]")
    }

    /**
     * Use case: the caret is inside an element of a value list which names the element type.
     * Expected: the element is shown with its position, not with the name of the element type.
     */
    fun testNamedValueListElement() {
        assertCrumbs(
            module("l SEQUENCE OF port INTEGER ::= { port 80, port 4<caret>43 }"),
            "Test", "l", "[1]",
        )
    }

    /**
     * Use case: the caret is inside a declaration with components of every structured type.
     * Expected: every crumb has the icon the structure view shows for the same node.
     */
    fun testIconsOfDeclarations() {
        assertIcons(
            module("a SEQUENCE { b SET { c CHOICE { d SEQUENCE OF e SET OF INTE<caret>GER } } } ::= {}"),
            AsnPluginIcons.MODULE,
            AsnPluginIcons.SEQUENCE,
            AsnPluginIcons.SET,
            AsnPluginIcons.CHOICE,
            AsnPluginIcons.SEQUENCE_OF,
            AsnPluginIcons.SET_OF,
        )
        assertIcons(module("v INTE<caret>GER ::= 1"), AsnPluginIcons.MODULE, AsnPluginIcons.VALUE)
        assertIcons(
            module("s SEQUENCE { f INTE<caret>GER } ::= {}"),
            AsnPluginIcons.MODULE, AsnPluginIcons.SEQUENCE, AsnPluginIcons.COMPONENT,
        )
    }

    /**
     * Use case: the caret is inside nested values.
     * Expected: the icon of a part of a value follows the type the value belongs to.
     */
    fun testIconsOfValues() {
        assertIcons(
            module("p SEQUENCE { phone CHOICE { mobile UTF8String } } ::= { phone mobile: \"1<caret>\" }"),
            AsnPluginIcons.MODULE, AsnPluginIcons.SEQUENCE, AsnPluginIcons.CHOICE, AsnPluginIcons.COMPONENT,
        )
        assertIcons(
            module("l SEQUENCE OF SET { a INTEGER } ::= { { a <caret>1 } }"),
            AsnPluginIcons.MODULE, AsnPluginIcons.SEQUENCE_OF, AsnPluginIcons.SET, AsnPluginIcons.COMPONENT,
        )
        assertIcons(
            module("l SEQUENCE OF port INTEGER ::= { port <caret>80 }"),
            AsnPluginIcons.MODULE, AsnPluginIcons.SEQUENCE_OF, AsnPluginIcons.COMPONENT,
        )
    }

    /**
     * Use case: the caret is on an enumeration item, which the structure view does not show.
     * Expected: its crumb has no icon.
     */
    fun testNoIconForEnumerationItem() {
        assertIcons(
            module("e ENUMERATED { n<caret>o } ::= no"),
            AsnPluginIcons.MODULE, AsnPluginIcons.VALUE, null,
        )
    }

    /**
     * Use case: the mouse rests on the crumbs of declarations.
     * Expected: the tooltip shows name and type; a module has none.
     */
    fun testTooltips() {
        myFixture.configureByText(
            "test.asn",
            module("p SEQUENCE { list SET OF BIT STR<caret>ING } ::= {}"),
        )
        assertEquals(
            listOf(null, "p : SEQUENCE", "list : SET OF"),
            myFixture.breadcrumbsAtCaret.map { it.tooltip },
        )
    }

    /**
     * Use case: the file is empty, only holds a comment or an opening brace, or ends inside a comment.
     * Expected: there are no crumbs.
     */
    fun testNoCrumbsWithoutElements() {
        assertCrumbs("<caret>")
        assertCrumbs("-- comm<caret>ent")
        assertCrumbs("{<caret>")
        assertCrumbs("/* open<caret>")
    }

    /**
     * Use case: the user is typing, so the text is any prefix of a complete module.
     * Expected: no exception, and every accepted element has a label which is not empty.
     */
    fun testEveryPrefix() {
        val text = module(
            "p SEQUENCE { e ENUMERATED { a(0) }, b BIT STRING { c(1) }, l SET OF n INTEGER, " +
                    "ch CHOICE { x NULL } } ::= { e a, l { n 1, 2 }, ch x: NULL }",
        )
        val provider = AsnBreadcrumbsProvider()
        for (length in 0..text.length) {
            val file = myFixture.configureByText("test.asn", text.substring(0, length))
            PsiTreeUtil.collectElements(file) { true }.forEach { element ->
                provider.getElementTooltip(element)
                provider.getElementIcon(element)
                if (provider.acceptElement(element)) assertTrue(provider.getElementInfo(element).isNotEmpty())
            }
        }
    }

    private fun module(body: String): String = "Test DEFINITIONS ::= BEGIN\n$body\nEND"

    private fun assertCrumbs(text: String, vararg expected: String) {
        myFixture.configureByText("test.asn", text)
        assertEquals(expected.toList(), myFixture.breadcrumbsAtCaret.map { it.text })
    }

    private fun assertIcons(text: String, vararg expected: Icon?) {
        myFixture.configureByText("test.asn", text)
        assertEquals(expected.toList(), myFixture.breadcrumbsAtCaret.map { it.icon })
    }
}
