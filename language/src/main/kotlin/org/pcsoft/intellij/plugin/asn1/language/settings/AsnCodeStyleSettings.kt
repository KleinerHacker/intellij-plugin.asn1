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

import com.intellij.psi.codeStyle.CodeStyleSettings
import com.intellij.psi.codeStyle.CustomCodeStyleSettings

/**
 * The ASN.1 specific code style settings, shown under Settings > Editor > Code Style > ASN.1. The indent options
 * (indent, continuation indent, tabs), the space within braces and within parentheses and the space around comma and
 * colon are the standard ones of the IDE; ITU-T X.680 does not prescribe any layout, the defaults here are the layout
 * of the plugin.
 *
 * The fields are persisted by name through reflection, so they are public, mutable and of a simple type (the choices
 * as the `id` of their option, see [AsnOidPosition], [AsnOidWrap], [AsnDefinitionsPosition], [AsnDefinitionsWrap],
 * [AsnAssignPosition], [AsnBeginWrap] and [AsnListWrap]).
 *
 * The layout of the lists between braces is stored per [AsnListGroup], in two fields each: the [AsnListWrap] (for
 * example [STRUCTURE_TYPE_WRAP]) and the number of elements above which a list is wrapped (for example
 * [STRUCTURE_TYPE_WRAP_COUNT]); [listWrap] and [listWrapCount] read them by group. Whether the elements of a wrapped
 * list are aligned in columns is stored for five sets of groups ([ALIGN_STRUCTURES], [ALIGN_CLASSES],
 * [ALIGN_OBJECT_RAW], [ALIGN_OBJECT_SYNTAX] and [ALIGN_WITH_COMPONENTS]); [alignInColumns] reads it by group.
 *
 * The body of an information object has the two groups [AsnListGroup.OBJECT_RAW] (raw notation, `{ &code 1 }`) and
 * [AsnListGroup.OBJECT_SYNTAX] (notation of `WITH SYNTAX`, `{ CODE 1 }`), which have the same options, set apart from
 * each other: the layout of the body, the layout of one phrase ([objectPhraseWrap], [objectPhraseWrapCount]) and the
 * alignment in columns.
 */
class AsnCodeStyleSettings(container: CodeStyleSettings) : CustomCodeStyleSettings(TAG, container) {
    /**
     * The stored [AsnOidPosition] of the object identifier in the module header.
     */
    @JvmField
    var OID_POSITION: Int = AsnOidPosition.SAME_LINE.id

    /**
     * The stored [AsnOidWrap] of the object identifier in the module header.
     */
    @JvmField
    var OID_WRAP: Int = AsnOidWrap.SINGLE_LINE.id

    /**
     * The stored [AsnDefinitionsPosition] of `DEFINITIONS`.
     */
    @JvmField
    var DEFINITIONS_POSITION: Int = AsnDefinitionsPosition.NEW_LINE.id

    /**
     * The stored [AsnDefinitionsWrap] of the elements behind `DEFINITIONS`.
     */
    @JvmField
    var DEFINITIONS_WRAP: Int = AsnDefinitionsWrap.SINGLE_LINE_IF_ONE.id

    /**
     * The stored [AsnAssignPosition] of the `::=` of the module header.
     */
    @JvmField
    var ASSIGN_POSITION: Int = AsnAssignPosition.NEW_LINE.id

    /**
     * The stored [AsnBeginWrap] of `BEGIN`.
     */
    @JvmField
    var BEGIN_WRAP: Int = AsnBeginWrap.SAME_LINE.id

    /**
     * The number of blank lines between `BEGIN` and the first line of the module body, from 0 to [MAX_BLANK_LINES].
     */
    @JvmField
    var BLANK_LINES_AFTER_BEGIN: Int = 1

    /**
     * The number of blank lines between the last line of the module body and `END`, from 0 to [MAX_BLANK_LINES].
     */
    @JvmField
    var BLANK_LINES_BEFORE_END: Int = 1

    /**
     * Whether more blank lines than [BLANK_LINES_AFTER_BEGIN] behind `BEGIN` and than [BLANK_LINES_BEFORE_END] in front
     * of `END` and than set around a declaration of a structure are kept (the number set is the minimum) or removed (the
     * number set is exact).
     */
    @JvmField
    var KEEP_EXTRA_BLANK_LINES: Boolean = true

    /**
     * The stored [AsnListWrap] of the components of `SEQUENCE`, `SET` and `CHOICE` ([AsnListGroup.STRUCTURE_TYPE]).
     */
    @JvmField
    var STRUCTURE_TYPE_WRAP: Int = AsnListGroup.STRUCTURE_TYPE.defaultWrap.id

    /**
     * The number of elements of [AsnListGroup.STRUCTURE_TYPE] above which a list is wrapped, if [STRUCTURE_TYPE_WRAP] says so.
     */
    @JvmField
    var STRUCTURE_TYPE_WRAP_COUNT: Int = AsnListGroup.STRUCTURE_TYPE.defaultCount

