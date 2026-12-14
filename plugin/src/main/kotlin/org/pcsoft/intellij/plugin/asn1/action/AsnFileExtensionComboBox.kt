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

import com.intellij.openapi.ui.ComboBox

/**
 * Selection of the file extension: `asn` (default) or `asn1`.
 */
class AsnFileExtensionComboBox : ComboBox<String>(EXTENSIONS) {
    /**
     * The selected extension without the dot.
     */
    var value: String
        get() = selectedItem as? String ?: DEFAULT
        set(extension) {
            selectedItem = if (extension in EXTENSIONS) extension else DEFAULT
        }

    init {
        selectedItem = DEFAULT
    }

    /**
     * The extensions that can be selected.
     */
    companion object {
        private val EXTENSIONS = arrayOf("asn", "asn1")
        private const val DEFAULT = "asn"
    }
}
