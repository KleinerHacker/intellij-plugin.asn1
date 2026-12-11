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
 * Whether a tag replaces the tag of the type behind it or is added in front of it (ITU-T X.680
 * (07/2002) clause 30.5).
 *
 * @property keyword The keyword the mode is written with behind the tag.
 */
enum class AsnTagMode(val keyword: String) {
    /** The tag is added in front of the tag of the type behind it. */
    EXPLICIT("EXPLICIT"),

    /** The tag replaces the tag of the type behind it. */
    IMPLICIT("IMPLICIT"),
    ;

    /**
     * The other mode.
     */
    val opposite: AsnTagMode
        get() = if (this == EXPLICIT) IMPLICIT else EXPLICIT
}