    /**
     * The stored [AsnListWrap] of the items of `ENUMERATED` ([AsnListGroup.ENUMERATED_TYPE]).
     */
    @JvmField
    var ENUMERATED_TYPE_WRAP: Int = AsnListGroup.ENUMERATED_TYPE.defaultWrap.id

    /**
     * The number of elements of [AsnListGroup.ENUMERATED_TYPE] above which a list is wrapped, if [ENUMERATED_TYPE_WRAP] says so.
     */
    @JvmField
    var ENUMERATED_TYPE_WRAP_COUNT: Int = AsnListGroup.ENUMERATED_TYPE.defaultCount

    /**
     * The stored [AsnListWrap] of the named bits of `BIT STRING` ([AsnListGroup.BIT_STRING_TYPE]).
     */
    @JvmField
    var BIT_STRING_TYPE_WRAP: Int = AsnListGroup.BIT_STRING_TYPE.defaultWrap.id

    /**
     * The number of elements of [AsnListGroup.BIT_STRING_TYPE] above which a list is wrapped, if [BIT_STRING_TYPE_WRAP] says so.
     */
    @JvmField
    var BIT_STRING_TYPE_WRAP_COUNT: Int = AsnListGroup.BIT_STRING_TYPE.defaultCount

    /**
     * The stored [AsnListWrap] of the values of `SEQUENCE` and `SET` ([AsnListGroup.STRUCTURE_VALUE]).
     */
    @JvmField
    var STRUCTURE_VALUE_WRAP: Int = AsnListGroup.STRUCTURE_VALUE.defaultWrap.id

    /**
     * The number of elements of [AsnListGroup.STRUCTURE_VALUE] above which a list is wrapped, if [STRUCTURE_VALUE_WRAP] says so.
     */
    @JvmField
    var STRUCTURE_VALUE_WRAP_COUNT: Int = AsnListGroup.STRUCTURE_VALUE.defaultCount

    /**
     * The stored [AsnListWrap] of the values of `BIT STRING` ([AsnListGroup.BIT_STRING_VALUE]).
     */
    @JvmField
    var BIT_STRING_VALUE_WRAP: Int = AsnListGroup.BIT_STRING_VALUE.defaultWrap.id

    /**
     * The number of elements of [AsnListGroup.BIT_STRING_VALUE] above which a list is wrapped, if [BIT_STRING_VALUE_WRAP] says so.
     */
    @JvmField
    var BIT_STRING_VALUE_WRAP_COUNT: Int = AsnListGroup.BIT_STRING_VALUE.defaultCount

    /**
     * The stored [AsnListWrap] of the values of `OBJECT IDENTIFIER` ([AsnListGroup.OID_VALUE]).
     */
    @JvmField
    var OID_VALUE_WRAP: Int = AsnListGroup.OID_VALUE.defaultWrap.id

    /**
     * The number of elements of [AsnListGroup.OID_VALUE] above which a list is wrapped, if [OID_VALUE_WRAP] says so.
     */
    @JvmField
    var OID_VALUE_WRAP_COUNT: Int = AsnListGroup.OID_VALUE.defaultCount

    /**
     * The stored [AsnListWrap] of the list of `WITH COMPONENTS` ([AsnListGroup.WITH_COMPONENTS]).
     */
    @JvmField
    var WITH_COMPONENTS_WRAP: Int = AsnListGroup.WITH_COMPONENTS.defaultWrap.id

    /**
     * The number of elements of [AsnListGroup.WITH_COMPONENTS] above which a list is wrapped, if [WITH_COMPONENTS_WRAP] says so.
     */
    @JvmField
    var WITH_COMPONENTS_WRAP_COUNT: Int = AsnListGroup.WITH_COMPONENTS.defaultCount

    /**
     * The stored [AsnListWrap] of the fields of a `CLASS` ([AsnListGroup.CLASS_TYPE]).
     */
    @JvmField
    var CLASS_TYPE_WRAP: Int = AsnListGroup.CLASS_TYPE.defaultWrap.id

    /**
     * The number of elements of [AsnListGroup.CLASS_TYPE] above which a list is wrapped, if [CLASS_TYPE_WRAP] says so.
     */
    @JvmField
    var CLASS_TYPE_WRAP_COUNT: Int = AsnListGroup.CLASS_TYPE.defaultCount

    /**
     * The stored [AsnListWrap] of the `WITH SYNTAX` list of a class ([AsnListGroup.WITH_SYNTAX]).
     */
    @JvmField
    var WITH_SYNTAX_WRAP: Int = AsnListGroup.WITH_SYNTAX.defaultWrap.id

    /**
     * The number of phrases of [AsnListGroup.WITH_SYNTAX] above which a list is wrapped, if [WITH_SYNTAX_WRAP] says so.
     */
    @JvmField
    var WITH_SYNTAX_WRAP_COUNT: Int = AsnListGroup.WITH_SYNTAX.defaultCount

