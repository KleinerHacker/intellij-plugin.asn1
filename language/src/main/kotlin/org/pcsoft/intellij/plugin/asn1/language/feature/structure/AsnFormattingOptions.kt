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

package org.pcsoft.intellij.plugin.asn1.language.feature.structure

import com.intellij.lang.ASTNode
import com.intellij.psi.codeStyle.CodeStyleSettings
import org.pcsoft.intellij.plugin.asn1.language.AsnLanguage
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnAssignPosition
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnBeginWrap
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnCodeStyleSettings
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnDefinitionsPosition
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnDefinitionsWrap
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnListGroup
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnListWrap
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnOidPosition
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnOidWrap

/**
 * The layout of the lists of one [AsnListGroup], as the formatter needs it.
 *
 * @property wrap How the lists of the group are laid out.
 * @property count The number of elements above which a list is wrapped, if [wrap] is [AsnListWrap.WRAP_ABOVE_COUNT].
 */
internal class AsnListWrapOption(val wrap: AsnListWrap, val count: Int)

/**
 * The code style options the formatter works with, read once per formatting from the [CodeStyleSettings]. The indent
 * is not part of it: the blocks only say "one indent", its size and the use of tabs are the standard indent options of
 * the IDE.
 *
 * @property oidPosition The position of the object identifier in the module header.
 * @property oidWrap The layout of the object identifier in the module header.
 * @property definitionsPosition The position of `DEFINITIONS`.
 * @property definitionsWrap The layout of the elements behind `DEFINITIONS`, up to `::=`.
 * @property assignPosition The position of the `::=` of the module header.
 * @property beginWrap The position of `BEGIN`.
 * @property blankLinesAfterBegin The number of blank lines between `BEGIN` and the module body, at least 0.
 * @property blankLinesBeforeEnd The number of blank lines between the module body and `END`, at least 0.
 * @property keepExtraBlankLines Whether more blank lines than that number are kept there.
 * @property listWraps The layout of the lists between braces, one entry per [AsnListGroup].
 * @property typeBlankLines The number of blank lines before and behind a value assignment whose type has a list of the
 * group, one entry per [AsnListGroup] of the types (a group that is no type has 0).
 * @property alignGroups Whether the elements of a wrapped list are aligned in columns, one entry per [AsnListGroup] (a
 * group whose elements are single words has `false`).
 * @property objectPhraseWraps The layout of one phrase of the body of an object (its setting, or its words and values),
 * with the number of parts above which it is wrapped, if the layout says so; one entry per [AsnListGroup] of the objects
 * ([AsnListGroup.OBJECT_RAW] and [AsnListGroup.OBJECT_SYNTAX]).
 * @property spaceAroundAssign Whether a space stands before and behind every `::=`.
 * @property spaceWithinBraces Whether a space stands behind `{` and in front of `}`.
 * @property spaceWithinParentheses Whether a space stands behind `(` and in front of `)`.
 * @property spaceWithinBrackets Whether a space stands behind `[` and in front of `]` of a group of a `WITH SYNTAX` list.
 * @property spaceBeforeBraces Whether a space stands in front of every opening brace.
 * @property spaceBeforeConstraintParentheses Whether a space stands in front of the `(` of a constraint.
 * @property spaceBeforeNumberParentheses Whether a space stands in front of the `(` of a name with its number (`iso (1)`).
 * @property spaceInEmptyBraces Whether a space stands between the braces of an empty pair (`{ }`).
 * @property spaceInEmptyParentheses Whether a space stands between the parentheses of an empty pair (`( )`).
 * @property spaceInEmptyBrackets Whether a space stands between the brackets of an empty group (`[ ]`).
 * @property spaceBeforeBrackets Whether a space stands in front of the `[` of a group of a `WITH SYNTAX` list.
 * @property spaceAroundRange Whether a space stands before and behind `..`.
 * @property spaceAroundSetOperators Whether a space stands before and behind `|` and `^`.
 * @property spaceAroundExceptionMark Whether a space stands before and behind `!`.
 * @property spaceAroundDot Whether a space stands before and behind the `.` of an ObjectClassFieldType.
 * @property spaceBeforeComma Whether a space stands in front of a comma.
 * @property spaceAfterComma Whether a space stands behind a comma.
 * @property spaceBeforeColon Whether a space stands in front of a colon.
 * @property spaceAfterColon Whether a space stands behind a colon.
 * @property keepBlankLines The number of blank lines that are kept between two lines.
 */
