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
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnBeginWrap
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnCodeStyleSettings
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnDefinitionsWrap
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnOidWrap

/**
 * The code style options the formatter works with, read once per formatting from the [CodeStyleSettings]. The indent
 * is not part of it: the blocks only say "one indent", its size and the use of tabs are the standard indent options of
 * the IDE.
 *
 * @property oidWrap The layout of the object identifier in the module header.
 * @property definitionsWrap The layout of the elements behind `DEFINITIONS`.
 * @property beginWrap The position of `BEGIN`.
 * @property spaceAroundAssign Whether a space stands before and behind every `::=`.
 * @property keepBlankLines The number of blank lines that are kept between two lines.
 */
internal class AsnFormattingOptions(
    val oidWrap: AsnOidWrap,
    val definitionsWrap: AsnDefinitionsWrap,
    val beginWrap: AsnBeginWrap,
    val spaceAroundAssign: Boolean,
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
            return AsnFormattingOptions(
                custom.oidWrap,
                custom.definitionsWrap,
                custom.beginWrap,
                custom.SPACE_AROUND_ASSIGN,
                settings.getCommonSettings(AsnLanguage).KEEP_BLANK_LINES_IN_CODE,
            )
        }
    }
}
