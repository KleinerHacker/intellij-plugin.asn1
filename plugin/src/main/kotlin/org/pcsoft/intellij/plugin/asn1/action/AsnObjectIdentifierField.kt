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

package org.pcsoft.intellij.plugin.asn1.action

import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.ValidationInfo
import com.intellij.ui.components.JBTextField
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.feature.editor.AsnObjectIdentifierDialog
import org.pcsoft.intellij.plugin.asn1.language.feature.editor.AsnObjectIdentifierSupport
import javax.swing.JButton
import javax.swing.JPanel
import java.awt.BorderLayout

/**
 * Read-only display of the object identifier, fully qualified (`iso(1) identified-organization(3)`), with a button
 * "..." that opens the [AsnObjectIdentifierDialog] to compose it. The text cannot be typed into directly.
 *
 * @param project The project the dialog belongs to.
 */
class AsnObjectIdentifierField(private val project: Project) : JPanel(BorderLayout(BUTTON_GAP, 0)) {
    private val textField = JBTextField(COLUMNS)
    private val button = JButton("...")
    private val listeners = ArrayList<() -> Unit>()

    init {
        textField.isEditable = false
        textField.emptyText.setText(AsnBundle.message("new-file.object-identifier.hint"))
        button.toolTipText = AsnBundle.message("new-file.object-identifier.edit")
        button.addActionListener { edit() }
        add(textField, BorderLayout.CENTER)
        add(button, BorderLayout.EAST)
    }

    /**
     * The object identifier as text without braces, empty for none.
     */
    var value: String
        get() = textField.text.trim()
        set(arcs) {
            textField.text = arcs
            listeners.forEach { it() }
        }

    /**
     * The validation result of the current [value], `null` if it is valid or empty.
     */
    fun validateValue(): ValidationInfo? = AsnNewFileValidator.objectIdentifier(project, value)?.let { ValidationInfo(it, textField) }

    /**
     * Calls [listener] after every change of the [value].
     */
    fun onChange(listener: () -> Unit) {
        listeners.add(listener)
    }

    private fun edit() {
        val dialog = AsnObjectIdentifierDialog(project, AsnObjectIdentifierSupport.parse(value))
        if (dialog.showAndGet()) value = dialog.resultText
    }

    private companion object {
        const val COLUMNS = 32
        const val BUTTON_GAP = 4
    }
}
