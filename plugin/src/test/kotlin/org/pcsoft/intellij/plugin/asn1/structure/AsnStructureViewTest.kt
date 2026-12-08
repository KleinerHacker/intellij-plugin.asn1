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
import com.intellij.ide.structureView.StructureViewFactoryEx
import com.intellij.ide.structureView.StructureViewTreeElement
import com.intellij.ide.structureView.TreeBasedStructureViewBuilder
import com.intellij.ide.util.treeView.smartTree.Sorter
import com.intellij.lang.LanguageStructureViewBuilder
import com.intellij.openapi.util.Disposer
import com.intellij.psi.PsiElement
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.ui.SimpleTextAttributes
import org.pcsoft.intellij.plugin.asn1.AsnPluginIcons

/**
 * Tests for the structure view of ASN.1 files as the platform uses it.
 */
class AsnStructureViewTest : BasePlatformTestCase() {
    override fun tearDown() {
        try {
            // The state of the switches is stored in the project, which the light tests share.
            AsnStructureViewOption.entries.forEach { setActive(it, false) }
        } catch (e: Throwable) {
            addSuppressedException(e)
        } finally {
            super.tearDown()
        }
    }

    private fun setActive(option: AsnStructureViewOption, active: Boolean) {
        StructureViewFactoryEx.getInstanceEx(project).setActiveAction(option.id, active)
    }

    private fun model(text: String): AsnStructureViewModel {
        val file = myFixture.configureByText("t.asn", "M DEFINITIONS ::= BEGIN\n$text\nEND")
        return AsnStructureViewModel(file, myFixture.editor).also { Disposer.register(testRootDisposable, it) }
    }

    private fun StructureViewTreeElement.childElements() = children.map { it as AsnStructureViewElement }

    private fun StructureViewTreeElement.data() = (this as AsnStructureViewElement).presentation as PresentationData

    private fun firstAssignment(model: AsnStructureViewModel) =
        model.root.childElements().single().childElements().first()

    /**
     * Use case: the platform asks for the structure view of an ASN.1 file.
     * Expected: a tree based view without a node for the file itself.
     */
    fun testBuilderIsRegistered() {
        val file = myFixture.configureByText("t.asn", "M DEFINITIONS ::= BEGIN END")
        val builder = LanguageStructureViewBuilder.getInstance().getStructureViewBuilder(file)
        assertInstanceOf(builder, TreeBasedStructureViewBuilder::class.java)
        assertFalse((builder as TreeBasedStructureViewBuilder).isRootNodeShown)
        val model = builder.createStructureViewModel(null)
        Disposer.register(testRootDisposable, model)
        assertInstanceOf(model, AsnStructureViewModel::class.java)
    }

    /**
     * Use case: the factory is asked for a file of another language.
     * Expected: no structure view.
     */
    fun testNoBuilderForOtherFiles() {
        val file = myFixture.configureByText("t.txt", "text")
        assertNull(AsnStructureViewFactory().getStructureViewBuilder(file))
    }

    /**
     * Use case: the toolbar of the view is built.
     * Expected: alphabetical sorting and the four switches, none of which hides a node.
     */
    fun testSortersAndSwitches() {
        val model = model("x INTEGER ::= 1")
        assertEquals(listOf(Sorter.ALPHA_SORTER), model.sorters.toList())
        val filters = model.filters.map { it as AsnStructureViewFilter }
        assertEquals(AsnStructureViewOption.entries.toList(), filters.map { it.option })
        assertEquals(listOf(true, false, false, false), filters.map { it.isReverted })
        filters.forEach {
            assertTrue(it.isVisible(model.root))
            assertEquals(it.option.id, it.name)
            assertEquals(it.option.text, it.presentation.text)
        }
    }

    /**
     * Use case: the user has not touched any switch, and afterwards flips all of them.
     * Expected: only the attributes are on at first, then everything but the attributes.
     */
    fun testSwitchDefaultsAndToggling() {
        assertEquals(AsnStructureOptions(), AsnStructureViewOption.current(project))
        AsnStructureViewOption.entries.forEach { setActive(it, true) }
        assertEquals(
            AsnStructureOptions(attributes = false, constraints = true, values = true, compact = true),
            AsnStructureViewOption.current(project),
        )
    }

    /**
     * Use case: the values are switched on while the view is open.
     * Expected: the same node now also offers the elements of its list.
     */
    fun testSwitchChangesTheChildren() {
        val list = firstAssignment(model("l SEQUENCE OF INTEGER ::= { 1, 2 }"))
        assertEquals(1, list.children.size)
        setActive(AsnStructureViewOption.VALUES, true)
        assertEquals(3, list.children.size)
    }

