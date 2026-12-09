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

import com.intellij.lang.Language
import com.intellij.psi.codeStyle.CodeStyleSettingsCustomizable
import com.intellij.psi.codeStyle.CodeStyleSettingsCustomizableOptions
import com.intellij.psi.codeStyle.CommonCodeStyleSettings
import com.intellij.psi.codeStyle.LanguageCodeStyleSettingsProvider
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.AsnLanguage

/**
 * Tells the code style settings of the IDE which options exist for ASN.1 and shows them in the standard tabs:
 * the indent options (indent, continuation indent, tabs) in "Tabs and Indents", the right margin (hard wrap, the global
 * value by default), the layout of the module header and the switch for further blank lines behind `BEGIN` and in front
 * of `END` in "Wrapping and Braces", the number of those blank lines in "Blank Lines" and the spaces in "Spacing": around
 * `::=`, within braces and within parentheses (the standard
 * options of the IDE, the braces renamed because `{ }` are no code braces in ASN.1), in front of the opening braces and
 * parentheses (separately for constraints and named numbers) and within empty braces and empty parentheses. The
 * defaults of the indent options are the ones of Java: 4 spaces, continuation indent 8, no tab characters; a space
 * stands within braces (`{ a }`), none within parentheses (`(a)`).
 */
class AsnLanguageCodeStyleSettingsProvider : LanguageCodeStyleSettingsProvider() {
    /**
     * The language these settings are made for: ASN.1.
     */
    override fun getLanguage(): Language = AsnLanguage

    /**
     * Registers the options of the tab [settingsType]; the other tabs stay without own options.
     */
    override fun customizeSettings(consumer: CodeStyleSettingsCustomizable, settingsType: SettingsType) {
        when (settingsType) {
            SettingsType.WRAPPING_AND_BRACES_SETTINGS -> {
                consumer.showStandardOptions(OPTION_RIGHT_MARGIN)
                val group = AsnBundle.message("codestyle.group.module-header")
                consumer.showCustomOption(
                    AsnCodeStyleSettings::class.java, AsnCodeStyleSettings.FIELD_OID_POSITION,
                    AsnBundle.message("codestyle.option.oid-position"), group,
                    AsnOidPosition.entries.map { AsnBundle.message(it.textKey) }.toTypedArray(),
                    AsnOidPosition.entries.map { it.id }.toIntArray(),
                )
                consumer.showCustomOption(
                    AsnCodeStyleSettings::class.java, AsnCodeStyleSettings.FIELD_OID_WRAP,
                    AsnBundle.message("codestyle.option.oid-wrap"), group,
                    AsnOidWrap.entries.map { AsnBundle.message(it.textKey) }.toTypedArray(),
                    AsnOidWrap.entries.map { it.id }.toIntArray(),
                )
                consumer.showCustomOption(
                    AsnCodeStyleSettings::class.java, AsnCodeStyleSettings.FIELD_DEFINITIONS_POSITION,
                    AsnBundle.message("codestyle.option.definitions-position"), group,
                    AsnDefinitionsPosition.entries.map { AsnBundle.message(it.textKey) }.toTypedArray(),
                    AsnDefinitionsPosition.entries.map { it.id }.toIntArray(),
                )
                consumer.showCustomOption(
                    AsnCodeStyleSettings::class.java, AsnCodeStyleSettings.FIELD_DEFINITIONS_WRAP,
                    AsnBundle.message("codestyle.option.definitions-wrap"), group,
                    AsnDefinitionsWrap.entries.map { AsnBundle.message(it.textKey) }.toTypedArray(),
                    AsnDefinitionsWrap.entries.map { it.id }.toIntArray(),
                )
                consumer.showCustomOption(
                    AsnCodeStyleSettings::class.java, AsnCodeStyleSettings.FIELD_ASSIGN_POSITION,
                    AsnBundle.message("codestyle.option.assign-position"), group,
                    AsnAssignPosition.entries.map { AsnBundle.message(it.textKey) }.toTypedArray(),
                    AsnAssignPosition.entries.map { it.id }.toIntArray(),
                )
                consumer.showCustomOption(
                    AsnCodeStyleSettings::class.java, AsnCodeStyleSettings.FIELD_BEGIN_WRAP,
                    AsnBundle.message("codestyle.option.begin-wrap"), group,
                    AsnBeginWrap.entries.map { AsnBundle.message(it.textKey) }.toTypedArray(),
                    AsnBeginWrap.entries.map { it.id }.toIntArray(),
                )
                consumer.showCustomOption(
                    AsnCodeStyleSettings::class.java, AsnCodeStyleSettings.FIELD_KEEP_EXTRA_BLANK_LINES,
                    AsnBundle.message("codestyle.option.keep-extra-blank-lines"),
                    AsnBundle.message("codestyle.group.module-body"),
                )
            }

            SettingsType.BLANK_LINES_SETTINGS -> {
                val group = CodeStyleSettingsCustomizableOptions.getInstance().BLANK_LINES
                consumer.showCustomOption(
                    AsnCodeStyleSettings::class.java, AsnCodeStyleSettings.FIELD_BLANK_LINES_AFTER_BEGIN,
                    AsnBundle.message("codestyle.option.blank-lines-after-begin"), group,
                )
                consumer.showCustomOption(
                    AsnCodeStyleSettings::class.java, AsnCodeStyleSettings.FIELD_BLANK_LINES_BEFORE_END,
                    AsnBundle.message("codestyle.option.blank-lines-before-end"), group,
                )
            }

            SettingsType.SPACING_SETTINGS -> {
                consumer.showStandardOptions(OPTION_SPACE_WITHIN_BRACES, OPTION_SPACE_WITHIN_PARENTHESES)
                consumer.renameStandardOption(OPTION_SPACE_WITHIN_BRACES, AsnBundle.message("codestyle.option.space-within-braces"))
                consumer.showCustomOption(
                    AsnCodeStyleSettings::class.java, AsnCodeStyleSettings.FIELD_SPACE_AROUND_ASSIGN,
                    AsnBundle.message("codestyle.option.space-around-assign"),
                    AsnBundle.message("codestyle.group.assignment"),
                )
                val beforeGroup = AsnBundle.message("codestyle.group.before-brackets")
                consumer.showCustomOption(
                    AsnCodeStyleSettings::class.java, AsnCodeStyleSettings.FIELD_SPACE_BEFORE_BRACES,
                    AsnBundle.message("codestyle.option.space-before-braces"), beforeGroup,
                )
                consumer.showCustomOption(
                    AsnCodeStyleSettings::class.java, AsnCodeStyleSettings.FIELD_SPACE_BEFORE_CONSTRAINT_PARENTHESES,
                    AsnBundle.message("codestyle.option.space-before-constraint-parentheses"), beforeGroup,
                )
                consumer.showCustomOption(
                    AsnCodeStyleSettings::class.java, AsnCodeStyleSettings.FIELD_SPACE_BEFORE_NUMBER_PARENTHESES,
                    AsnBundle.message("codestyle.option.space-before-number-parentheses"), beforeGroup,
                )
                val emptyGroup = AsnBundle.message("codestyle.group.empty-brackets")
                consumer.showCustomOption(
                    AsnCodeStyleSettings::class.java, AsnCodeStyleSettings.FIELD_SPACE_IN_EMPTY_BRACES,
                    AsnBundle.message("codestyle.option.space-in-empty-braces"), emptyGroup,
                )
                consumer.showCustomOption(
                    AsnCodeStyleSettings::class.java, AsnCodeStyleSettings.FIELD_SPACE_IN_EMPTY_PARENTHESES,
                    AsnBundle.message("codestyle.option.space-in-empty-parentheses"), emptyGroup,
                )
            }

            else -> Unit
        }
    }

