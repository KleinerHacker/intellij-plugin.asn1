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
 * Input of the module name. The value is validated by [AsnNewFileValidator.moduleName] while the user types.
 */
class AsnModuleNameField : JBTextField(COLUMNS) {
    /**
     * The module name as typed, without surrounding blanks.
     */
    val value: String get() = text.trim()

    /**
     * The validation result of the current [value], `null` if it is a valid module name.
     */
    fun validateValue(): ValidationInfo? = AsnNewFileValidator.moduleName(value)?.let { ValidationInfo(it, this) }

    /**
     * Calls [listener] with the new [value] after every change.
     */
    fun onChange(listener: (String) -> Unit) = onTextChange { listener(value) }

    private companion object {
        const val COLUMNS = 24
    }
}
