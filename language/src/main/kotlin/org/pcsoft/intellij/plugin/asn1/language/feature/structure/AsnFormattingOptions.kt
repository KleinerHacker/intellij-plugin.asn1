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

import com.intellij.psi.codeStyle.CodeStyleSettings
import org.pcsoft.intellij.plugin.asn1.language.AsnLanguage
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnAssignPosition
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnBeginWrap
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnCodeStyleSettings
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnDefinitionsPosition
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnDefinitionsWrap
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnOidPosition
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnOidWrap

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
 * @property spaceAroundAssign Whether a space stands before and behind every `::=`.
 * @property spaceWithinBraces Whether a space stands behind `{` and in front of `}`.
 * @property spaceWithinParentheses Whether a space stands behind `(` and in front of `)`.
 * @property spaceBeforeBraces Whether a space stands in front of every opening brace.
 * @property spaceBeforeConstraintParentheses Whether a space stands in front of the `(` of a constraint.
 * @property spaceBeforeNumberParentheses Whether a space stands in front of the `(` of a name with its number (`iso (1)`).
 * @property spaceInEmptyBraces Whether a space stands between the braces of an empty pair (`{ }`).
 * @property spaceInEmptyParentheses Whether a space stands between the parentheses of an empty pair (`( )`).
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
    val spaceAroundAssign: Boolean,
    val spaceWithinBraces: Boolean,
    val spaceWithinParentheses: Boolean,
    val spaceBeforeBraces: Boolean,
    val spaceBeforeConstraintParentheses: Boolean,
    val spaceBeforeNumberParentheses: Boolean,
    val spaceInEmptyBraces: Boolean,
    val spaceInEmptyParentheses: Boolean,
    val keepBlankLines: Int,
) {
    /**
     * Reading of the options.
     */
    companion object {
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
                custom.SPACE_AROUND_ASSIGN,
                common.SPACE_WITHIN_BRACES,
                common.SPACE_WITHIN_PARENTHESES,
                custom.SPACE_BEFORE_BRACES,
                custom.SPACE_BEFORE_CONSTRAINT_PARENTHESES,
                custom.SPACE_BEFORE_NUMBER_PARENTHESES,
                custom.SPACE_IN_EMPTY_BRACES,
                custom.SPACE_IN_EMPTY_PARENTHESES,
                common.KEEP_BLANK_LINES_IN_CODE,
            )
        }
    }
}
