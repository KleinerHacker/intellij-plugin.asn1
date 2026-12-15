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

import com.intellij.ui.components.JBCheckBox

/**
 * Switch for `EXTENSIBILITY IMPLIED` of the module header. It is independent of the tag default.
 */
class AsnExtensibilityCheckBox : JBCheckBox("EXTENSIBILITY IMPLIED") {
    /**
     * Whether `EXTENSIBILITY IMPLIED` is set.
     */
    var value: Boolean
        get() = isSelected
        set(selected) {
            isSelected = selected
        }
}
