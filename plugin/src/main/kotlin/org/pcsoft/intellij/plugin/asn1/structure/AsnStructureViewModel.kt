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
import com.intellij.ide.structureView.ModelListener
import com.intellij.ide.structureView.StructureViewModel
import com.intellij.ide.structureView.StructureViewModelBase
import com.intellij.ide.structureView.StructureViewTreeElement
import com.intellij.ide.util.treeView.smartTree.Filter
import com.intellij.ide.util.treeView.smartTree.Sorter
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.fileEditor.FileEditor
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnClassAssignment
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjectAssignment
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjectSetAssignment
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnClassField
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnClassSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnComponentType
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnModuleDefinition
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypeAssignment
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnValueAssignment
import java.util.concurrent.CopyOnWriteArrayList

/**
 * The model of the structure view of an ASN.1 file. It rebuilds the view whenever the code analysis has changed the
 * errors and warnings of the file.
 */
class AsnStructureViewModel private constructor(
    file: PsiFile,
    editor: Editor?,
    private val problems: AsnStructureProblems,
) : StructureViewModelBase(
    file,
    editor,
    AsnStructureViewElement(AsnStructureNode.root(file), { AsnStructureViewOption.current(file.project) }, problems),
), StructureViewModel.ElementInfoProvider {
    private val listeners = CopyOnWriteArrayList<ModelListener>()

    /**
     * Creates the model of [file], following the caret of [editor] if there is one.
     */
    constructor(file: PsiFile, editor: Editor?) : this(file, editor, AsnStructureProblems(file))

    init {
        file.project.messageBus.connect(this).subscribe(
            DaemonCodeAnalyzer.DAEMON_EVENT_TOPIC,
            object : DaemonCodeAnalyzer.DaemonListener {
                override fun daemonFinished(fileEditors: Collection<FileEditor>) {
                    if (problems.refresh()) listeners.forEach { it.onModelChanged() }
                }
            },
        )
    }

    override fun addModelListener(modelListener: ModelListener) {
        super.addModelListener(modelListener)
        listeners.add(modelListener)
    }

    override fun removeModelListener(modelListener: ModelListener) {
        super.removeModelListener(modelListener)
        listeners.remove(modelListener)
    }

    /**
     * Never forces an expand handle onto a node, so only a node with children gets one. Without an
     * [StructureViewModel.ElementInfoProvider] the platform shows the handle on every node.
     */
    override fun isAlwaysShowsPlus(element: StructureViewTreeElement): Boolean = false

    /**
     * No node is a leaf for good: the switches of the view add and remove children, so the platform has to ask the
     * node for them.
     */
    override fun isAlwaysLeaf(element: StructureViewTreeElement): Boolean = false

    override fun getSorters(): Array<Sorter> = arrayOf(Sorter.ALPHA_SORTER)

    override fun getFilters(): Array<Filter> =
        AsnStructureViewOption.entries.map(::AsnStructureViewFilter).toTypedArray<Filter>()

    override fun getSuitableClasses(): Array<Class<*>> =
        arrayOf(
            AsnModuleDefinition::class.java,
            AsnValueAssignment::class.java,
            AsnTypeAssignment::class.java,
            AsnComponentType::class.java,
            AsnClassAssignment::class.java,
            AsnObjectAssignment::class.java,
            AsnObjectSetAssignment::class.java,
            AsnClassField::class.java,
        )

    /**
     * The element the structure view selects for [element] at the caret. Inside the `WITH SYNTAX` list of a class
     * the view has no node of its own (the syntax is a hint behind the field), so the field the written part belongs
     * to is selected; everywhere else the platform decides.
     */
    override fun findAcceptableElement(element: PsiElement?): PsiElement? {
        if (element != null && AsnClassSupport.isInSyntax(element)) {
            AsnClassSupport.fieldOf(element)?.let { return it }
        }
        return super.findAcceptableElement(element) as? PsiElement
    }
}