    /**
     * The stored [AsnListWrap] of the body of an information object in the raw notation ([AsnListGroup.OBJECT_RAW]).
     */
    @JvmField
    var OBJECT_RAW_WRAP: Int = AsnListGroup.OBJECT_RAW.defaultWrap.id

    /**
     * The number of settings of [AsnListGroup.OBJECT_RAW] above which a body is wrapped, if [OBJECT_RAW_WRAP] says so.
     */
    @JvmField
    var OBJECT_RAW_WRAP_COUNT: Int = AsnListGroup.OBJECT_RAW.defaultCount

    /**
     * The stored [AsnListWrap] of the body of an information object in the notation of `WITH SYNTAX`
     * ([AsnListGroup.OBJECT_SYNTAX]).
     */
    @JvmField
    var OBJECT_SYNTAX_WRAP: Int = AsnListGroup.OBJECT_SYNTAX.defaultWrap.id

    /**
     * The number of phrases of [AsnListGroup.OBJECT_SYNTAX] above which a body is wrapped, if [OBJECT_SYNTAX_WRAP] says so.
     */
    @JvmField
    var OBJECT_SYNTAX_WRAP_COUNT: Int = AsnListGroup.OBJECT_SYNTAX.defaultCount

    /**
     * The stored [AsnListWrap] of the body of an information object set ([AsnListGroup.OBJECT_SET]).
     */
    @JvmField
    var OBJECT_SET_WRAP: Int = AsnListGroup.OBJECT_SET.defaultWrap.id

    /**
     * The number of operands of [AsnListGroup.OBJECT_SET] above which a body is wrapped, if [OBJECT_SET_WRAP] says so.
     */
    @JvmField
    var OBJECT_SET_WRAP_COUNT: Int = AsnListGroup.OBJECT_SET.defaultCount

    /**
     * The stored [AsnListWrap] of one setting of an object in the raw notation (its name and its value): in one line,
     * wrapped only if it does not fit, always wrapped, or wrapped above [OBJECT_RAW_PHRASE_WRAP_COUNT] parts.
     */
    @JvmField
    var OBJECT_RAW_PHRASE_WRAP: Int = AsnListWrap.WRAP_IF_LONG.id

    /**
     * The number of parts of a setting of an object in the raw notation above which it is wrapped, if
     * [OBJECT_RAW_PHRASE_WRAP] says so.
     */
    @JvmField
    var OBJECT_RAW_PHRASE_WRAP_COUNT: Int = DEFAULT_OBJECT_PHRASE_WRAP_COUNT

    /**
     * The stored [AsnListWrap] of one phrase of an object in the notation of `WITH SYNTAX` (its words and values): in
     * one line, wrapped only if it does not fit, always wrapped, or wrapped above [OBJECT_SYNTAX_PHRASE_WRAP_COUNT] parts.
     */
    @JvmField
    var OBJECT_SYNTAX_PHRASE_WRAP: Int = AsnListWrap.WRAP_IF_LONG.id

    /**
     * The number of parts of a phrase of an object in the notation of `WITH SYNTAX` above which it is wrapped, if
     * [OBJECT_SYNTAX_PHRASE_WRAP] says so.
     */
    @JvmField
    var OBJECT_SYNTAX_PHRASE_WRAP_COUNT: Int = DEFAULT_OBJECT_PHRASE_WRAP_COUNT

    /**
     * The number of blank lines before and behind a value assignment whose type is `SEQUENCE`, `SET` or `CHOICE` with a
     * list of components ([AsnListGroup.STRUCTURE_TYPE]), from 0 to [MAX_BLANK_LINES].
     */
    @JvmField
    var STRUCTURE_TYPE_BLANK_LINES: Int = DEFAULT_TYPE_BLANK_LINES

    /**
     * The number of blank lines before and behind a value assignment whose type is `ENUMERATED` with a list of items
     * ([AsnListGroup.ENUMERATED_TYPE]), from 0 to [MAX_BLANK_LINES].
     */
    @JvmField
    var ENUMERATED_TYPE_BLANK_LINES: Int = DEFAULT_TYPE_BLANK_LINES

    /**
     * The number of blank lines before and behind a value assignment whose type is `BIT STRING` with a list of named bits
     * ([AsnListGroup.BIT_STRING_TYPE]), from 0 to [MAX_BLANK_LINES].
     */
    @JvmField
    var BIT_STRING_TYPE_BLANK_LINES: Int = DEFAULT_TYPE_BLANK_LINES

    /**
     * The number of blank lines before and behind a class assignment with a list of fields ([AsnListGroup.CLASS_TYPE]),
     * from 0 to [MAX_BLANK_LINES].
     */
    @JvmField
    var CLASS_TYPE_BLANK_LINES: Int = DEFAULT_TYPE_BLANK_LINES

    /**
     * Whether a space stands before and behind every `::=` (` ::= `) or none (`::=`).
     */
    @JvmField
    var SPACE_AROUND_ASSIGN: Boolean = true

    /**
     * Whether a space stands in front of every opening brace (`SEQUENCE {`, `ids { 1 2 }`) or none (`SEQUENCE{`). Behind
     * `::=` the space around `::=` decides.
     */
    @JvmField
    var SPACE_BEFORE_BRACES: Boolean = true

