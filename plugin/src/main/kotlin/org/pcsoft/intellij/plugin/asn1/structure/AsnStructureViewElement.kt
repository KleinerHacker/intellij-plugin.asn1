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
import com.intellij.ide.util.treeView.smartTree.SortableTreeElement
import com.intellij.ide.util.treeView.smartTree.TreeElement
import com.intellij.navigation.ItemPresentation
import com.intellij.psi.NavigatablePsiElement
import com.intellij.ui.JBColor
import com.intellij.ui.SimpleTextAttributes
import org.pcsoft.intellij.plugin.asn1.AsnPluginIcons
import java.awt.Color
import javax.swing.Icon

/**
 * Shows [node] in the structure view.
 *
 * @param options The switches as they are at the time of the call.
 * @param problems The errors and warnings of the file.
 */
class AsnStructureViewElement(
    val node: AsnStructureNode,
    private val options: () -> AsnStructureOptions,
    private val problems: AsnStructureProblems,
) : StructureViewTreeElement, SortableTreeElement {
    override fun getValue(): Any = node.element

    override fun getAlphaSortKey(): String = node.sortKey

    override fun getPresentation(): ItemPresentation {
        val parts = node.parts(options())
        val severity = problems.severityOf(node.ranges())
        val data = PresentationData()
        data.presentableText = parts.joinToString("") { it.text }
        data.setIcon(iconOf(node.kind))
        parts.forEachIndexed { index, part ->
            // Only the leading part is underlined: the name, or the type of an unnamed element type.
            data.addText(part.text, attributesOf(part.kind, severity.takeIf { index == 0 }))
        }
        return data
    }

    override fun getChildren(): Array<TreeElement> =
        node.children(options()).map { AsnStructureViewElement(it, options, problems) }.toTypedArray<TreeElement>()

    override fun navigate(requestFocus: Boolean) {
        navigationTarget()?.navigate(requestFocus)
    }

    override fun canNavigate(): Boolean = navigationTarget()?.canNavigate() == true

    override fun canNavigateToSource(): Boolean = navigationTarget()?.canNavigateToSource() == true

    private fun navigationTarget(): NavigatablePsiElement? =
        (node.element as? NavigatablePsiElement)?.takeIf { it.isValid }

    private fun iconOf(kind: AsnStructureKind): Icon = when (kind) {
        AsnStructureKind.MODULE -> AsnPluginIcons.MODULE
        AsnStructureKind.VALUE -> AsnPluginIcons.VALUE
        AsnStructureKind.COMPONENT -> AsnPluginIcons.COMPONENT
        AsnStructureKind.SEQUENCE -> AsnPluginIcons.SEQUENCE
        AsnStructureKind.SET -> AsnPluginIcons.SET
        AsnStructureKind.CHOICE -> AsnPluginIcons.CHOICE
        AsnStructureKind.SEQUENCE_OF -> AsnPluginIcons.SEQUENCE_OF
        AsnStructureKind.SET_OF -> AsnPluginIcons.SET_OF
    }

    private fun attributesOf(kind: AsnStructurePartKind, severity: AsnStructureSeverity?): SimpleTextAttributes {
        val base = when (kind) {
            AsnStructurePartKind.NAME, AsnStructurePartKind.TYPE -> SimpleTextAttributes.REGULAR_ATTRIBUTES
            AsnStructurePartKind.CONSTRAINT -> CONSTRAINT_ATTRIBUTES
            AsnStructurePartKind.ATTRIBUTE -> SimpleTextAttributes.GRAY_ITALIC_ATTRIBUTES
            AsnStructurePartKind.VALUE -> SimpleTextAttributes.GRAY_ATTRIBUTES
        }
        val waveColor = when (severity) {
            AsnStructureSeverity.ERROR -> ERROR_WAVE
            AsnStructureSeverity.WARNING -> WARNING_WAVE
            null -> return base
        }
        return SimpleTextAttributes(base.style or SimpleTextAttributes.STYLE_WAVED, base.fgColor, waveColor)
    }

    /** Colors and text attributes of the labels. */
    companion object {
        /** The muted violet of the logo, which sets constraints apart from types, attributes and values. */
        val CONSTRAINT_ATTRIBUTES: SimpleTextAttributes = SimpleTextAttributes(
            SimpleTextAttributes.STYLE_PLAIN,
            JBColor(Color(0x7A4FBF), Color(0xB794F6)),
        )

        /** The color of the wave below the name of a node with an error. */
        val ERROR_WAVE: Color = JBColor.RED

        /** The color of the wave below the name of a node with a warning. */
        val WARNING_WAVE: Color = JBColor(Color(0xC29A00), Color(0xD9A343))
    }
}
