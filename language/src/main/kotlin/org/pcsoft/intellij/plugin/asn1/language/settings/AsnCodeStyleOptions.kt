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
 * Where the object identifier of the module header stands: in the line of the module name or in a line of its own.
 *
 * @property id The value stored in the code style settings; never change it, it is persisted.
 * @property textKey The key of the label in the `AsnBundle`.
 */
enum class AsnOidPosition(val id: Int, val textKey: String) {
    /**
     * The object identifier stands in the line of the module name: `Module { iso(1) 3 }`.
     */
    SAME_LINE(0, "codestyle.oid-position.same-line"),

    /**
     * The object identifier stands in a line of its own, without indent, below the module name.
     */
    NEW_LINE(1, "codestyle.oid-position.new-line");

    /**
     * Lookup of the option by its stored value.
     */
    companion object {
        /**
         * The option stored as [id]; the default [SAME_LINE] for an unknown value.
         */
        fun of(id: Int): AsnOidPosition = entries.firstOrNull { it.id == id } ?: SAME_LINE
    }
}

/**
 * How the object identifier of the module header is laid out, wherever it stands (see [AsnOidPosition]).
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
     * Every component stands in a line of its own, indented, between the braces.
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
 * Where `DEFINITIONS` stands in relation to the module definition (the module name with its object identifier).
 *
 * @property id The value stored in the code style settings; never change it, it is persisted.
 * @property textKey The key of the label in the `AsnBundle`.
 */
enum class AsnDefinitionsPosition(val id: Int, val textKey: String) {
    /**
     * `DEFINITIONS` stands in the line of the module definition: `M { iso(1) 3 } DEFINITIONS`.
     */
    SAME_LINE(0, "codestyle.definitions-position.same-line"),

    /**
     * `DEFINITIONS` stands in a line of its own, without indent.
     */
    NEW_LINE(1, "codestyle.definitions-position.new-line");

    /**
     * Lookup of the option by its stored value.
     */
    companion object {
        /**
         * The option stored as [id]; the default [NEW_LINE] for an unknown value.
         */
        fun of(id: Int): AsnDefinitionsPosition = entries.firstOrNull { it.id == id } ?: NEW_LINE
    }
}

/**
 * How the elements behind `DEFINITIONS` (encoding reference, tag default, extension default) are laid out, up to
 * the `::=`. Where `DEFINITIONS` itself stands is decided by [AsnDefinitionsPosition].
 *
 * @property id The value stored in the code style settings; never change it, it is persisted.
 * @property textKey The key of the label in the `AsnBundle`.
 */
enum class AsnDefinitionsWrap(val id: Int, val textKey: String) {
    /**
     * The elements always stand in the line of `DEFINITIONS`, whatever their number.
     */
    SINGLE_LINE(0, "codestyle.definitions-wrap.single-line"),

    /**
     * In the line of `DEFINITIONS` if at most one element is set (e.g. only `AUTOMATIC TAGS`), otherwise wrapped.
     */
    SINGLE_LINE_IF_ONE(1, "codestyle.definitions-wrap.single-line-if-one"),

    /**
     * Every element stands in a line of its own (indented), as soon as there is at least one element.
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
 * Where the `::=` of the module header stands: in a line of its own or behind the part in front of it (the last
 * element behind `DEFINITIONS` or `DEFINITIONS` itself). It does not depend on how the elements are laid out.
 *
 * @property id The value stored in the code style settings; never change it, it is persisted.
 * @property textKey The key of the label in the `AsnBundle`.
 */
enum class AsnAssignPosition(val id: Int, val textKey: String) {
    /**
     * `::=` stands in the line of the part in front of it: `DEFINITIONS AUTOMATIC TAGS ::= BEGIN`.
     */
    SAME_LINE(0, "codestyle.assign-position.same-line"),

    /**
     * `::=` stands in a line of its own, without indent.
     */
    NEW_LINE(1, "codestyle.assign-position.new-line");

    /**
     * Lookup of the option by its stored value.
     */
    companion object {
        /**
         * The option stored as [id]; the default [NEW_LINE] for an unknown value.
         */
        fun of(id: Int): AsnAssignPosition = entries.firstOrNull { it.id == id } ?: NEW_LINE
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
