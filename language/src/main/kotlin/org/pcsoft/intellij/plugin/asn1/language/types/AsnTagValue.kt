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

import java.math.BigInteger

/**
 * A tag (ITU-T X.680 (07/2002) clause 8.1): its class and its number. Two types have the same tag if both are
 * equal.
 *
 * @property tagClass The class of the tag.
 * @property number The number of the tag.
 */
data class AsnTagValue(val tagClass: AsnTagClass, val number: BigInteger) {
    /**
     * The tag as it is written in ASN.1, e.g. `[0]`, `[APPLICATION 5]` or `[UNIVERSAL 2]`.
     */
    override fun toString(): String = "${tagClass.prefix}$number]"

    companion object {
        /**
         * The universal class tag of [type], or `null` if the type has no tag of its own (`CHOICE`).
         */
        fun universalOf(type: AsnBuiltinType): AsnTagValue? =
            type.universalTagNumber?.let { AsnTagValue(AsnTagClass.UNIVERSAL, BigInteger.valueOf(it.toLong())) }

        /**
         * The context-specific tag with the number [number], as assigned by automatic tagging (X.680 (07/2002)
         * clauses 24.9, 26.3 and 28.2).
         */
        fun contextSpecific(number: Int): AsnTagValue =
            AsnTagValue(AsnTagClass.CONTEXT_SPECIFIC, BigInteger.valueOf(number.toLong()))
    }
}
