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

/**
 * How a list between braces is laid out: the components of a structure, the items of an enumeration, the named bits, the
 * arcs of an object identifier value, the entries of a value or of a `WITH COMPONENTS` constraint. Which lists there are
 * is decided by [AsnListGroup], every group has its own choice.
 *
 * "Wrapped" always means the whole list: `{` ends its line, every element stands in a line of its own, indented, and `}`
 * starts a line. Single elements are never wrapped alone.
 *
 * @property id The value stored in the code style settings; never change it, it is persisted.
 * @property textKey The key of the label in the `AsnBundle`.
 */
enum class AsnListWrap(val id: Int, val textKey: String) {
    /**
     * The whole list stays in one line, whatever its length: `{ a INTEGER, b INTEGER }`.
     */
    SINGLE_LINE(0, "codestyle.list-wrap.single-line"),

    /**
     * The list is wrapped if it does not fit into the right margin, otherwise it stays in one line.
     */
    WRAP_IF_LONG(1, "codestyle.list-wrap.wrap-if-long"),

    /**
     * The list is wrapped if it has more elements than the number set for its group, otherwise it stays in one line.
     */
    WRAP_ABOVE_COUNT(2, "codestyle.list-wrap.wrap-above-count"),

    /**
     * The list is always wrapped, as soon as it has an element; an empty list stays `{ }`.
     */
    ALWAYS_WRAPPED(3, "codestyle.list-wrap.always-wrapped");

    /**
     * Lookup of the option by its stored value.
     */
    companion object {
        /**
         * The option stored as [id]; [fallback] for an unknown value, e.g. from a damaged settings file.
         */
        fun of(id: Int, fallback: AsnListWrap): AsnListWrap = entries.firstOrNull { it.id == id } ?: fallback
    }
}

/**
 * The part of the code style page a group of lists is shown in.
 *
 * @property textKey The key of the title in the `AsnBundle`.
 */
enum class AsnListSection(val textKey: String) {
    /**
     * The lists of a type notation: `SEQUENCE { ... }`, `ENUMERATED { ... }`, `BIT STRING { ... }`.
     */
    TYPES("codestyle.list-section.types"),

    /**
     * The lists of a value: `{ a 1, b 2 }`, `{ urgent, active }`, `{ iso(1) 3 }`.
     */
    VALUES("codestyle.list-section.values"),

    /**
     * The lists of a constraint: `WITH COMPONENTS { ... }`.
     */
    CONSTRAINTS("codestyle.list-section.constraints"),

    /**
     * The lists of an information object class: `WITH SYNTAX { ... }`.
     */
    CLASSES("codestyle.list-section.classes"),

    /**
     * The body of an information object: `{ &code 1, &name "x" }` and `{ CODE 1 NAME "x" }`, and the body of an
     * information object set: `{ read | write }`.
     */
    OBJECTS("codestyle.list-section.objects"),
}

/**
 * The kinds of lists between braces that are set independently of each other, each with its [AsnListWrap], the number
 * of elements for [AsnListWrap.WRAP_ABOVE_COUNT] and the defaults of both.
 *
 * Values of `ENUMERATED` (a name) and `CHOICE` (`name: value`) are no lists, so they have no group. A value behind
 * `DEFAULT` belongs to the group of its own kind, as it does behind `::=`.
 *
 * @property section The part of the code style page the group is shown in.
 * @property textKey The key of the title in the `AsnBundle`.
 * @property defaultWrap The layout the group has by default.
 * @property defaultCount The number of elements the group has by default, the list is wrapped above it.
 */
enum class AsnListGroup(
    val section: AsnListSection,
    val textKey: String,
    val defaultWrap: AsnListWrap,
    val defaultCount: Int,
) {
    /**
     * The components of the type notation `SEQUENCE`, `SET` and `CHOICE`.
     */
    STRUCTURE_TYPE(AsnListSection.TYPES, "codestyle.list-group.structure-type", AsnListWrap.ALWAYS_WRAPPED, 3),

    /**
     * The items of the type notation `ENUMERATED`.
     */
    ENUMERATED_TYPE(AsnListSection.TYPES, "codestyle.list-group.enumerated-type", AsnListWrap.WRAP_ABOVE_COUNT, 3),

    /**
     * The named bits of the type notation `BIT STRING`.
     */
    BIT_STRING_TYPE(AsnListSection.TYPES, "codestyle.list-group.bit-string-type", AsnListWrap.WRAP_ABOVE_COUNT, 3),

    /**
     * The fields of the information object class `CLASS { &code INTEGER, &Argument }`.
     */
    CLASS_TYPE(AsnListSection.TYPES, "codestyle.list-group.class-type", AsnListWrap.ALWAYS_WRAPPED, 3),

    /**
     * The values of a `SEQUENCE` or `SET` (`{ a 1, b 2 }`) and of a `SEQUENCE OF` or `SET OF` (`{ 1, 2 }`).
     */
    STRUCTURE_VALUE(AsnListSection.VALUES, "codestyle.list-group.structure-value", AsnListWrap.ALWAYS_WRAPPED, 3),

    /**
     * The values of a `BIT STRING` given as its named bits (`{ urgent, active }`).
     */
    BIT_STRING_VALUE(AsnListSection.VALUES, "codestyle.list-group.bit-string-value", AsnListWrap.WRAP_ABOVE_COUNT, 3),

    /**
     * The values of an `OBJECT IDENTIFIER` (`{ iso(1) member-body(2) }`), not the one of the module header.
     */
    OID_VALUE(AsnListSection.VALUES, "codestyle.list-group.oid-value", AsnListWrap.SINGLE_LINE, 3),

    /**
     * The list of a `WITH COMPONENTS { ... }` constraint.
     */
    WITH_COMPONENTS(AsnListSection.CONSTRAINTS, "codestyle.list-group.with-components", AsnListWrap.SINGLE_LINE, 1),

    /**
     * The list of the `WITH SYNTAX { CODE &code [ARGUMENT &Argument] }` of an information object class; the number
     * of elements is the number of its phrases (a phrase is a clause ending in a field or an optional group).
     */
    WITH_SYNTAX(AsnListSection.CLASSES, "codestyle.list-group.with-syntax", AsnListWrap.ALWAYS_WRAPPED, 3),

    /**
     * The body of an information object in the raw notation (`{ &code 1, &name "x" }`); the number of elements is the
     * number of its settings. Wrapped by default: every setting in a line of its own.
     */
    OBJECT_RAW(AsnListSection.OBJECTS, "codestyle.list-group.object-raw", AsnListWrap.ALWAYS_WRAPPED, 3),

    /**
     * The body of an information object in the notation of `WITH SYNTAX` (`{ CODE 1 NAME "x" }`); the number of
     * elements is the number of its phrases (the words and values up to the next word of the class's syntax). In one line
     * by default, as long as it fits.
     */
    OBJECT_SYNTAX(AsnListSection.OBJECTS, "codestyle.list-group.object-syntax", AsnListWrap.WRAP_IF_LONG, 3),

    /**
     * The body of an information object set (`{ read | write ^ allowed, ... }`); the number of elements is the number of
     * its operands (objects, sets, groups and inline objects, no operators and no extension marker). In one line by
     * default, as long as it fits.
     */
    OBJECT_SET(AsnListSection.OBJECTS, "codestyle.list-group.object-set", AsnListWrap.WRAP_IF_LONG, 3),
}
