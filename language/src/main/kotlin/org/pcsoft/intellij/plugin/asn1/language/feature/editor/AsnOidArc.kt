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
 * One arc of an object identifier as typed by the user: a [name] and/or a [number], both as text because they may
 * be incomplete or wrong while the user is typing. An arc with neither is open.
 *
 * @property name The name form, empty if none is given.
 * @property number The number form, empty if none is given.
 */
data class AsnOidArc(val name: String = "", val number: String = "") {
    /**
     * Whether the arc is still open, i.e. neither the name nor the number is given.
     */
    val isOpen: Boolean get() = name.isEmpty() && number.isEmpty()

    /**
     * The arc as written in an object identifier: `name(number)`, only the name or only the number.
     */
    val text: String
        get() = when {
            name.isNotEmpty() && number.isNotEmpty() -> "$name($number)"
            name.isNotEmpty() -> name
            else -> number
        }
}