    /**
     * Whether a space stands in front of the `(` of a constraint (`INTEGER (1..10)`) or none (`INTEGER(1..10)`).
     */
    @JvmField
    var SPACE_BEFORE_CONSTRAINT_PARENTHESES: Boolean = true

    /**
     * Whether a space stands in front of the `(` of a name with its number (`iso (1)`, `red (0)`) or none (`iso(1)`).
     */
    @JvmField
    var SPACE_BEFORE_NUMBER_PARENTHESES: Boolean = false

    /**
     * Whether a space stands between the braces of an empty pair (`{ }`) or none (`{}`).
     */
    @JvmField
    var SPACE_IN_EMPTY_BRACES: Boolean = true

    /**
     * Whether a space stands between the parentheses of an empty pair (`( )`) or none (`()`).
     */
    @JvmField
    var SPACE_IN_EMPTY_PARENTHESES: Boolean = false

    /**
     * Whether a space stands before and behind the `..` of a range in a constraint (`1 .. 10`) or none (`1..10`).
     */
    @JvmField
    var SPACE_AROUND_RANGE: Boolean = false

    /**
     * Whether a space stands before and behind the `|` and `^` of a constraint (`1 | 2`) or none (`1|2`).
     */
    @JvmField
    var SPACE_AROUND_SET_OPERATORS: Boolean = true

    /**
     * Whether a space stands before and behind the `!` of an exception specification (`(1..10 ! 5)`) or none (`(1..10!5)`).
     */
    @JvmField
    var SPACE_AROUND_EXCEPTION_MARK: Boolean = true

    /**
     * Whether a space stands in front of the `[` of a group of the `WITH SYNTAX` list (`CODE &code [NAME &name]`) or none
     * (`CODE &code[NAME &name]`).
     */
    @JvmField
    var SPACE_BEFORE_BRACKETS: Boolean = true

    /**
     * Whether a space stands between the brackets of an empty group (`[ ]`) or none (`[]`).
     */
    @JvmField
    var SPACE_IN_EMPTY_BRACKETS: Boolean = false

    /**
     * Whether a space stands before and behind the `.` of an ObjectClassFieldType (X.681 clause 14,
     * `OPERATION . &ArgumentType`) or none (`OPERATION.&ArgumentType`).
     */
    @JvmField
    var SPACE_AROUND_DOT: Boolean = false

    /**
     * Whether the parts of a component of `SEQUENCE`, `SET` and `CHOICE` and of a named value of `SEQUENCE` and `SET`
     * (name, type or value, `OPTIONAL` or `DEFAULT`) are aligned in columns while the list is wrapped
     * ([AsnListGroup.STRUCTURE_TYPE] and [AsnListGroup.STRUCTURE_VALUE]).
     */
    @JvmField
    var ALIGN_STRUCTURES: Boolean = true

    /**
     * Whether the parts of a field of a `CLASS` (name, type, `UNIQUE`, `OPTIONAL` or `DEFAULT`) and the words of the
     * phrases of its `WITH SYNTAX` list are aligned in columns while the list is wrapped ([AsnListGroup.CLASS_TYPE] and
     * [AsnListGroup.WITH_SYNTAX]).
     */
    @JvmField
    var ALIGN_CLASSES: Boolean = true

    /**
     * Whether the name and the value of the settings of an object in the raw notation are aligned in columns while the
     * body is wrapped ([AsnListGroup.OBJECT_RAW]).
     */
    @JvmField
    var ALIGN_OBJECT_RAW: Boolean = true

    /**
     * Whether the words of the phrases of an object in the notation of `WITH SYNTAX` are aligned in columns while the
     * body is wrapped ([AsnListGroup.OBJECT_SYNTAX]).
     */
    @JvmField
    var ALIGN_OBJECT_SYNTAX: Boolean = true

    /**
     * Whether the parts of an element of `WITH COMPONENTS` (name, constraint, `PRESENT`, `ABSENT` or `OPTIONAL`) are
     * aligned in columns while the list is wrapped ([AsnListGroup.WITH_COMPONENTS]).
     */
    @JvmField
    var ALIGN_WITH_COMPONENTS: Boolean = false

    /**
     * Whether *Reformat Code* lays out the documentation comments: the running text on top, the tags below it as a table.
     */
    @JvmField
    var FORMAT_DOC_COMMENTS: Boolean = true

    /**
     * The position of the object identifier in the module header.
     */
    val oidPosition: AsnOidPosition
        get() = AsnOidPosition.of(OID_POSITION)

    /**
     * The layout of the object identifier in the module header.
     */
    val oidWrap: AsnOidWrap
        get() = AsnOidWrap.of(OID_WRAP)

    /**
     * The position of `DEFINITIONS`.
     */
    val definitionsPosition: AsnDefinitionsPosition
        get() = AsnDefinitionsPosition.of(DEFINITIONS_POSITION)

