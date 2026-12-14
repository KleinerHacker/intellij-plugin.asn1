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

import com.intellij.ide.util.PropertiesComponent
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.openapi.ui.ValidationInfo
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextArea
import com.intellij.ui.dsl.builder.AlignX
import com.intellij.ui.dsl.builder.panel
import com.intellij.util.ui.JBUI
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.types.AsnTagDefault
import javax.swing.JComponent

/**
 * Dialog to create a new ASN.1 file: it asks for the module name and the properties of the module (object
 * identifier, encoding reference, tag default, extensibility) and for the file name, which follows the module name
 * until it is changed, see [AsnFileNameSync]. Every input is a component of its own and validated while the user
 * types, so OK is only possible for a valid module name, an existing-file-free target and a valid object identifier.
 * A preview shows the text of the new file. The last chosen tag default, extensibility and extension are remembered.
 *
 * @param project The project the dialog belongs to.
 * @param directory The directory the file is created in, used to find an already existing file.
 */
class AsnNewFileDialog(project: Project, private val directory: VirtualFile?) : DialogWrapper(project) {
    /**
     * The input of the module name.
     */
    val moduleNameField = AsnModuleNameField()

    /**
     * The input of the file name.
     */
    val fileNameField = AsnFileNameField()

    /**
     * The selection of the file extension.
     */
    val extensionBox = AsnFileExtensionComboBox()

    /**
     * The input of the object identifier.
     */
    val objectIdentifierField = AsnObjectIdentifierField(project)

    /**
     * The input of the encoding reference.
     */
    val encodingReferenceField = AsnEncodingReferenceField()

    /**
     * The selection of the tag default.
     */
    val tagDefaultBox = AsnTagDefaultComboBox()

    /**
     * The switch for `EXTENSIBILITY IMPLIED`.
     */
    val extensibilityBox = AsnExtensibilityCheckBox()

    private val preview = JBTextArea(PREVIEW_ROWS, PREVIEW_COLUMNS).apply {
        isEditable = false
        font = JBUI.Fonts.create(java.awt.Font.MONOSPACED, font.size)
    }

    init {
        title = AsnBundle.message("new-file.dialog.title")
        val properties = PropertiesComponent.getInstance()
        extensionBox.value = properties.getValue(KEY_EXTENSION, "asn")
        tagDefaultBox.value = AsnTagDefault.entries.firstOrNull { it.name == properties.getValue(KEY_TAG_DEFAULT) }
        extensibilityBox.value = properties.getBoolean(KEY_EXTENSIBILITY, false)

        moduleNameField.onChange {
            fileNameField.followModuleName(it)
            refreshPreview()
        }
        fileNameField.onChange { }
        objectIdentifierField.onChange { refreshPreview() }
        encodingReferenceField.onChange { refreshPreview() }
        tagDefaultBox.addActionListener { refreshPreview() }
        extensibilityBox.addActionListener { refreshPreview() }
        init()
        refreshPreview()
    }

    /**
     * The properties of the module as entered.
     */
    fun settings(): AsnModuleSettings = AsnModuleSettings(
        moduleName = moduleNameField.value,
        objectIdentifier = objectIdentifierField.value,
        encodingReference = encodingReferenceField.value,
        tagDefault = tagDefaultBox.value,
        extensibilityImplied = extensibilityBox.value,
    )

    /**
     * The name of the file to create, with its extension.
     */
    val fileName: String get() = "${fileNameField.value}.${extensionBox.value}"

    /**
     * The text of the file to create.
     */
    val text: String get() = AsnModuleTemplate.render(settings())

    override fun createCenterPanel(): JComponent = panel {
        group(AsnBundle.message("new-file.group.module")) {
            row(AsnBundle.message("new-file.module-name")) { cell(moduleNameField).align(AlignX.FILL) }
            row(AsnBundle.message("new-file.object-identifier")) { cell(objectIdentifierField).align(AlignX.FILL) }
            row(AsnBundle.message("new-file.encoding-reference")) { cell(encodingReferenceField) }
            row(AsnBundle.message("new-file.tag-default")) { cell(tagDefaultBox) }
            row { cell(extensibilityBox) }
        }
        group(AsnBundle.message("new-file.group.file")) {
            row(AsnBundle.message("new-file.file-name")) {
                cell(fileNameField).align(AlignX.FILL)
                cell(extensionBox)
            }
        }
        group(AsnBundle.message("new-file.preview")) {
            row { cell(JBScrollPane(preview)).align(AlignX.FILL) }
        }
    }

    override fun getPreferredFocusedComponent(): JComponent = moduleNameField

    override fun doValidate(): ValidationInfo? =
        moduleNameField.validateValue()
            ?: fileNameField.validateValue(extensionBox.value, directory)
            ?: objectIdentifierField.validateValue()
            ?: encodingReferenceField.validateValue()

    override fun doOKAction() {
        val properties = PropertiesComponent.getInstance()
        properties.setValue(KEY_EXTENSION, extensionBox.value)
        properties.setValue(KEY_TAG_DEFAULT, tagDefaultBox.value?.name)
        properties.setValue(KEY_EXTENSIBILITY, extensibilityBox.value, false)
        super.doOKAction()
    }

    private fun refreshPreview() {
        preview.text = text
        preview.caretPosition = 0
    }

    private companion object {
        const val PREVIEW_ROWS = 5
        const val PREVIEW_COLUMNS = 60
        const val KEY_EXTENSION = "org.pcsoft.asn1.newfile.extension"
        const val KEY_TAG_DEFAULT = "org.pcsoft.asn1.newfile.tagDefault"
        const val KEY_EXTENSIBILITY = "org.pcsoft.asn1.newfile.extensibility"
    }
}
