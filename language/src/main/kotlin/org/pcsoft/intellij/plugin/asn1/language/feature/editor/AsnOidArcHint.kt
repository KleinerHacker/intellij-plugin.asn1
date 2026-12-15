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

/**
 * One inlay hint of [AsnOidArcInlayHintsProvider].
 *
 * @property offset The offset in the document the hint is shown at.
 * @property relatedToPrevious Whether the hint belongs to the text in front of [offset] (the name or the number of the
 *   arc it completes) rather than to the text behind it (the number a name is put in front of).
 * @property text The text of the hint, e.g. `(1)`, `iso(` or `)`.
 * @property tooltip The tooltip of the hint.
 */
data class AsnOidArcHint(
    val offset: Int,
    val relatedToPrevious: Boolean,
    val text: String,
    val tooltip: String,
)
