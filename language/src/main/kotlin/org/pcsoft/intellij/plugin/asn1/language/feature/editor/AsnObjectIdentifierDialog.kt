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

package org.pcsoft.intellij.plugin.asn1.language.feature.editor

import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.ComboBox
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.openapi.ui.ValidationInfo
import com.intellij.ui.DocumentAdapter
import com.intellij.ui.SimpleListCellRenderer
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBTextField
import com.intellij.ui.components.panels.HorizontalLayout
import com.intellij.ui.components.panels.VerticalLayout
import com.intellij.util.ui.JBUI
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.services.AsnOidRegistryService
import org.pcsoft.intellij.plugin.asn1.language.types.AsnOidNode
import javax.swing.DefaultComboBoxModel
import javax.swing.JButton
import javax.swing.JComponent
import javax.swing.JPanel
import javax.swing.event.DocumentEvent
import javax.swing.text.JTextComponent

/**
 * Dialog to compose an object identifier arc by arc according to ITU-T X.660 and X.680. Every row is one arc with
 * a selection of the arcs known at that position (from the registry of the plugin), a name and a number. A position
 * that has exactly one known arc is preset; the first arc can only be `itu-t(0)`, `iso(1)` or `joint-iso-itu-t(2)`
 * and is selected, not typed. Anything unknown stays open: an open arc is left empty and the result ends in front
 * of it.
 *
 * @param project The project the dialog belongs to.
 * @param initial The arcs to start with, an empty list starts with one open arc.
 */
class AsnObjectIdentifierDialog(project: Project, initial: List<AsnOidArc>) : DialogWrapper(project) {
    private val registry = service<AsnOidRegistryService>().registry
    private val rows = ArrayList<ArcRow>()
    private val rowsPanel = JPanel(VerticalLayout(JBUI.scale(GAP)))
    private val resultLabel = JBLabel()
    private val hintLabel = JBLabel()

    /**
     * The object identifier composed by the dialog, valid after the dialog was closed with OK: the arcs in front of
     * the first open arc, separated by blanks.
     */
    var resultText: String = ""
        private set

    init {
        title = AsnBundle.message("oid.dialog.title")
        (initial.ifEmpty { listOf(AsnOidArc()) }).forEach { rows.add(ArcRow(it)) }
        init()
        rows.forEach { rowsPanel.add(it.panel) }
        refresh()
    }

    /**
     * The arcs currently typed, open ones included.
     */
    fun arcs(): List<AsnOidArc> = rows.map { it.arc }

    /**
     * The first error of the arcs as message, `null` if there is none.
     */
    fun validationMessage(): String? = AsnObjectIdentifierSupport.errors(registry, arcs()).firstOrNull { it != null }

    /**
     * Sets the arc of row [index], as if the user had typed it.
     */
    fun setArc(index: Int, arc: AsnOidArc) {
        rows[index].set(arc)
        refresh()
    }

    /**
     * Appends an open row; a position with exactly one known arc is preset with it.
     */
    fun appendArc() {
        val row = ArcRow(AsnOidArc())
        rows.add(row)
        rowsPanel.add(row.panel)
        val only = AsnObjectIdentifierSupport.siblings(registry, arcs().dropLast(1)).singleOrNull()
        if (only != null) row.set(AsnOidArc(only.name, only.number.toString()))
        refresh()
        rowsPanel.revalidate()
        rowsPanel.repaint()
        window?.pack()
    }

    override fun createCenterPanel(): JComponent {
        val add = JButton(AsnBundle.message("oid.add")).apply { addActionListener { appendArc() } }
        val remove = JButton(AsnBundle.message("oid.remove")).apply { addActionListener { removeLast() } }
        val clear = JButton(AsnBundle.message("oid.clear")).apply { addActionListener { clearAll() } }
        val buttons = JPanel(HorizontalLayout(JBUI.scale(GAP))).apply {
            add(add)
            add(remove)
            add(clear)
        }
        return JPanel(VerticalLayout(JBUI.scale(GAP))).apply {
            add(JBLabel(AsnBundle.message("oid.description")))
            add(rowsPanel)
            add(buttons)
            add(resultLabel)
            add(hintLabel)
        }
    }