    /**
     * The layout of the elements behind `DEFINITIONS`.
     */
    val definitionsWrap: AsnDefinitionsWrap
        get() = AsnDefinitionsWrap.of(DEFINITIONS_WRAP)

    /**
     * The position of the `::=` of the module header.
     */
    val assignPosition: AsnAssignPosition
        get() = AsnAssignPosition.of(ASSIGN_POSITION)

    /**
     * The position of `BEGIN`.
     */
    val beginWrap: AsnBeginWrap
        get() = AsnBeginWrap.of(BEGIN_WRAP)

    /**
     * The layout of the lists of [group]; the default of the group for an unknown stored value.
     */
    fun listWrap(group: AsnListGroup): AsnListWrap = AsnListWrap.of(storedWrap(group), group.defaultWrap)

    /**
     * The number of elements above which a list of [group] is wrapped, limited to [MIN_LIST_WRAP_COUNT] and
     * [MAX_LIST_WRAP_COUNT].
     */
    fun listWrapCount(group: AsnListGroup): Int = storedWrapCount(group).coerceIn(MIN_LIST_WRAP_COUNT, MAX_LIST_WRAP_COUNT)

    /**
     * The layout of one phrase of the body of an object of [group] ([AsnListGroup.OBJECT_RAW] or
     * [AsnListGroup.OBJECT_SYNTAX]); the default for an unknown stored value and for every other group.
     */
    fun objectPhraseWrap(group: AsnListGroup): AsnListWrap = AsnListWrap.of(storedPhraseWrap(group), AsnListWrap.WRAP_IF_LONG)

    /**
     * The number of parts of a phrase of the body of an object of [group] above which it is wrapped, limited to
     * [MIN_LIST_WRAP_COUNT] and [MAX_LIST_WRAP_COUNT].
     */
    fun objectPhraseWrapCount(group: AsnListGroup): Int =
        storedPhraseWrapCount(group).coerceIn(MIN_LIST_WRAP_COUNT, MAX_LIST_WRAP_COUNT)

    /**
     * Stores the layout of one phrase of the body of an object of [group]; nothing for a group that is no object.
     */
    fun setObjectPhraseWrap(group: AsnListGroup, wrap: AsnListWrap) {
        when (group) {
            AsnListGroup.OBJECT_RAW -> OBJECT_RAW_PHRASE_WRAP = wrap.id
            AsnListGroup.OBJECT_SYNTAX -> OBJECT_SYNTAX_PHRASE_WRAP = wrap.id
            else -> Unit
        }
    }

    /**
     * Stores the number of parts of a phrase of the body of an object of [group] above which it is wrapped; nothing for a
     * group that is no object.
     */
    fun setObjectPhraseWrapCount(group: AsnListGroup, count: Int) {
        when (group) {
            AsnListGroup.OBJECT_RAW -> OBJECT_RAW_PHRASE_WRAP_COUNT = count
            AsnListGroup.OBJECT_SYNTAX -> OBJECT_SYNTAX_PHRASE_WRAP_COUNT = count
            else -> Unit
        }
    }

    /**
     * Stores the layout of the lists of [group].
     */
    fun setListWrap(group: AsnListGroup, wrap: AsnListWrap) {
        when (group) {
            AsnListGroup.STRUCTURE_TYPE -> STRUCTURE_TYPE_WRAP = wrap.id
            AsnListGroup.ENUMERATED_TYPE -> ENUMERATED_TYPE_WRAP = wrap.id
            AsnListGroup.BIT_STRING_TYPE -> BIT_STRING_TYPE_WRAP = wrap.id
            AsnListGroup.STRUCTURE_VALUE -> STRUCTURE_VALUE_WRAP = wrap.id
            AsnListGroup.BIT_STRING_VALUE -> BIT_STRING_VALUE_WRAP = wrap.id
            AsnListGroup.OID_VALUE -> OID_VALUE_WRAP = wrap.id
            AsnListGroup.WITH_COMPONENTS -> WITH_COMPONENTS_WRAP = wrap.id
            AsnListGroup.CLASS_TYPE -> CLASS_TYPE_WRAP = wrap.id
            AsnListGroup.WITH_SYNTAX -> WITH_SYNTAX_WRAP = wrap.id
            AsnListGroup.OBJECT_RAW -> OBJECT_RAW_WRAP = wrap.id
            AsnListGroup.OBJECT_SYNTAX -> OBJECT_SYNTAX_WRAP = wrap.id
            AsnListGroup.OBJECT_SET -> OBJECT_SET_WRAP = wrap.id
        }
    }

