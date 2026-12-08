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

import com.intellij.codeInsight.daemon.DaemonCodeAnalyzer
import com.intellij.ide.projectView.PresentationData
import com.intellij.ide.structureView.ModelListener
import com.intellij.openapi.util.Disposer
import com.intellij.psi.PsiFile
import com.intellij.testFramework.fixtures.BasePlatformTestCase

/**
 * Tests for the errors and warnings marked in the structure view.
 */
class AsnStructureProblemsTest : BasePlatformTestCase() {
    private val options = AsnStructureOptions(values = true)

    private fun highlighted(body: String): PsiFile {
        val file = myFixture.configureByText("t.asn", "M DEFINITIONS ::= BEGIN\n$body\nEND")
        myFixture.doHighlighting()
        return file
    }

    /** The severity of every node of the tree, keyed by the path of node names. */
    private fun severities(body: String): Map<String, AsnStructureSeverity?> {
        val file = highlighted(body)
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
     * Use case: one value assignment has a value of the wrong type, another is only unused.
     * Expected: the wrong one and its module are marked, the unused one is not.
     */
    fun testErrorIsInheritedByTheModule() {
        assertEquals(
            mapOf("/M" to AsnStructureSeverity.ERROR, "/M/x" to AsnStructureSeverity.ERROR, "/M/y" to null),
            severities("x INTEGER ::= \"a\"\ny INTEGER ::= 1"),
        )
    }

    /**
     * Use case: a value outside the root of an extensible constraint.
     * Expected: a warning.
     */
    fun testWarning() {
        assertEquals(AsnStructureSeverity.WARNING, severities("x INTEGER (0..9, ...) ::= 10")["/M/x"])
    }

    /**
     * Use case: a wrong value of one component.
     * Expected: that component and its parents are marked, its sibling is not.
     */
    fun testErrorOfAComponentValue() {
        val severities = severities("p SEQUENCE { a INTEGER, b INTEGER } ::= { a 1, b TRUE }")
        assertEquals(AsnStructureSeverity.ERROR, severities["/M/p"])
        assertNull(severities["/M/p/a"])
        assertEquals(AsnStructureSeverity.ERROR, severities["/M/p/b"])
    }

    /**
     * Use case: a wrong element in a list.
     * Expected: that element and the list are marked, neither the element type nor the other element.
     */
    fun testErrorOfAListElement() {
        val severities = severities("l SEQUENCE OF INTEGER ::= { 1, TRUE }")
        assertEquals(AsnStructureSeverity.ERROR, severities["/M/l"])
        assertNull(severities["/M/l/?"])
        assertNull(severities["/M/l/[0]"])
        assertEquals(AsnStructureSeverity.ERROR, severities["/M/l/[1]"])
    }

    /**
     * Use case: the view shows a node with an error.
     * Expected: only the name is underlined in the error color, a correct node is not underlined.
     */
    fun testNameIsUnderlined() {
        val file = highlighted("x INTEGER ::= \"a\"\ny INTEGER ::= 1")
        val model = AsnStructureViewModel(file, null).also { Disposer.register(testRootDisposable, it) }
        val (x, y) = (model.root.children.single() as AsnStructureViewElement).children
            .map { (it as AsnStructureViewElement).presentation as PresentationData }
        assertTrue(x.coloredText.first().attributes.isWaved)
        assertEquals(AsnStructureViewElement.ERROR_WAVE, x.coloredText.first().attributes.waveColor)
        assertFalse(x.coloredText.last().attributes.isWaved)
        assertFalse(y.coloredText.first().attributes.isWaved)
    }

    /**
     * Use case: the code analysis finishes while the view is open, twice with the same result.
     * Expected: the view is rebuilt once, and not at all after its listener is removed.
     */
    fun testViewIsRebuiltWhenProblemsChange() {
        val file = highlighted("x INTEGER ::= \"a\"")
        val model = AsnStructureViewModel(file, null).also { Disposer.register(testRootDisposable, it) }
        var changes = 0
        val listener = ModelListener { changes++ }
        model.addModelListener(listener)
        val publisher = project.messageBus.syncPublisher(DaemonCodeAnalyzer.DAEMON_EVENT_TOPIC)
        publisher.daemonFinished(emptyList())
        publisher.daemonFinished(emptyList())
        assertEquals(1, changes)
        model.removeModelListener(listener)
        publisher.daemonFinished(emptyList())
        assertEquals(1, changes)
    }

    /** The names of the module and the value assignments of [model] which are underlined. */
    private fun markedNodes(model: AsnStructureViewModel): List<String> {
        val module = model.root.children.single() as AsnStructureViewElement
        return (listOf(module) + module.children.map { it as AsnStructureViewElement })
            .filter { (it.presentation as PresentationData).coloredText.first().attributes.isWaved }
            .map { it.node.name.orEmpty() }
    }

    /** Edits the open file, analyses it again and answers how often the view of [model] was asked to rebuild. */
    private fun rebuildsAfter(model: AsnStructureViewModel, edit: () -> Unit): Int {
        var rebuilds = 0
        val listener = ModelListener { rebuilds++ }
        model.addModelListener(listener)
        edit()
        myFixture.doHighlighting()
        project.messageBus.syncPublisher(DaemonCodeAnalyzer.DAEMON_EVENT_TOPIC).daemonFinished(emptyList())
        model.removeModelListener(listener)
        return rebuilds
    }

    /**
     * Use case: the user corrects a wrong value by typing while the view shows the error.
     * Expected: the view is rebuilt, and neither the value assignment nor its module is marked any longer.
     */
    fun testViewIsRebuiltWhenAnErrorIsTypedAway() {
        val file = highlighted("x INTEGER ::= <caret>TRUE")
        val model = AsnStructureViewModel(file, null).also { Disposer.register(testRootDisposable, it) }
        assertEquals(listOf("M", "x"), markedNodes(model))

        val rebuilds = rebuildsAfter(model) {
            val start = myFixture.editor.caretModel.offset
            myFixture.editor.selectionModel.setSelection(start, start + "TRUE".length)
            myFixture.type("1")
        }

        assertEquals(1, rebuilds)
        assertEquals(emptyList<String>(), markedNodes(model))
    }

    /**
     * Use case: the user enters a wrong value and takes it back with undo.
     * Expected: the view is rebuilt both times, and the marks disappear with the undo.
     */
    fun testViewIsRebuiltWhenAnErrorIsUndone() {
        val file = highlighted("x INTEGER ::= <caret>1")
        val model = AsnStructureViewModel(file, null).also { Disposer.register(testRootDisposable, it) }
        assertEquals(emptyList<String>(), markedNodes(model))

        val rebuildsAfterError = rebuildsAfter(model) {
            val start = myFixture.editor.caretModel.offset
            com.intellij.openapi.command.WriteCommandAction.runWriteCommandAction(project) {
                myFixture.editor.document.replaceString(start, start + 1, "TRUE")
            }
        }
        assertEquals(1, rebuildsAfterError)
        assertEquals(listOf("M", "x"), markedNodes(model))

        val rebuildsAfterUndo = rebuildsAfter(model) {
            myFixture.performEditorAction(com.intellij.openapi.actionSystem.IdeActions.ACTION_UNDO)
        }
        assertEquals(1, rebuildsAfterUndo)
        assertEquals(emptyList<String>(), markedNodes(model))
    }
}
