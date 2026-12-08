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

import com.intellij.ide.structureView.StructureViewFactoryEx
import com.intellij.ide.util.treeView.smartTree.ActionPresentation
import com.intellij.ide.util.treeView.smartTree.ActionPresentationData
import com.intellij.ide.util.treeView.smartTree.Filter
import com.intellij.ide.util.treeView.smartTree.TreeElement
import com.intellij.openapi.project.Project
import org.pcsoft.intellij.plugin.asn1.AsnIdeBundle

/**
 * The switches of the structure view's view options.
 *
 * @property id The name the platform stores the state of the switch under.
 * @property enabledByDefault Whether the switch is on as long as the user has not touched it.
 */
enum class AsnStructureViewOption(val id: String, private val textKey: String, val enabledByDefault: Boolean) {
    /** Shows `OPTIONAL` and `DEFAULT`. */
    ATTRIBUTES("ASN1_STRUCTURE_ATTRIBUTES", "structure.option.attributes", true),

    /** Shows constraints. */
    CONSTRAINTS("ASN1_STRUCTURE_CONSTRAINTS", "structure.option.constraints", false),

    /** Shows assigned values and the element nodes of lists. */
    VALUES("ASN1_STRUCTURE_VALUES", "structure.option.values", false),

    /** Writes a chain of nested lists in one line. */
    COMPACT("ASN1_STRUCTURE_COMPACT_LISTS", "structure.option.compact", false),
    ;

    /** The label of the switch. */
    val text: String
        get() = AsnIdeBundle.message(textKey)

    /**
     * Whether the switch is on in [project]. The platform stores whether the action is active, which for a switch
     * that is on by default means the opposite ([Filter.isReverted]).
     */
    fun isEnabled(project: Project): Boolean =
        StructureViewFactoryEx.getInstanceEx(project).isActionActive(id) != enabledByDefault

    /** Access to the state of all switches. */
    companion object {
        /** The options as currently switched in [project]. */
        fun current(project: Project): AsnStructureOptions = AsnStructureOptions(
            attributes = ATTRIBUTES.isEnabled(project),
            constraints = CONSTRAINTS.isEnabled(project),
            values = VALUES.isEnabled(project),
            compact = COMPACT.isEnabled(project),
        )
    }
}

/**
 * Presents [option] as a switch of the structure view. It is a filter only to get that switch: it never hides a node,
 * the nodes read the state themselves.
 */
class AsnStructureViewFilter(val option: AsnStructureViewOption) : Filter {
    override fun getName(): String = option.id

    override fun getPresentation(): ActionPresentation = ActionPresentationData(option.text, option.text, null)

    override fun isVisible(treeNode: TreeElement): Boolean = true

    override fun isReverted(): Boolean = option.enabledByDefault
}