    override fun getPreferredFocusedComponent(): JComponent? = rows.firstOrNull()?.focusTarget

    override fun doValidate(): ValidationInfo? {
        val errors = AsnObjectIdentifierSupport.errors(registry, arcs())
        val index = errors.indexOfFirst { it != null }
        return if (index < 0) null else ValidationInfo(errors[index].orEmpty(), rows[index].focusTarget)
    }

    override fun doOKAction() {
        resultText = AsnObjectIdentifierSupport.result(registry, arcs())
        super.doOKAction()
    }

    private fun removeLast() {
        if (rows.size <= 1) return
        rowsPanel.remove(rows.removeAt(rows.lastIndex).panel)
        refresh()
        rowsPanel.revalidate()
        rowsPanel.repaint()
        window?.pack()
    }

    private fun clearAll() {
        rows.forEach { it.set(AsnOidArc()) }
        refresh()
    }

    private fun refresh() {
        val arcs = arcs()
        rows.forEachIndexed { index, row ->
            val known = AsnObjectIdentifierSupport.siblings(registry, arcs.subList(0, index))
            row.show(known, locked = index == 0 && known.isNotEmpty())
        }
        resultLabel.text = AsnBundle.message("oid.result", AsnObjectIdentifierSupport.result(registry, arcs))
        val open = AsnObjectIdentifierSupport.openCount(arcs)
        hintLabel.text = if (open > 0) AsnBundle.message("oid.open-hint", open) else " "
    }

    private class Choice(val node: AsnOidNode?)

    private inner class ArcRow(initial: AsnOidArc) {
        private val combo = ComboBox<Choice>()
        private val name = JBTextField(NAME_COLUMNS)
        private val number = JBTextField(NUMBER_COLUMNS)
        private var updating = false
        val panel = JPanel(HorizontalLayout(JBUI.scale(GAP)))

        val arc: AsnOidArc get() = AsnOidArc(name.text.trim(), number.text.trim())

        /**
         * The component an error of this row is shown at: the name, or the selection if the name is locked.
         */
        val focusTarget: JComponent get() = if (name.isEnabled) name else combo

        init {
            name.text = initial.name
            number.text = initial.number
            name.emptyText.setText(AsnBundle.message("oid.arc.name.hint"))
            number.emptyText.setText(AsnBundle.message("oid.arc.number.hint"))
            combo.renderer = SimpleListCellRenderer.create(AsnBundle.message("oid.suggestion.open")) { choice: Choice? ->
                choice?.node?.let { "${it.name}(${it.number})  ${it.description}" } ?: AsnBundle.message("oid.suggestion.open")
            }
            combo.addActionListener { if (!updating) pick() }
            name.onTextChange { if (!updating) refresh() }
            number.onTextChange { if (!updating) refresh() }
            panel.add(combo)
            panel.add(name)
            panel.add(number)
        }

        fun set(arc: AsnOidArc) {
            updating = true
            name.text = arc.name
            number.text = arc.number
            updating = false
        }

        fun show(known: List<AsnOidNode>, locked: Boolean) {
            updating = true
            val current = arc
            val choices = listOf(Choice(null)) + known.map { Choice(it) }
            combo.model = DefaultComboBoxModel(choices.toTypedArray())
            combo.selectedItem = choices.firstOrNull {
                it.node != null && it.node.name == current.name && it.node.number.toString() == current.number
            } ?: choices.first()
            combo.isEnabled = known.isNotEmpty()
            name.isEnabled = !locked
            number.isEnabled = !locked
            updating = false
        }

        private fun pick() {
            val node = (combo.selectedItem as? Choice)?.node
            set(if (node == null) AsnOidArc() else AsnOidArc(node.name, node.number.toString()))
            refresh()
        }
    }

    private companion object {
        const val GAP = 6
        const val NAME_COLUMNS = 18
        const val NUMBER_COLUMNS = 6
    }
}

/**
 * Calls [action] after every change of the text of this component.
 */
private fun JTextComponent.onTextChange(action: () -> Unit) {
    document.addDocumentListener(object : DocumentAdapter() {
        override fun textChanged(e: DocumentEvent) = action()
    })
}