    /**
     * Sets the defaults that differ from the ones of the IDE: the indent options (indent 4, continuation indent 8,
     * tab size 4, spaces instead of tabs) and the space within braces (on) and within parentheses (off).
     */
    override fun customizeDefaults(
        commonSettings: CommonCodeStyleSettings,
        indentOptions: CommonCodeStyleSettings.IndentOptions,
    ) {
        indentOptions.INDENT_SIZE = 4
        indentOptions.CONTINUATION_INDENT_SIZE = 8
        indentOptions.TAB_SIZE = 4
        indentOptions.USE_TAB_CHARACTER = false
        commonSettings.SPACE_WITHIN_BRACES = true
        commonSettings.SPACE_WITHIN_PARENTHESES = false
    }

    /**
     * The example of the preview in every tab; it is formatted with the current settings. The example of the tab
     * "Spacing" has one more line with an empty pair of parentheses to show its option: this is not valid ASN.1, which has
     * no empty parentheses, but the formatter works on any text.
     */
    override fun getCodeSample(settingsType: SettingsType): String =
        if (settingsType == SettingsType.SPACING_SETTINGS) SPACING_SAMPLE else CODE_SAMPLE

    /**
     * The names of the standard options of the IDE that are shown in the tab "Spacing".
     */
    companion object {
        /**
         * The standard option "space within braces" of the IDE.
         */
        const val OPTION_SPACE_WITHIN_BRACES: String = "SPACE_WITHIN_BRACES"

        /**
         * The standard option "space within parentheses" of the IDE.
         */
        const val OPTION_SPACE_WITHIN_PARENTHESES: String = "SPACE_WITHIN_PARENTHESES"

        /**
         * The standard option "hard wrap at" (the right margin) of the IDE, shown in the tab "Wrapping and Braces". It is
         * `-1` by default, which stands for the global setting.
         */
        const val OPTION_RIGHT_MARGIN: String = "RIGHT_MARGIN"

        private val CODE_SAMPLE: String = """
            Sample-Module { iso(1) identified-organization(3) dod 6 }
            DEFINITIONS
                XER INSTRUCTIONS
                AUTOMATIC TAGS
                EXTENSIBILITY IMPLIED
            ::= BEGIN


                -- a value assignment
                answer INTEGER ::= 42
                limited INTEGER (0..10) ::= 5
                nothing SEQUENCE { } ::= { }
                shape SEQUENCE {
                    width INTEGER,
                    height INTEGER
                } ::= { width 4, height 2 }


            END
        """.trimIndent()

        private val SPACING_SAMPLE: String =
            CODE_SAMPLE.replace("} ::= { width 4, height 2 }", "} ::= { width 4, height 2 }\n    blank INTEGER ( ) ::= 0")
    }
}
