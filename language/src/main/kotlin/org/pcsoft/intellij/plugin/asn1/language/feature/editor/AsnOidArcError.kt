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
 * The input of an arc an error belongs to, i.e. the box the error is shown at.
 */
enum class AsnOidArcField {
    /**
     * The name of the arc.
     */
    NAME,

    /**
     * The number of the arc.
     */
    NUMBER,
}

/**
 * An error of one arc of an object identifier.
 *
 * @property message The localized error message.
 * @property field The input of the arc that causes the error.
 */
data class AsnOidArcError(val message: String, val field: AsnOidArcField)
