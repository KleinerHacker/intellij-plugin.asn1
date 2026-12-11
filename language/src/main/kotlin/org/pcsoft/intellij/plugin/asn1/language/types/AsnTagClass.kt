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
 * The class of a tag (ITU-T X.680 (07/2002) clauses 8.1 and 30.1).
 *
 * @property keyword The keyword the class is written with inside the brackets of a tag, `null` for the
 * context-specific class, which is written without a keyword (`[0]`).
 */
enum class AsnTagClass(val keyword: String?) {
    /** Tags of the types defined by X.680 itself, e.g. `[UNIVERSAL 2]` for `INTEGER`. */
    UNIVERSAL("UNIVERSAL"),

    /** Tags unique within an application, e.g. `[APPLICATION 5]`. */
    APPLICATION("APPLICATION"),

    /** Tags that are only unique within their context, written without a class keyword, e.g. `[0]`. */
    CONTEXT_SPECIFIC(null),

    /** Tags of a private use, e.g. `[PRIVATE 1]`. */
    PRIVATE("PRIVATE"),
    ;

    /**
     * The opening of a tag of this class up to its number: `"[APPLICATION "`, or `"["` for the context-specific
     * class.
     */
    val prefix: String
        get() = if (keyword == null) "[" else "[$keyword "
}
