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

package org.pcsoft.intellij.plugin.asn1.language.types

/**
 * The kinds of constraints (ITU-T X.680 clause 51, X.682 clauses 9 and 11) and the types each of them may be applied
 * to (X.680 tables 11 and 12). Every kind is accepted by the parser behind every type; this decides what the
 * annotator reports and what the completion offers.
 *
 * @property label The notation of the kind as it is named in messages.
 */
enum class AsnConstraintKind(val label: String) {
    SINGLE_VALUE("single value"),
    CONTAINED_SUBTYPE("contained subtype"),
    VALUE_RANGE("value range"),
    SIZE("SIZE"),
    PERMITTED_ALPHABET("FROM"),
    PATTERN("PATTERN"),
    SINGLE_INNER("WITH COMPONENT"),
    MULTIPLE_INNER("WITH COMPONENTS"),
    SETTINGS("SETTINGS"),
    CONTENTS("CONTAINING/ENCODED BY"),
    USER_DEFINED("CONSTRAINED BY"),
    ;

    /**
     * Whether a constraint of this kind may be applied to [type]; [inAlphabet] tells whether it stands inside a
     * permitted alphabet (`FROM`), which only allows a few kinds (X.680 clause 51.7.3).
     */
    fun appliesTo(type: AsnBuiltinType, inAlphabet: Boolean = false): Boolean {
        if (inAlphabet) {
            return this == SINGLE_VALUE || this == CONTAINED_SUBTYPE || this == VALUE_RANGE || this == SIZE
        }
        return when (this) {
            SINGLE_VALUE, USER_DEFINED -> true
            CONTAINED_SUBTYPE -> type !in setOf(
                AsnBuiltinType.EXTERNAL, AsnBuiltinType.EMBEDDED_PDV, AsnBuiltinType.CHARACTER_STRING,
            )

            VALUE_RANGE -> type == AsnBuiltinType.INTEGER || type == AsnBuiltinType.REAL || type.isTimeType
            SIZE -> type.isRestrictedString || type.isCollection || type in setOf(
                AsnBuiltinType.BIT_STRING, AsnBuiltinType.OCTET_STRING, AsnBuiltinType.CHARACTER_STRING,
                AsnBuiltinType.OBJECT_DESCRIPTOR,
            )

            PERMITTED_ALPHABET -> type.isRestrictedString || type == AsnBuiltinType.OBJECT_DESCRIPTOR
            PATTERN -> type.isRestrictedString
            SINGLE_INNER -> type.isCollection
            // Of the time types only durations have inner types (table 12), which TIME and DURATION may be.
            MULTIPLE_INNER -> type in setOf(
                AsnBuiltinType.TIME, AsnBuiltinType.DURATION, AsnBuiltinType.SEQUENCE, AsnBuiltinType.SET,
                AsnBuiltinType.CHOICE, AsnBuiltinType.REAL, AsnBuiltinType.EXTERNAL, AsnBuiltinType.EMBEDDED_PDV,
                AsnBuiltinType.CHARACTER_STRING,
            )

            SETTINGS -> type.isTimeType
            CONTENTS -> type == AsnBuiltinType.BIT_STRING || type == AsnBuiltinType.OCTET_STRING
        }
    }
}
