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
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.ui.SimpleTextAttributes
import org.pcsoft.intellij.plugin.asn1.AsnIcons
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnClassSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Tests for information object classes in the structure view, the breadcrumbs and the sticky lines: the class has a
 * node with the fields as children, the phrase of the `WITH SYNTAX` list is the gray tail text of its field, the
 * list itself has no node, and with the caret inside of it the field it belongs to is the current element and the last
 * crumb. A class is a sticky line, its fields are not.
 */
class AsnClassStructureTest : BasePlatformTestCase() {
    private val all = AsnStructureOptions(constraints = true, values = true)

    private val body = "OP ::= CLASS { &code INTEGER UNIQUE, &name UTF8String OPTIONAL, &Arg } " +
        "WITH SYNTAX { CODE &code [NAME &name] ARG &Arg }"

    private fun module(text: String): String = "Test DEFINITIONS ::= BEGIN\n$text\nEND"

    private fun nodes(text: String, options: AsnStructureOptions = AsnStructureOptions()): List<AsnStructureNode> =
        AsnStructureNode.root(myFixture.configureByText("t.asn", module(text))).children(options).single().children(options)

    private fun render(nodes: List<AsnStructureNode>, options: AsnStructureOptions, depth: Int): List<String> =
        nodes.flatMap { node ->
            listOf("  ".repeat(depth) + node.parts(options).joinToString("") { it.text }) + render(node.children(options), options, depth + 1)
        }

    private fun tree(text: String, options: AsnStructureOptions = AsnStructureOptions()): List<String> =
        render(nodes(text, options), options, 0)

    private fun assertCrumbs(text: String, vararg expected: String) {
        myFixture.configureByText("test.asn", text)
        assertEquals(expected.toList(), myFixture.breadcrumbsAtCaret.map { it.text })
    }

    private fun StructureViewTreeElement.childElements() = children.map { it as AsnStructureViewElement }

    private fun StructureViewTreeElement.data() = (this as AsnStructureViewElement).presentation as PresentationData

    /**
     * Use case: a class with value fields, a type field, `UNIQUE`, `OPTIONAL` and a `WITH SYNTAX` list.
     * Expected: the class is a node with its fields as children, in the order of the file; every field shows its name with
     * the ampersand, type, attributes and the phrase of the syntax list; the list itself is no node.
     */
    fun testClassWithFields() {
        assertEquals(
            listOf(
                "OP",
                "  &code : INTEGER  UNIQUE  CODE &code",
                "  &name : UTF8String  OPTIONAL  [NAME &name]",
                "  &Arg  ARG &Arg",
            ),
            tree(body),
        )
    }

    /**
     * Use case: the switch for `OPTIONAL`/`DEFAULT` is off.
     * Expected: `UNIQUE` and `OPTIONAL` are gone, the phrase of the syntax stays.
     */
    fun testAttributesCanBeSwitchedOff() {
        assertEquals(
            listOf("OP", "  &code : INTEGER  CODE &code", "  &name : UTF8String  [NAME &name]", "  &Arg  ARG &Arg"),
            tree(body, AsnStructureOptions(attributes = false)),
        )
    }

    /**
     * Use case: a class without `WITH SYNTAX`, a field that the syntax does not mention, a `DEFAULT` field.
     * Expected: no tail text without a phrase; `DEFAULT` is an attribute.
     */
    fun testFieldWithoutSyntaxPhrase() {
        assertEquals(
            listOf("OP", "  &a : INTEGER  DEFAULT 3", "  &Arg"),
            tree("OP ::= CLASS { &a INTEGER DEFAULT 3, &Arg }"),
        )
        assertEquals(
            listOf("OP", "  &a : INTEGER  A &a", "  &b : INTEGER"),
            tree("OP ::= CLASS { &a INTEGER, &b INTEGER } WITH SYNTAX { A &a }"),
        )
    }

