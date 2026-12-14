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

import org.pcsoft.intellij.plugin.asn1.language.types.AsnTagDefault

/**
 * The properties of the module the new file dialog creates.
 *
 * @property moduleName The module reference.
 * @property objectIdentifier The arcs of the definitive object identifier without braces, empty for none.
 * @property encodingReference The encoding reference (`XER` of `XER INSTRUCTIONS`), empty for none.
 * @property tagDefault The tag default, `null` for none.
 * @property extensibilityImplied Whether `EXTENSIBILITY IMPLIED` is set.
 */
data class AsnModuleSettings(
    val moduleName: String,
    val objectIdentifier: String = "",
    val encodingReference: String = "",
    val tagDefault: AsnTagDefault? = null,
    val extensibilityImplied: Boolean = false,
)

/**
 * Creates the text of a new, empty module (ITU-T X.680 clause 13) in the order of the module header: name,
 * object identifier, `DEFINITIONS`, encoding reference, tag default, extension default, `::= BEGIN`, an empty
 * body and `END`.
 */
object AsnModuleTemplate {
    /**
     * The text of the module described by [settings]; it ends with a line break.
     */
    fun render(settings: AsnModuleSettings): String {
        val header = buildString {
            append(settings.moduleName)
            if (settings.objectIdentifier.isNotEmpty()) append(" { ").append(settings.objectIdentifier).append(" }")
            append(" DEFINITIONS")
            if (settings.encodingReference.isNotEmpty()) append(' ').append(settings.encodingReference).append(" INSTRUCTIONS")
            settings.tagDefault?.let { append(' ').append(it.phrase) }
            if (settings.extensibilityImplied) append(" EXTENSIBILITY IMPLIED")
            append(" ::= BEGIN")
        }
        return "$header\n\nEND\n"
    }
}