    /**
     * Stores the number of elements above which a list of [group] is wrapped.
     */
    fun setListWrapCount(group: AsnListGroup, count: Int) {
        when (group) {
            AsnListGroup.STRUCTURE_TYPE -> STRUCTURE_TYPE_WRAP_COUNT = count
            AsnListGroup.ENUMERATED_TYPE -> ENUMERATED_TYPE_WRAP_COUNT = count
            AsnListGroup.BIT_STRING_TYPE -> BIT_STRING_TYPE_WRAP_COUNT = count
            AsnListGroup.STRUCTURE_VALUE -> STRUCTURE_VALUE_WRAP_COUNT = count
            AsnListGroup.BIT_STRING_VALUE -> BIT_STRING_VALUE_WRAP_COUNT = count
            AsnListGroup.OID_VALUE -> OID_VALUE_WRAP_COUNT = count
            AsnListGroup.WITH_COMPONENTS -> WITH_COMPONENTS_WRAP_COUNT = count
            AsnListGroup.CLASS_TYPE -> CLASS_TYPE_WRAP_COUNT = count
            AsnListGroup.WITH_SYNTAX -> WITH_SYNTAX_WRAP_COUNT = count
            AsnListGroup.OBJECT_RAW -> OBJECT_RAW_WRAP_COUNT = count
            AsnListGroup.OBJECT_SYNTAX -> OBJECT_SYNTAX_WRAP_COUNT = count
            AsnListGroup.OBJECT_SET -> OBJECT_SET_WRAP_COUNT = count
        }
    }

    /**
     * Whether the elements of a wrapped list of [group] are aligned in columns: the setting of the set of groups [group]
     * belongs to ([ALIGN_STRUCTURES], [ALIGN_CLASSES], [ALIGN_OBJECT_RAW], [ALIGN_OBJECT_SYNTAX] or
     * [ALIGN_WITH_COMPONENTS]); `false` for a group whose elements are single words (`ENUMERATED`, `BIT STRING`,
     * `OBJECT IDENTIFIER`).
     */
    fun alignInColumns(group: AsnListGroup): Boolean = when (group) {
        AsnListGroup.STRUCTURE_TYPE, AsnListGroup.STRUCTURE_VALUE -> ALIGN_STRUCTURES
        AsnListGroup.CLASS_TYPE, AsnListGroup.WITH_SYNTAX -> ALIGN_CLASSES
        AsnListGroup.WITH_COMPONENTS -> ALIGN_WITH_COMPONENTS
        AsnListGroup.OBJECT_RAW -> ALIGN_OBJECT_RAW
        AsnListGroup.OBJECT_SYNTAX -> ALIGN_OBJECT_SYNTAX
        else -> false
    }

    /**
     * The number of blank lines before and behind a value assignment whose type has a list of [group], limited to 0 and
     * [MAX_BLANK_LINES]; 0 for a group that is no type.
     */
    fun typeBlankLines(group: AsnListGroup): Int = when (group) {
        AsnListGroup.STRUCTURE_TYPE -> STRUCTURE_TYPE_BLANK_LINES
        AsnListGroup.ENUMERATED_TYPE -> ENUMERATED_TYPE_BLANK_LINES
        AsnListGroup.BIT_STRING_TYPE -> BIT_STRING_TYPE_BLANK_LINES
        AsnListGroup.CLASS_TYPE -> CLASS_TYPE_BLANK_LINES
        else -> 0
    }.coerceIn(0, MAX_BLANK_LINES)

    /**
     * Stores the number of blank lines before and behind a value assignment whose type has a list of [group]; nothing for
     * a group that is no type.
     */
    fun setTypeBlankLines(group: AsnListGroup, count: Int) {
        when (group) {
            AsnListGroup.STRUCTURE_TYPE -> STRUCTURE_TYPE_BLANK_LINES = count
            AsnListGroup.ENUMERATED_TYPE -> ENUMERATED_TYPE_BLANK_LINES = count
            AsnListGroup.BIT_STRING_TYPE -> BIT_STRING_TYPE_BLANK_LINES = count
            AsnListGroup.CLASS_TYPE -> CLASS_TYPE_BLANK_LINES = count
            else -> Unit
        }
    }

    private fun storedWrap(group: AsnListGroup): Int = when (group) {
        AsnListGroup.STRUCTURE_TYPE -> STRUCTURE_TYPE_WRAP
        AsnListGroup.ENUMERATED_TYPE -> ENUMERATED_TYPE_WRAP
        AsnListGroup.BIT_STRING_TYPE -> BIT_STRING_TYPE_WRAP
        AsnListGroup.STRUCTURE_VALUE -> STRUCTURE_VALUE_WRAP
        AsnListGroup.BIT_STRING_VALUE -> BIT_STRING_VALUE_WRAP
        AsnListGroup.OID_VALUE -> OID_VALUE_WRAP
        AsnListGroup.WITH_COMPONENTS -> WITH_COMPONENTS_WRAP
        AsnListGroup.CLASS_TYPE -> CLASS_TYPE_WRAP
        AsnListGroup.WITH_SYNTAX -> WITH_SYNTAX_WRAP
        AsnListGroup.OBJECT_RAW -> OBJECT_RAW_WRAP
        AsnListGroup.OBJECT_SYNTAX -> OBJECT_SYNTAX_WRAP
        AsnListGroup.OBJECT_SET -> OBJECT_SET_WRAP
    }