    /**
     * Use case: the kinds of the nodes: the class, a value field and a type field.
     * Expected: `CLASS`, `COMPONENT` and `TYPE_FIELD`; the class and the type field have icons of their own.
     */
    fun testKindsAndIcons() {
        val clazz = nodes(body).single()
        assertEquals(AsnStructureKind.CLASS, clazz.kind)
        assertEquals(
            listOf(AsnStructureKind.COMPONENT, AsnStructureKind.COMPONENT, AsnStructureKind.TYPE_FIELD),
            clazz.children(AsnStructureOptions()).map { it.kind },
        )
        assertSame(AsnIcons.CLASS, AsnStructureKind.CLASS.icon)
        assertSame(AsnIcons.TYPE_FIELD, AsnStructureKind.TYPE_FIELD.icon)
        assertSame(AsnIcons.COMPONENT, AsnStructureKind.COMPONENT.icon)
    }

    /**
     * Use case: a class between a type assignment and a value assignment, with the incomplete forms of it.
     * Expected: the nodes appear in the order of the file; incomplete classes yield fewer nodes and never an exception.
     */
    fun testMixedAndIncomplete() {
        assertEquals(
            listOf("Level : INTEGER", "OP", "  &a : INTEGER", "x : Level"),
            tree("Level ::= INTEGER\nOP ::= CLASS { &a INTEGER }\nx Level ::= 1"),
        )
        for (text in listOf("OP ::= CLASS", "OP ::= CLASS {", "OP ::= CLASS { & }", "OP ::= CLASS { &a } WITH SYNTAX { [ &", "OP ::= CLASS { , , }")) {
            tree(text, all)
        }
    }

    /**
     * Use case: the structure view as the platform builds it, with the sorting and the presentation of the class and its fields.
     * Expected: the class has a presentation with its icon, a field shows the gray syntax phrase as its last text part.
     */
    fun testPresentation() {
        val file = myFixture.configureByText("t.asn", module(body))
        val model = AsnStructureViewModel(file, myFixture.editor).also { Disposer.register(testRootDisposable, it) }
        val clazz = model.root.childElements().single().childElements().single()
        assertEquals("OP", clazz.data().presentableText)
        assertSame(AsnIcons.CLASS, clazz.data().getIcon(false))
        val field = clazz.childElements().first { it.data().presentableText?.startsWith("&code") == true }
        val last = field.data().coloredText.last()
        assertEquals("  CODE &code", last.text)
        assertEquals(SimpleTextAttributes.GRAY_ATTRIBUTES, last.attributes)
        assertEquals(AsnStructureKind.COMPONENT, field.node.kind)
    }

    /**
     * Use case: the caret stands in the `WITH SYNTAX` list: on a field, on a literal word, in a group, and on the keyword.
     * Expected: the structure view selects the field the caret belongs to; on the keyword the class is selected.
     */
    fun testCaretInSyntaxSelectsField() {
        val cases = mapOf(
            "CODE &co<caret>de ARG &Arg" to "code", "CO<caret>DE &code ARG &Arg" to "code", "CODE &code [NA<caret>ME &name]" to "name",
            "CODE &code [NAME &na<caret>me]" to "name", "CODE &code ARG <caret>&Arg" to "Arg",
        )
        for ((syntax, name) in cases) {
            val file = myFixture.configureByText(
                "t.asn",
                module("OP ::= CLASS { &code INTEGER, &name INTEGER, &Arg } WITH SYNTAX { $syntax }"),
            )
            val model = AsnStructureViewModel(file, myFixture.editor).also { Disposer.register(testRootDisposable, it) }
            val current = model.currentEditorElement as? PsiElement
            assertEquals(syntax, AsnTypes.CLASS_FIELD, current?.node?.elementType)
            assertEquals(syntax, name, AsnClassSupport.nameOf(current!!))
        }
        val file = myFixture.configureByText("t.asn", module("OP ::= CLASS { &code INTEGER } WI<caret>TH SYNTAX { C &code }"))
        val model = AsnStructureViewModel(file, myFixture.editor).also { Disposer.register(testRootDisposable, it) }
        assertEquals(AsnTypes.CLASS_ASSIGNMENT, (model.currentEditorElement as? PsiElement)?.node?.elementType)
    }

