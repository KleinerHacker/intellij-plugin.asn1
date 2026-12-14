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

import com.intellij.openapi.ui.ValidationInfo
import com.intellij.ui.components.JBTextField

/**
 * Input of the file name without extension. It follows the module name as long as both are equal, see
 * [AsnFileNameSync].
 */
class AsnFileNameField : JBTextField(COLUMNS) {
    private val sync = AsnFileNameSync()

    init {
        onTextChange { sync.fileNameChanged(text) }
    }

    /**
     * The file name as typed, without surrounding blanks and without extension.
     */
    val value: String get() = text.trim()

    /**
     * Informs the field about the new module name [name]; the field takes it over if it follows the module name.
     */
    fun followModuleName(name: String) {
        val next = sync.moduleNameChanged(name)
        if (next != text) text = next
    }

    /**
     * The validation result of the file name with the extension [extension], `null` if the file can be created.
     * [directoryFile] is the directory to create it in, used to find an existing file of that name.
     */
    fun validateValue(extension: String, directoryFile: com.intellij.openapi.vfs.VirtualFile?): ValidationInfo? {
        val fullName = "$value.$extension"
        val message = if (value.isEmpty()) AsnNewFileValidator.fileName("")
        else AsnNewFileValidator.fileName(fullName) ?: AsnNewFileValidator.fileExists(directoryFile, fullName)
        return message?.let { ValidationInfo(it, this) }
    }

    /**
     * Calls [listener] after every change of the text.
     */
    fun onChange(listener: () -> Unit) = onTextChange(listener)

    private companion object {
        const val COLUMNS = 24
    }
}
