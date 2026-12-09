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

package org.pcsoft.intellij.plugin.asn1.language.settings

/**
 * How the object identifier of the module header is laid out.
 *
 * @property id The value stored in the code style settings; never change it, it is persisted.
 * @property textKey The key of the label in the `AsnBundle`.
 */
enum class AsnOidWrap(val id: Int, val textKey: String) {
    /**
     * The whole object identifier stays in one line: `{ iso(1) identified-organization(3) dod 6 }`.
     */
    SINGLE_LINE(0, "codestyle.oid-wrap.single-line"),

    /**
     * The braces stand in a line of their own, every component in a line of its own between them.
     */
    WRAPPED(1, "codestyle.oid-wrap.wrapped");

    /**
     * Lookup of the option by its stored value.
     */
    companion object {
        /**
         * The option stored as [id]; the default [SINGLE_LINE] for an unknown value, e.g. from a damaged settings file.
         */
        fun of(id: Int): AsnOidWrap = entries.firstOrNull { it.id == id } ?: SINGLE_LINE
    }
}

/**
 * How the elements behind `DEFINITIONS` (encoding reference, tag default, extension default) are laid out.
 *
 * @property id The value stored in the code style settings; never change it, it is persisted.
 * @property textKey The key of the label in the `AsnBundle`.
 */
enum class AsnDefinitionsWrap(val id: Int, val textKey: String) {
    /**
     * `DEFINITIONS` and all its elements always stand in one line.
     */
    SINGLE_LINE(0, "codestyle.definitions-wrap.single-line"),

    /**
     * One line if at most one element is set (e.g. only `AUTOMATIC TAGS`), otherwise wrapped.
     */
    SINGLE_LINE_IF_ONE(1, "codestyle.definitions-wrap.single-line-if-one"),

    /**
     * `DEFINITIONS` and every element stand in a line of their own, as soon as there is at least one element.
     */
    ALWAYS_WRAPPED(2, "codestyle.definitions-wrap.always-wrapped");

    /**
     * Lookup of the option by its stored value.
     */
    companion object {
        /**
         * The option stored as [id]; the default [SINGLE_LINE_IF_ONE] for an unknown value.
         */
        fun of(id: Int): AsnDefinitionsWrap = entries.firstOrNull { it.id == id } ?: SINGLE_LINE_IF_ONE
    }
}

/**
 * Where `BEGIN` stands in relation to the `::=` of the module header.
 *
 * @property id The value stored in the code style settings; never change it, it is persisted.
 * @property textKey The key of the label in the `AsnBundle`.
 */
enum class AsnBeginWrap(val id: Int, val textKey: String) {
    /**
     * `BEGIN` stands in the same line as `::=`.
     */
    SAME_LINE(0, "codestyle.begin-wrap.same-line"),

    /**
     * `BEGIN` stands in a line of its own, behind `::=`.
     */
    NEW_LINE(1, "codestyle.begin-wrap.new-line");

    /**
     * Lookup of the option by its stored value.
     */
    companion object {
        /**
         * The option stored as [id]; the default [SAME_LINE] for an unknown value.
         */
        fun of(id: Int): AsnBeginWrap = entries.firstOrNull { it.id == id } ?: SAME_LINE
    }
}
