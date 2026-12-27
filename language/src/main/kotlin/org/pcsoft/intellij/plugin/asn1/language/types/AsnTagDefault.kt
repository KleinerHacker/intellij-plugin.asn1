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
 * The tag default of a module header (ITU-T X.680 (07/2002) clause 12.1, `TagDefault`). A module without a tag
 * default is treated as [EXPLICIT] (clause 12.2).
 *
 * @property phrase The text of the tag default in the module header, e.g. `"AUTOMATIC TAGS"`.
 */
enum class AsnTagDefault(val phrase: String) {
    /** `EXPLICIT TAGS`: a tag without `IMPLICIT`/`EXPLICIT` is explicit. */
    EXPLICIT("EXPLICIT TAGS"),

    /** `IMPLICIT TAGS`: a tag without `IMPLICIT`/`EXPLICIT` is implicit, except in front of an untagged `CHOICE`. */
    IMPLICIT("IMPLICIT TAGS"),

    /** `AUTOMATIC TAGS`: like [IMPLICIT], and the components of untagged component lists are tagged automatically. */
    AUTOMATIC("AUTOMATIC TAGS"),
    ;

    /**
     * The mode a tag without `IMPLICIT`/`EXPLICIT` has under this default (X.680 (07/2002) clause 30.6), in front
     * of a type that can only be tagged explicitly ([explicitOnly]: an untagged `CHOICE` or open type) or not.
     */
    fun impliedMode(explicitOnly: Boolean): AsnTagMode =
        if (this == EXPLICIT || explicitOnly) AsnTagMode.EXPLICIT else AsnTagMode.IMPLICIT

    companion object {
        /**
         * The default that applies to a module with the written tag default [written], `null` if it has none.
         */
        fun effective(written: AsnTagDefault?): AsnTagDefault = written ?: EXPLICIT
    }
}