    /**
     * Use case: a label with name, type, constraint, attribute and value.
     * Expected: every part has its own text attributes: regular, violet, grey italic and grey.
     */
    fun testLabelAttributes() {
        setActive(AsnStructureViewOption.CONSTRAINTS, true)
        setActive(AsnStructureViewOption.VALUES, true)
        val component = firstAssignment(model("s SEQUENCE { a INTEGER (0..9) OPTIONAL } ::= { a 1 }"))
            .childElements().single()
        val data = component.data()
        assertEquals("a : INTEGER (0..9)  OPTIONAL  = 1", data.presentableText)
        assertEquals(listOf("a", " : INTEGER", " (0..9)", "  OPTIONAL", "  = 1"), data.coloredText.map { it.text })
        assertEquals(
            listOf(
                SimpleTextAttributes.REGULAR_ATTRIBUTES,
                SimpleTextAttributes.REGULAR_ATTRIBUTES,
                AsnStructureViewElement.CONSTRAINT_ATTRIBUTES,
                SimpleTextAttributes.GRAY_ITALIC_ATTRIBUTES,
                SimpleTextAttributes.GRAY_ATTRIBUTES,
            ),
            data.coloredText.map { it.attributes },
        )
        assertSame(AsnPluginIcons.COMPONENT, data.getIcon(false))
    }

    /**
     * Use case: every kind of node is shown.
     * Expected: each has the icon of its kind.
     */
    fun testIcons() {
        val model = model(
            "a INTEGER ::= 1 b SEQUENCE { c INTEGER } ::= { c 1 } d SET { e INTEGER } ::= { e 1 } " +
                    "f CHOICE { g INTEGER } ::= g: 1 h SEQUENCE OF INTEGER ::= { } i SET OF INTEGER ::= { }"
        )
        val moduleNode = model.root.childElements().single()
        assertSame(AsnPluginIcons.MODULE, moduleNode.data().getIcon(false))
        assertEquals(
            listOf(
                AsnPluginIcons.VALUE, AsnPluginIcons.SEQUENCE, AsnPluginIcons.SET, AsnPluginIcons.CHOICE,
                AsnPluginIcons.SEQUENCE_OF, AsnPluginIcons.SET_OF,
            ),
            moduleNode.childElements().map { it.data().getIcon(false) },
        )
    }

    /**
     * Use case: the whole tree of the view is expanded, with a simple value, a structured type with a component and
     * a structured type without any component.
     * Expected: only the nodes which have children carry an expand handle, shown as `-` in the printed tree.
     */
    fun testOnlyNodesWithChildrenHaveAnExpandHandle() {
        val file = myFixture.configureByText(
            "t.asn",
            "M DEFINITIONS ::= BEGIN\n" +
                    "x INTEGER ::= 1\n" +
                    "s SEQUENCE { a INTEGER } ::= { a 1 }\n" +
                    "e SEQUENCE { } ::= { }\n" +
                    "END",
        )
        val fileEditor = com.intellij.openapi.fileEditor.FileEditorManager.getInstance(project)
            .getSelectedEditor(file.virtualFile)
        val view = LanguageStructureViewBuilder.getInstance().getStructureViewBuilder(file)!!
            .createStructureView(fileEditor, project)
        Disposer.register(testRootDisposable, view)
        val tree = com.intellij.util.ui.UIUtil.findComponentOfType(view.component, javax.swing.JTree::class.java)!!

        com.intellij.testFramework.PlatformTestUtil.expandAll(tree)
        com.intellij.testFramework.PlatformTestUtil.assertTreeEqual(
            tree,
            "-t.asn\n" +
                    " -M\n" +
                    "  x : INTEGER\n" +
                    "  -s : SEQUENCE\n" +
                    "   a : INTEGER\n" +
                    "  e : SEQUENCE\n",
        )
    }

    /**
     * Use case: the user selects a node of the view.
     * Expected: the editor jumps to the declaration.
     */
    fun testNavigation() {
        val component = firstAssignment(model("s SEQUENCE { a INTEGER } ::= { a 1 }")).childElements().single()
        assertTrue(component.canNavigate())
        assertTrue(component.canNavigateToSource())
        component.navigate(true)
        assertEquals((component.value as PsiElement).textOffset, myFixture.editor.caretModel.offset)
    }

    /**
     * Use case: "autoscroll from source" with the caret inside a component declaration.
     * Expected: the model names that component.
     */
    fun testCurrentEditorElement() {
        val model = model("s SEQUENCE { a INTE<caret>GER } ::= { a 1 }")
        val component = firstAssignment(model).childElements().single()
        assertEquals(component.value, model.currentEditorElement)
    }

    /**
     * Use case: the declaration is deleted while the view still holds its node.
     * Expected: an empty node instead of an exception.
     */
    fun testInvalidElement() {
        val assignment = firstAssignment(model("x INTEGER ::= 1"))
        com.intellij.openapi.command.WriteCommandAction.runWriteCommandAction(project) {
            (assignment.value as PsiElement).delete()
        }
        assertEquals("", assignment.data().presentableText)
        assertEquals(0, assignment.children.size)
        assertFalse(assignment.canNavigate())
        assignment.navigate(true)
    }
}
