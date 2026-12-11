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

package org.pcsoft.intellij.plugin.asn1.language.parser.psi

import com.intellij.psi.PsiElement
import org.pcsoft.intellij.plugin.asn1.language.types.AsnTagMode

/**
 * The context-specific tag automatic tagging (ITU-T X.680 (07/2002) clauses 24.2 and 28.2) gives a component, which
 * is not written in the text.
 *
 * @property number The number of the tag, the position of the component in its list.
 * @property typeNotation The type of the component the tag is put in front of.
 * @property mode The mode of the tag, see [AsnTagSupport.automaticModeOf].
 */
data class AsnAutomaticTag(val number: Int, val typeNotation: PsiElement, val mode: AsnTagMode) {
    /**
     * The tag as it would be written, e.g. `[0] IMPLICIT`.
     */
    val text: String
        get() = "[$number] ${mode.keyword}"
}
