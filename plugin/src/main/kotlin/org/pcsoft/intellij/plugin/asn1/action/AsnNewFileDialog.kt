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
import com.intellij.openapi.editor.EditorFactory
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.openapi.ui.ValidationInfo
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.ui.EditorTextField
import com.intellij.ui.dsl.builder.AlignX
import com.intellij.ui.dsl.builder.panel
import com.intellij.util.ui.JBUI
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType
import org.pcsoft.intellij.plugin.asn1.language.types.AsnTagDefault
import javax.swing.JComponent

/**
 * Dialog to create a new ASN.1 file: it asks for the module name and the properties of the module (object
 * identifier, encoding reference, tag default, extensibility) and for the file name, which follows the module name
 * until it is changed, see [AsnFileNameSync]. Every input is a component of its own. Every error is shown directly
 * at the box it belongs to, for all inputs at once, and is checked again after every change, so typing corrects it;
 * OK is only possible for a valid module name, an existing-file-free target, a valid object identifier and a valid
 * encoding reference. A syntax highlighted preview shows the text of the new file. The last chosen tag default,
 * extensibility and extension are remembered.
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

    /**
     * The read-only preview of the text of the new file, highlighted like an ASN.1 file in the editor.
     */
    val previewField = EditorTextField(EditorFactory.getInstance().createDocument(""), project, AsnFileType, true, false).apply {
        setFontInheritedFromLAF(false)
        addSettingsProvider { editor ->
            editor.setVerticalScrollbarVisible(true)
            editor.setHorizontalScrollbarVisible(true)
        }
        preferredSize = JBUI.size(PREVIEW_WIDTH, PREVIEW_HEIGHT)
    }

    private var ready = false

    init {
        title = AsnBundle.message("new-file.dialog.title")
        val properties = PropertiesComponent.getInstance()
        extensionBox.value = properties.getValue(KEY_EXTENSION, "asn")
        tagDefaultBox.value = AsnTagDefault.entries.firstOrNull { it.name == properties.getValue(KEY_TAG_DEFAULT) }
        extensibilityBox.value = properties.getBoolean(KEY_EXTENSIBILITY, false)

        moduleNameField.onChange {
            fileNameField.followModuleName(it)
            refreshPreview()
            validateAgain()
        }
        fileNameField.onChange { validateAgain() }
        extensionBox.addActionListener { validateAgain() }
        objectIdentifierField.onChange {
            refreshPreview()
            validateAgain()
        }
        encodingReferenceField.onChange {
            refreshPreview()
            validateAgain()
        }
        tagDefaultBox.addActionListener { refreshPreview() }
        extensibilityBox.addActionListener { refreshPreview() }
        init()
        ready = true
        refreshPreview()
        validateAgain()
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

    /**
     * Every error of the input, each one attached to the box it is shown at; empty if the input is valid.
     */
    fun validationInfos(): List<ValidationInfo> = doValidateAll()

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
            row { cell(previewField).align(AlignX.FILL) }
        }
    }

    override fun getPreferredFocusedComponent(): JComponent = moduleNameField

    override fun doValidateAll(): List<ValidationInfo> = listOfNotNull(
        moduleNameField.validateValue(),
        fileNameField.validateValue(extensionBox.value, directory),
        objectIdentifierField.validateValue(),
        encodingReferenceField.validateValue(),
    )

    override fun doOKAction() {
        val properties = PropertiesComponent.getInstance()
        properties.setValue(KEY_EXTENSION, extensionBox.value)
        properties.setValue(KEY_TAG_DEFAULT, tagDefaultBox.value?.name)
        properties.setValue(KEY_EXTENSIBILITY, extensibilityBox.value, false)
        super.doOKAction()
    }

    private fun refreshPreview() {
        if (ready) previewField.text = text
    }

    /**
     * Checks the input again, so a typed correction removes the error at its box and a new error shows up at once.
     */
    private fun validateAgain() {
        if (ready && !isDisposed) initValidation()
    }

    private companion object {
        const val PREVIEW_WIDTH = 520
        const val PREVIEW_HEIGHT = 120
        const val KEY_EXTENSION = "org.pcsoft.asn1.newfile.extension"
        const val KEY_TAG_DEFAULT = "org.pcsoft.asn1.newfile.tagDefault"
        const val KEY_EXTENSIBILITY = "org.pcsoft.asn1.newfile.extensibility"
    }
}