    /**
     * Use case: the breadcrumbs with the caret in the field list, on a type field, and on the class keyword.
     * Expected: module, class and field with the ampersand; on the keyword only module and class.
     */
    fun testBreadcrumbsInFieldList() {
        assertCrumbs(module("OP ::= CLASS { &co<caret>de INTEGER }"), "Test", "OP", "&code")
        assertCrumbs(module("OP ::= CLASS { &A<caret>rg }"), "Test", "OP", "&Arg")
        assertCrumbs(module("OP ::= CL<caret>ASS { &code INTEGER }"), "Test", "OP")
    }

    /**
     * Use case: the breadcrumbs with the caret inside the `WITH SYNTAX` list: on a reference, a literal word, in a nested
     * group and on the `WITH` keyword.
     * Expected: the path leads to the field the part belongs to, the list and its groups have no crumb; `WITH` has the class only.
     */
    fun testBreadcrumbsInSyntaxList() {
        val head = "OP ::= CLASS { &code INTEGER, &Arg } WITH SYNTAX"
        assertCrumbs(module("$head { CODE &co<caret>de ARG &Arg }"), "Test", "OP", "&code")
        assertCrumbs(module("$head { CO<caret>DE &code ARG &Arg }"), "Test", "OP", "&code")
        assertCrumbs(module("$head { CODE &code [ARG [MO<caret>RE &Arg]] }"), "Test", "OP", "&Arg")
        assertCrumbs(module("OP ::= CLASS { &code INTEGER } WI<caret>TH SYNTAX { C &code }"), "Test", "OP")
    }

    /**
     * Use case: the icons of the crumbs of a class, a value field and a type field.
     * Expected: the class and the type field have their own icons, the value field the one of a component.
     */
    fun testBreadcrumbIcons() {
        for ((text, icon) in listOf(
            "OP ::= CLASS { &c<caret>ode INTEGER }" to AsnIcons.COMPONENT, "OP ::= CLASS { &Ar<caret>g }" to AsnIcons.TYPE_FIELD,
        )) {
            myFixture.configureByText("test.asn", module(text))
            assertEquals(listOf(AsnIcons.MODULE, AsnIcons.CLASS, icon), myFixture.breadcrumbsAtCaret.map { it.icon })
        }
    }

    /**
     * Use case: the tooltips of the crumbs of a class and of its fields.
     * Expected: a value field shows `&name : type`, the class and a type field have no tooltip.
     */
    fun testBreadcrumbTooltips() {
        myFixture.configureByText("test.asn", module("OP ::= CLASS { &c<caret>ode INTEGER, &Arg }"))
        assertEquals(listOf(null, null, "&code : INTEGER"), myFixture.breadcrumbsAtCaret.map { it.tooltip })
    }

    /**
     * Use case: the sticky lines of a file with a class that has fields and a `WITH SYNTAX` list over several lines.
     * Expected: the module and the class are candidates, fields, the syntax list and its groups are not.
     */
    fun testStickyLines() {
        val file = myFixture.configureByText(
            "test.asn",
            """
            Test DEFINITIONS ::= BEGIN
              OP ::= CLASS {
                &code INTEGER,
                &Arg
              } WITH SYNTAX {
                CODE &code
                [ARG &Arg]
              }
            END
            """.trimIndent(),
        )
        val document = myFixture.editor.document
        val provider = AsnBreadcrumbsProvider()
        val lines = PsiTreeUtil.collectElements(file) { provider.acceptStickyElement(it) }
            .map { document.getLineNumber(it.textOffset) }.distinct().map { document.text.lines()[it].trim() }
        assertEquals(listOf("Test DEFINITIONS ::= BEGIN", "OP ::= CLASS {"), lines)
    }
}