    private fun storedWrapCount(group: AsnListGroup): Int = when (group) {
        AsnListGroup.STRUCTURE_TYPE -> STRUCTURE_TYPE_WRAP_COUNT
        AsnListGroup.ENUMERATED_TYPE -> ENUMERATED_TYPE_WRAP_COUNT
        AsnListGroup.BIT_STRING_TYPE -> BIT_STRING_TYPE_WRAP_COUNT
        AsnListGroup.STRUCTURE_VALUE -> STRUCTURE_VALUE_WRAP_COUNT
        AsnListGroup.BIT_STRING_VALUE -> BIT_STRING_VALUE_WRAP_COUNT
        AsnListGroup.OID_VALUE -> OID_VALUE_WRAP_COUNT
        AsnListGroup.WITH_COMPONENTS -> WITH_COMPONENTS_WRAP_COUNT
        AsnListGroup.CLASS_TYPE -> CLASS_TYPE_WRAP_COUNT
        AsnListGroup.WITH_SYNTAX -> WITH_SYNTAX_WRAP_COUNT
        AsnListGroup.OBJECT_RAW -> OBJECT_RAW_WRAP_COUNT
        AsnListGroup.OBJECT_SYNTAX -> OBJECT_SYNTAX_WRAP_COUNT
        AsnListGroup.OBJECT_SET -> OBJECT_SET_WRAP_COUNT
    }

    private fun storedPhraseWrap(group: AsnListGroup): Int = when (group) {
        AsnListGroup.OBJECT_RAW -> OBJECT_RAW_PHRASE_WRAP
        AsnListGroup.OBJECT_SYNTAX -> OBJECT_SYNTAX_PHRASE_WRAP
        else -> AsnListWrap.WRAP_IF_LONG.id
    }

    private fun storedPhraseWrapCount(group: AsnListGroup): Int = when (group) {
        AsnListGroup.OBJECT_RAW -> OBJECT_RAW_PHRASE_WRAP_COUNT
        AsnListGroup.OBJECT_SYNTAX -> OBJECT_SYNTAX_PHRASE_WRAP_COUNT
        else -> DEFAULT_OBJECT_PHRASE_WRAP_COUNT
    }

