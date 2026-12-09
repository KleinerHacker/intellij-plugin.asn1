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
 * (indent, continuation indent, tabs) and the space within braces and within parentheses are the standard ones of the
 * IDE; ITU-T X.680 does not prescribe any layout, the defaults here are the layout of the plugin.
 *
 * The fields are persisted by name through reflection, so they are public, mutable and of a simple type (the choices
 * as the `id` of their option, see [AsnOidPosition], [AsnOidWrap], [AsnDefinitionsPosition], [AsnDefinitionsWrap], [AsnAssignPosition] and [AsnBeginWrap]).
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
     * of `END` are kept (the number set is the minimum) or removed (the number set is exact).
     */
    @JvmField
    var KEEP_EXTRA_BLANK_LINES: Boolean = false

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
    }
}