internal class AsnFormattingOptions(
    val oidPosition: AsnOidPosition,
    val oidWrap: AsnOidWrap,
    val definitionsPosition: AsnDefinitionsPosition,
    val definitionsWrap: AsnDefinitionsWrap,
    val assignPosition: AsnAssignPosition,
    val beginWrap: AsnBeginWrap,
    val blankLinesAfterBegin: Int,
    val blankLinesBeforeEnd: Int,
    val keepExtraBlankLines: Boolean,
    val listWraps: Map<AsnListGroup, AsnListWrapOption>,
    val typeBlankLines: Map<AsnListGroup, Int>,
    val alignGroups: Map<AsnListGroup, Boolean>,
    val objectPhraseWraps: Map<AsnListGroup, AsnListWrapOption>,
    val spaceAroundAssign: Boolean,
    val spaceWithinBraces: Boolean,
    val spaceWithinParentheses: Boolean,
    val spaceWithinBrackets: Boolean,
    val spaceBeforeBraces: Boolean,
    val spaceBeforeConstraintParentheses: Boolean,
    val spaceBeforeNumberParentheses: Boolean,
    val spaceInEmptyBraces: Boolean,
    val spaceInEmptyParentheses: Boolean,
    val spaceInEmptyBrackets: Boolean,
    val spaceBeforeBrackets: Boolean,
    val spaceAroundRange: Boolean,
    val spaceAroundSetOperators: Boolean,
    val spaceAroundExceptionMark: Boolean,
    val spaceAroundDot: Boolean,
    val spaceBeforeComma: Boolean,
    val spaceAfterComma: Boolean,
    val spaceBeforeColon: Boolean,
    val spaceAfterColon: Boolean,
    val keepBlankLines: Int,
) {
    /**
     * The items of every body of an object that start a phrase, found once per formatting.
     */
    val objectPhraseCache: MutableMap<ASTNode, Set<ASTNode>> = HashMap()

    /**
     * The layout of the lists of [group].
     */
    fun listWrap(group: AsnListGroup): AsnListWrapOption = listWraps.getValue(group)

    /**
     * Whether the elements of a wrapped list of [group] are aligned in columns.
     */
    fun alignInColumns(group: AsnListGroup): Boolean = alignGroups.getValue(group)

    /**
     * The layout of one phrase of the body of an object of [group] ([AsnListGroup.OBJECT_RAW] or
     * [AsnListGroup.OBJECT_SYNTAX]).
     */
    fun objectPhraseWrap(group: AsnListGroup): AsnListWrapOption = objectPhraseWraps.getValue(group)

    /**
     * Reading of the options.
     */
    companion object {
        /**
         * The groups of the bodies of objects, which have a layout of their phrases.
         */
        private val OBJECT_GROUPS = listOf(AsnListGroup.OBJECT_RAW, AsnListGroup.OBJECT_SYNTAX)

        /**
         * The options of [settings].
         */
        fun of(settings: CodeStyleSettings): AsnFormattingOptions {
            val custom = settings.getCustomSettings(AsnCodeStyleSettings::class.java)
            val common = settings.getCommonSettings(AsnLanguage)
            return AsnFormattingOptions(
                custom.oidPosition,
                custom.oidWrap,
                custom.definitionsPosition,
                custom.definitionsWrap,
                custom.assignPosition,
                custom.beginWrap,
                custom.BLANK_LINES_AFTER_BEGIN.coerceIn(0, AsnCodeStyleSettings.MAX_BLANK_LINES),
                custom.BLANK_LINES_BEFORE_END.coerceIn(0, AsnCodeStyleSettings.MAX_BLANK_LINES),
                custom.KEEP_EXTRA_BLANK_LINES,
                AsnListGroup.entries.associateWith { AsnListWrapOption(custom.listWrap(it), custom.listWrapCount(it)) },
                AsnListGroup.entries.associateWith { custom.typeBlankLines(it) },
                AsnListGroup.entries.associateWith { custom.alignInColumns(it) },
                OBJECT_GROUPS.associateWith { AsnListWrapOption(custom.objectPhraseWrap(it), custom.objectPhraseWrapCount(it)) },
                custom.SPACE_AROUND_ASSIGN,
                common.SPACE_WITHIN_BRACES,
                common.SPACE_WITHIN_PARENTHESES,
                common.SPACE_WITHIN_BRACKETS,
                custom.SPACE_BEFORE_BRACES,
                custom.SPACE_BEFORE_CONSTRAINT_PARENTHESES,
                custom.SPACE_BEFORE_NUMBER_PARENTHESES,
                custom.SPACE_IN_EMPTY_BRACES,
                custom.SPACE_IN_EMPTY_PARENTHESES,
                custom.SPACE_IN_EMPTY_BRACKETS,
                custom.SPACE_BEFORE_BRACKETS,
                custom.SPACE_AROUND_RANGE,
                custom.SPACE_AROUND_SET_OPERATORS,
                custom.SPACE_AROUND_EXCEPTION_MARK,
                custom.SPACE_AROUND_DOT,
                common.SPACE_BEFORE_COMMA,
                common.SPACE_AFTER_COMMA,
                common.SPACE_BEFORE_COLON,
                common.SPACE_AFTER_COLON,
                common.KEEP_BLANK_LINES_IN_CODE,
            )
        }
    }
}
