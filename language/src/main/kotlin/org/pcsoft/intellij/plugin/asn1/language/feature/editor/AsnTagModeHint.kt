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

package org.pcsoft.intellij.plugin.asn1.language.feature.editor

import com.intellij.psi.PsiElement

/**
 * One inlay hint of [AsnTagModeInlayHintsProvider].
 *
 * @property option The option of the provider that shows the hint, e.g. [AsnTagModeInlayHintsProvider.OPTION_WRITTEN].
 * @property offset The offset in the document the hint is shown at.
 * @property relatedToPrevious Whether the hint belongs to the text in front of [offset] (behind `]` or `DEFINITIONS`)
 *   rather than to the text behind it (a component type).
 * @property text The text of the hint, e.g. `EXPLICIT` or `[0] IMPLICIT`.
 * @property tooltip The tooltip of the hint.
 * @property clickTarget The element a click on the hint offers the intentions of, `null` if the hint is not clickable.
 */
data class AsnTagModeHint(
    val option: String,
    val offset: Int,
    val relatedToPrevious: Boolean,
    val text: String,
    val tooltip: String,
    val clickTarget: PsiElement?,
)
