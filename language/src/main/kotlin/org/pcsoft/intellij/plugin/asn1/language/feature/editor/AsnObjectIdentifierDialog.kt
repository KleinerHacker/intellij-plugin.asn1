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
import com.intellij.ui.JBColor
import com.intellij.ui.SimpleListCellRenderer
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBTextField
import com.intellij.ui.components.panels.HorizontalLayout
import com.intellij.ui.components.panels.VerticalLayout
import com.intellij.util.ui.JBUI
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.services.AsnOidRegistryService
import org.pcsoft.intellij.plugin.asn1.language.types.AsnOidNode
import java.awt.Dimension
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
 * The selection of a row shows the known arc the row stands for, also if only its number or only its name is given
 * (`{ 1 3 6 1 }`): the text of the arcs is never changed by this, only by picking a selection.
 *
 * The rows look like a table: below a header with the column titles, the selection, the name and the number of every row
 * have the same fixed width and height in all rows, whatever they contain, so the boxes line up as columns.
 *
 * Every error and every missing input is shown directly at the box (name or number) it belongs to, for all rows at
 * once, and is checked again after every change, so typing corrects it. An arc that the registry does not know is no
 * error: it is only warned about, and OK stays possible.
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
     * Every error and every warning of the arcs, each one attached to the box it is shown at; empty if the arcs are
     * valid and known.
     */
    fun validationInfos(): List<ValidationInfo> = doValidateAll()

    /**
     * The input of the name of row [index].
     */
    fun nameField(index: Int): JComponent = rows[index].component(AsnOidArcField.NAME)

    /**
     * The input of the number of row [index].
     */
    fun numberField(index: Int): JComponent = rows[index].component(AsnOidArcField.NUMBER)

    /**
     * The known arc that is selected in row [index], `null` if the row is open or its arc is not known at that
     * position.
     */
    fun suggestionOf(index: Int): AsnOidNode? = rows[index].selectedNode

    /**
     * The selection of the known arcs of row [index].
     */
    fun selectionField(index: Int): JComponent = rows[index].selection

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
            add(columnHeader())
            add(rowsPanel)
            add(buttons)
            add(resultLabel)
            add(hintLabel)
        }
    }

    override fun getPreferredFocusedComponent(): JComponent? = rows.firstOrNull()?.focusTarget

    /**
     * The errors of the arcs at their boxes, and a warning that does not block OK at an arc that follows the rules
     * but that the registry does not know at its position: the dialog lets the user type such an arc, it only points
     * out the possible inaccuracy.
     */
    override fun doValidateAll(): List<ValidationInfo> {
        val arcs = arcs()
        return AsnObjectIdentifierSupport.fieldErrors(registry, arcs).mapIndexedNotNull { index, error ->
            when {
                error != null -> ValidationInfo(error.message, rows[index].component(error.field))
                AsnObjectIdentifierSupport.isUnknownArc(registry, arcs.subList(0, index), arcs[index]) -> {
                    val field = if (arcs[index].number.isNotEmpty()) AsnOidArcField.NUMBER else AsnOidArcField.NAME
                    ValidationInfo(AsnBundle.message("annotator.oid.arc-unknown", arcs[index].text), rows[index].component(field))
                        .asWarning()
                        .withOKEnabled()
                }
                else -> null
            }
        }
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
        // Check the input again, so a typed correction removes the error at the box and a new error shows up at once
        if (!isDisposed) initValidation()
    }

    /**
     * The titles of the columns, as wide as the boxes below them.
     */
    private fun columnHeader(): JComponent = JPanel(HorizontalLayout(JBUI.scale(GAP))).apply {
        listOf(
            "oid.column.known" to SELECTION_WIDTH,
            "oid.column.name" to NAME_WIDTH,
            "oid.column.number" to NUMBER_WIDTH,
        ).forEach { (key, width) ->
            add(JBLabel(AsnBundle.message(key)).apply {
                foreground = JBColor.GRAY
                preferredSize = Dimension(JBUI.scale(width), preferredSize.height)
            })
        }
    }

    private class Choice(val node: AsnOidNode?)

    private inner class ArcRow(initial: AsnOidArc) {
        private val combo = ComboBox<Choice>()
        private val name = JBTextField()
        private val number = JBTextField()
        private var updating = false
        val panel = JPanel(HorizontalLayout(JBUI.scale(GAP)))

        /**
         * The selection of the known arcs.
         */
        val selection: JComponent get() = combo

        val arc: AsnOidArc get() = AsnOidArc(name.text.trim(), number.text.trim())

        /**
         * The known arc that is selected, `null` for the open entry.
         */
        val selectedNode: AsnOidNode? get() = (combo.selectedItem as? Choice)?.node

        /**
         * The component an error of this row is shown at: the name, or the selection if the name is locked.
         */
        val focusTarget: JComponent get() = component(AsnOidArcField.NAME)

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
            // The boxes never adapt to their content: every row has the same columns
            val height = maxOf(combo.preferredSize.height, name.preferredSize.height)
            combo.fixSize(SELECTION_WIDTH, height)
            name.fixSize(NAME_WIDTH, height)
            number.fixSize(NUMBER_WIDTH, height)
            panel.add(combo)
            panel.add(name)
            panel.add(number)
        }

        /**
         * The box of [field]; the selection instead if that input is locked by a selection.
         */
        fun component(field: AsnOidArcField): JComponent = when (field) {
            AsnOidArcField.NAME -> if (name.isEnabled) name else combo
            AsnOidArcField.NUMBER -> if (number.isEnabled) number else combo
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
            // The arc stands for the known arc that agrees in everything that is given: a number alone (1 3 6 1) or a
            // name alone is enough, an open arc stands for none
            combo.selectedItem = choices.firstOrNull {
                it.node != null && !current.isOpen &&
                    (current.name.isEmpty() || it.node.name == current.name) &&
                    (current.number.isEmpty() || it.node.number.toString() == current.number)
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
        const val SELECTION_WIDTH = 360
        const val NAME_WIDTH = 190
        const val NUMBER_WIDTH = 80
    }
}

/**
 * Gives this component the fixed size of [width] (unscaled) and [height], so it does not adapt to its content.
 */
private fun JComponent.fixSize(width: Int, height: Int) {
    val size = Dimension(JBUI.scale(width), height)
    preferredSize = size
    minimumSize = size
    maximumSize = size
}

/**
 * Calls [action] after every change of the text of this component.
 */
private fun JTextComponent.onTextChange(action: () -> Unit) {
    document.addDocumentListener(object : DocumentAdapter() {
        override fun textChanged(e: DocumentEvent) = action()
    })
}