    /**
     * The names of the persisted fields, needed to register them in the settings page.
     */
    companion object {
        /**
         * The name of the XML tag the settings are stored in.
         */
        const val TAG: String = "AsnCodeStyleSettings"

        /**
         * The greatest number of blank lines behind `BEGIN` and in front of `END`, the limit of the settings page; a
         * greater value in a settings file is taken as this one.
         */
        const val MAX_BLANK_LINES: Int = 10

        /**
         * The number of parts of a phrase of an object above which it is wrapped by default, if its layout says so.
         */
        const val DEFAULT_OBJECT_PHRASE_WRAP_COUNT: Int = 3

        /**
         * The number of blank lines before and behind the declaration of a structure by default.
         */
        const val DEFAULT_TYPE_BLANK_LINES: Int = 1

        /**
         * The smallest number of elements above which a list is wrapped.
         */
        const val MIN_LIST_WRAP_COUNT: Int = 1

        /**
         * The greatest number of elements above which a list is wrapped, the limit of the settings page; a greater
         * value in a settings file is taken as this one.
         */
        const val MAX_LIST_WRAP_COUNT: Int = 99

        /**
         * The name of the field [OID_POSITION].
         */
        const val FIELD_OID_POSITION: String = "OID_POSITION"

        /**
         * The name of the field [OID_WRAP].
         */
        const val FIELD_OID_WRAP: String = "OID_WRAP"

        /**
         * The name of the field [DEFINITIONS_POSITION].
         */
        const val FIELD_DEFINITIONS_POSITION: String = "DEFINITIONS_POSITION"

        /**
         * The name of the field [DEFINITIONS_WRAP].
         */
        const val FIELD_DEFINITIONS_WRAP: String = "DEFINITIONS_WRAP"

        /**
         * The name of the field [ASSIGN_POSITION].
         */
        const val FIELD_ASSIGN_POSITION: String = "ASSIGN_POSITION"

        /**
         * The name of the field [BEGIN_WRAP].
         */
        const val FIELD_BEGIN_WRAP: String = "BEGIN_WRAP"

        /**
         * The name of the field [BLANK_LINES_AFTER_BEGIN].
         */
        const val FIELD_BLANK_LINES_AFTER_BEGIN: String = "BLANK_LINES_AFTER_BEGIN"

        /**
         * The name of the field [BLANK_LINES_BEFORE_END].
         */
        const val FIELD_BLANK_LINES_BEFORE_END: String = "BLANK_LINES_BEFORE_END"

        /**
         * The name of the field [KEEP_EXTRA_BLANK_LINES].
         */
        const val FIELD_KEEP_EXTRA_BLANK_LINES: String = "KEEP_EXTRA_BLANK_LINES"

        /**
         * The name of the field [SPACE_AROUND_ASSIGN].
         */
        const val FIELD_SPACE_AROUND_ASSIGN: String = "SPACE_AROUND_ASSIGN"

        /**
         * The name of the field [SPACE_BEFORE_BRACES].
         */
        const val FIELD_SPACE_BEFORE_BRACES: String = "SPACE_BEFORE_BRACES"

        /**
         * The name of the field [SPACE_BEFORE_CONSTRAINT_PARENTHESES].
         */
        const val FIELD_SPACE_BEFORE_CONSTRAINT_PARENTHESES: String = "SPACE_BEFORE_CONSTRAINT_PARENTHESES"

        /**
         * The name of the field [SPACE_BEFORE_NUMBER_PARENTHESES].
         */
        const val FIELD_SPACE_BEFORE_NUMBER_PARENTHESES: String = "SPACE_BEFORE_NUMBER_PARENTHESES"

        /**
         * The name of the field [SPACE_IN_EMPTY_BRACES].
         */
        const val FIELD_SPACE_IN_EMPTY_BRACES: String = "SPACE_IN_EMPTY_BRACES"

        /**
         * The name of the field [SPACE_IN_EMPTY_PARENTHESES].
         */
        const val FIELD_SPACE_IN_EMPTY_PARENTHESES: String = "SPACE_IN_EMPTY_PARENTHESES"

        /**
         * The name of the field [SPACE_AROUND_RANGE].
         */
        const val FIELD_SPACE_AROUND_RANGE: String = "SPACE_AROUND_RANGE"

        /**
         * The name of the field [SPACE_AROUND_SET_OPERATORS].
         */
        const val FIELD_SPACE_AROUND_SET_OPERATORS: String = "SPACE_AROUND_SET_OPERATORS"

        /**
         * The name of the field [SPACE_AROUND_EXCEPTION_MARK].
         */
        const val FIELD_SPACE_AROUND_EXCEPTION_MARK: String = "SPACE_AROUND_EXCEPTION_MARK"

        /**
         * The name of the field [SPACE_BEFORE_BRACKETS].
         */
        const val FIELD_SPACE_BEFORE_BRACKETS: String = "SPACE_BEFORE_BRACKETS"

        /**
         * The name of the field [SPACE_IN_EMPTY_BRACKETS].
         */
        const val FIELD_SPACE_IN_EMPTY_BRACKETS: String = "SPACE_IN_EMPTY_BRACKETS"

        /**
         * The name of the field [SPACE_AROUND_DOT].
         */
        const val FIELD_SPACE_AROUND_DOT: String = "SPACE_AROUND_DOT"

        /**
         * The name of the field [ALIGN_STRUCTURES].
         */
        const val FIELD_ALIGN_STRUCTURES: String = "ALIGN_STRUCTURES"

        /**
         * The name of the field [ALIGN_CLASSES].
         */
        const val FIELD_ALIGN_CLASSES: String = "ALIGN_CLASSES"

        /**
         * The name of the field [ALIGN_OBJECT_RAW].
         */
        const val FIELD_ALIGN_OBJECT_RAW: String = "ALIGN_OBJECT_RAW"

        /**
         * The name of the field [ALIGN_OBJECT_SYNTAX].
         */
        const val FIELD_ALIGN_OBJECT_SYNTAX: String = "ALIGN_OBJECT_SYNTAX"

        /**
         * The name of the field [ALIGN_WITH_COMPONENTS].
         */
        const val FIELD_ALIGN_WITH_COMPONENTS: String = "ALIGN_WITH_COMPONENTS"

        /**
         * The name of the field [FORMAT_DOC_COMMENTS].
         */
        const val FIELD_FORMAT_DOC_COMMENTS: String = "FORMAT_DOC_COMMENTS"

        /**
         * The name of the field that stores the [AsnListWrap] of [group], e.g. `STRUCTURE_TYPE_WRAP`.
         */
        fun wrapFieldOf(group: AsnListGroup): String = "${group.name}_WRAP"

        /**
         * The name of the field that stores the number of elements of [group], e.g. `STRUCTURE_TYPE_WRAP_COUNT`.
         */
        fun wrapCountFieldOf(group: AsnListGroup): String = "${group.name}_WRAP_COUNT"

        /**
         * The name of the field that stores the layout of one phrase of an object of [group], e.g.
         * `OBJECT_RAW_PHRASE_WRAP`; only the groups of the objects have one.
         */
        fun phraseWrapFieldOf(group: AsnListGroup): String = "${group.name}_PHRASE_WRAP"

        /**
         * The name of the field that stores the number of parts of a phrase of an object of [group], e.g.
         * `OBJECT_RAW_PHRASE_WRAP_COUNT`; only the groups of the objects have one.
         */
        fun phraseWrapCountFieldOf(group: AsnListGroup): String = "${group.name}_PHRASE_WRAP_COUNT"

        /**
         * The name of the field that stores the blank lines around the declarations of [group], e.g.
         * `STRUCTURE_TYPE_BLANK_LINES`; only the groups of the types have one.
         */
        fun blankLinesFieldOf(group: AsnListGroup): String = "${group.name}_BLANK_LINES"
    }
}
