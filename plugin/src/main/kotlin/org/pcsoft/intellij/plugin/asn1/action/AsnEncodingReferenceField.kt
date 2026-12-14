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
import org.pcsoft.intellij.plugin.asn1.AsnBundle

/**
 * Optional input of the encoding reference of the module header (the `XER` of `XER INSTRUCTIONS`); only the name is
 * typed. The value is validated by [AsnNewFileValidator.encodingReference].
 */
class AsnEncodingReferenceField : JBTextField(COLUMNS) {
    init {
        emptyText.setText(AsnBundle.message("new-file.encoding-reference.hint"))
    }

    /**
     * The encoding reference as typed, without surrounding blanks, empty for none.
     */
    val value: String get() = text.trim()

    /**
     * The validation result of the current [value], `null` if it is valid or empty.
     */
    fun validateValue(): ValidationInfo? = AsnNewFileValidator.encodingReference(value)?.let { ValidationInfo(it, this) }

    /**
     * Calls [listener] after every change of the text.
     */
    fun onChange(listener: () -> Unit) = onTextChange(listener)

    private companion object {
        const val COLUMNS = 12
    }
}
