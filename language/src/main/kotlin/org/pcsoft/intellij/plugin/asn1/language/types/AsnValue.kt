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

import java.math.BigDecimal

/**
 * An evaluated ASN.1 value, as needed to check it against constraints. A part of a value that cannot be evaluated is
 * `null` inside the surrounding value.
 */
sealed interface AsnValue {
    /**
     * An integer or real number, including the special real values.
     *
     * @property rank `-1` for `MINUS-INFINITY`, `0` for a finite number, `1` for `PLUS-INFINITY` and `2` for
     * `NOT-A-NUMBER`, which gives the order X.680 clause 51.4.2 defines.
     * @property value The finite number without trailing zeros, zero for the special values.
     */
    data class Numeric(val rank: Int, val value: BigDecimal) : AsnValue, Comparable<Numeric> {
        override fun compareTo(other: Numeric): Int =
            if (rank != other.rank) rank.compareTo(other.rank) else value.compareTo(other.value)

        companion object {
            /** The finite number [value]. */
            fun of(value: BigDecimal): Numeric = Numeric(0, value.stripTrailingZeros())
        }
    }

    /** A character string. */
    data class Text(val value: String) : AsnValue

    /** A boolean. */
    data class Bool(val value: Boolean) : AsnValue

    /** The value of `NULL`. */
    data object Null : AsnValue

    /** A bit or octet string literal, as its binary digits. */
    data class Bits(val digits: String) : AsnValue

    /** A bit string given as the names of its set bits. */
    data class NamedBits(val names: Set<String>) : AsnValue

    /** An object identifier, as its numbers. */
    data class Arcs(val numbers: List<String>) : AsnValue

    /** An enumeration item. */
    data class Item(val name: String) : AsnValue

    /** A `SEQUENCE` or `SET` value: the present components. */
    data class Record(val components: Map<String, AsnValue?>) : AsnValue

    /** A `CHOICE` value. */
    data class Chosen(val name: String, val value: AsnValue?) : AsnValue

    /** A `SEQUENCE OF` or `SET OF` value. */
    data class Items(val elements: List<AsnValue?>) : AsnValue
}

/**
 * The result of checking a value against a constraint.
 */
enum class AsnConstraintResult {
    /** The value is permitted. */
    SATISFIED,

    /** The value is not permitted by the extension root, but the constraint is extensible. */
    OUTSIDE_ROOT,

    /** The value is not permitted. */
    VIOLATED,

    /** It cannot be decided, e.g. because a part cannot be evaluated. */
    UNKNOWN,
    ;

    /** The result of the union of two element sets. */
    infix fun or(other: AsnConstraintResult): AsnConstraintResult = when {
        this == SATISFIED || other == SATISFIED -> SATISFIED
        this == UNKNOWN || other == UNKNOWN -> UNKNOWN
        this == OUTSIDE_ROOT || other == OUTSIDE_ROOT -> OUTSIDE_ROOT
        else -> VIOLATED
    }

    /** The result of the intersection of two element sets, also of two serially applied constraints. */
    infix fun and(other: AsnConstraintResult): AsnConstraintResult = when {
        this == VIOLATED || other == VIOLATED -> VIOLATED
        this == OUTSIDE_ROOT || other == OUTSIDE_ROOT -> OUTSIDE_ROOT
        this == UNKNOWN || other == UNKNOWN -> UNKNOWN
        else -> SATISFIED
    }

    /** The result for the complement of an element set (`EXCEPT`). */
    fun negate(): AsnConstraintResult = when (this) {
        SATISFIED -> VIOLATED
        VIOLATED, OUTSIDE_ROOT -> SATISFIED
        UNKNOWN -> UNKNOWN
    }

    companion object {
        /** [SATISFIED] if [permitted], otherwise [VIOLATED]. */
        fun of(permitted: Boolean): AsnConstraintResult = if (permitted) SATISFIED else VIOLATED
    }
}
