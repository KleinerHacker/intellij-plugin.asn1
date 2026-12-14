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
import com.intellij.ui.CollectionComboBoxModel
import com.intellij.ui.SimpleListCellRenderer
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.types.AsnTagDefault

/**
 * Selection of the tag default of the module. It is a single choice: `EXPLICIT TAGS`, `IMPLICIT TAGS` and
 * `AUTOMATIC TAGS` exclude each other (ITU-T X.680 clause 13.1), or none of them (an entry for "none").
 */
class AsnTagDefaultComboBox : ComboBox<AsnTagDefault?>(CollectionComboBoxModel(listOf<AsnTagDefault?>(null) + AsnTagDefault.entries)) {
    init {
        val none = AsnBundle.message("new-file.tag-default.none")
        renderer = SimpleListCellRenderer.create(none) { value: AsnTagDefault? -> value?.phrase ?: none }
    }

    /**
     * The selected tag default, `null` if none is selected.
     */
    var value: AsnTagDefault?
        get() = selectedItem as? AsnTagDefault
        set(tagDefault) {
            selectedItem = tagDefault
        }
}
