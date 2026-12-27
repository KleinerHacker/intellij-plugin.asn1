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
import com.intellij.psi.codeStyle.CommonCodeStyleSettings
import com.intellij.psi.codeStyle.LanguageCodeStyleSettingsProvider
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.AsnLanguage

/**
 * Tells the code style settings of the IDE which options exist for ASN.1 and shows them in the standard tabs: the indent
 * options (indent, continuation indent, tabs) in "Tabs and Indents", the right margin (hard wrap, the global value by
 * default), the five switches that align the elements of a wrapped list in columns (structures, classes, the
 * raw notation and the notation of `WITH SYNTAX` of the information objects, `WITH COMPONENTS`) and the switch for the
 * layout of the documentation comments in "Wrapping and Braces"
 * and the spaces in "Spacing": around `::=`, within braces and within
 * parentheses (the standard options of the IDE, the braces renamed because `{ }` are no code braces in ASN.1), in front
 * of the opening braces and parentheses (separately for constraints and named numbers), within empty braces and empty
 * parentheses, around the operators of a constraint (`..`, `|` and `^`, `!`) and around comma and colon (standard options
 * of the IDE). The tab "Blank Lines" has no options of ASN.1 and is not shown.
 *
 * The options that need a number or belong to the module or to the lists between braces are not shown in a standard
 * tab, which cannot show numbers for custom options: they are in the tabs "Module" ([AsnModuleCodeStylePanel]) and
 * "Structures" ([AsnStructuresCodeStylePanel]). The defaults of the indent options are the ones of Java: 4 spaces,
 * continuation indent 8, no tab characters; a space stands within braces (`{ a }`), none within parentheses (`(a)`)
 * and none in front of a colon (`a: 5`).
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
                val alignGroup = AsnBundle.message("codestyle.group.align")
                consumer.showCustomOption(
                    AsnCodeStyleSettings::class.java, AsnCodeStyleSettings.FIELD_ALIGN_STRUCTURES,
                    AsnBundle.message("codestyle.option.align-structures"), alignGroup,
                )
                consumer.showCustomOption(
                    AsnCodeStyleSettings::class.java, AsnCodeStyleSettings.FIELD_ALIGN_CLASSES,
                    AsnBundle.message("codestyle.option.align-classes"), alignGroup,
                )
                consumer.showCustomOption(
                    AsnCodeStyleSettings::class.java, AsnCodeStyleSettings.FIELD_ALIGN_OBJECT_RAW,
                    AsnBundle.message("codestyle.option.align-object-raw"), alignGroup,
                )
                consumer.showCustomOption(
                    AsnCodeStyleSettings::class.java, AsnCodeStyleSettings.FIELD_ALIGN_OBJECT_SYNTAX,
                    AsnBundle.message("codestyle.option.align-object-syntax"), alignGroup,
                )
                consumer.showCustomOption(
                    AsnCodeStyleSettings::class.java, AsnCodeStyleSettings.FIELD_ALIGN_WITH_COMPONENTS,
                    AsnBundle.message("codestyle.option.align-with-components"), alignGroup,
                )
                consumer.showCustomOption(
                    AsnCodeStyleSettings::class.java, AsnCodeStyleSettings.FIELD_FORMAT_DOC_COMMENTS,
                    AsnBundle.message("codestyle.option.format-doc-comments"),
                    AsnBundle.message("codestyle.group.doc-comments"),
                )
            }

            SettingsType.SPACING_SETTINGS -> {
                consumer.showStandardOptions(
                    OPTION_SPACE_WITHIN_BRACES, OPTION_SPACE_WITHIN_PARENTHESES, OPTION_SPACE_WITHIN_BRACKETS,
                    OPTION_SPACE_BEFORE_COMMA, OPTION_SPACE_AFTER_COMMA, OPTION_SPACE_BEFORE_COLON, OPTION_SPACE_AFTER_COLON,
                )
                consumer.renameStandardOption(OPTION_SPACE_WITHIN_BRACES, AsnBundle.message("codestyle.option.space-within-braces"))
                consumer.renameStandardOption(OPTION_SPACE_WITHIN_BRACKETS, AsnBundle.message("codestyle.option.space-within-brackets"))
                consumer.showCustomOption(
                    AsnCodeStyleSettings::class.java, AsnCodeStyleSettings.FIELD_SPACE_AROUND_ASSIGN,
                    AsnBundle.message("codestyle.option.space-around-assign"),
                    AsnBundle.message("codestyle.group.assignment"),
                )
                consumer.showCustomOption(
                    AsnCodeStyleSettings::class.java, AsnCodeStyleSettings.FIELD_SPACE_AROUND_DOT,
                    AsnBundle.message("codestyle.option.space-around-dot"),
                    AsnBundle.message("codestyle.group.object-class-field"),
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
                consumer.showCustomOption(
                    AsnCodeStyleSettings::class.java, AsnCodeStyleSettings.FIELD_SPACE_BEFORE_BRACKETS,
                    AsnBundle.message("codestyle.option.space-before-brackets"), beforeGroup,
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
                consumer.showCustomOption(
                    AsnCodeStyleSettings::class.java, AsnCodeStyleSettings.FIELD_SPACE_IN_EMPTY_BRACKETS,
                    AsnBundle.message("codestyle.option.space-in-empty-brackets"), emptyGroup,
                )
                val constraintGroup = AsnBundle.message("codestyle.group.constraint-operators")
                consumer.showCustomOption(
                    AsnCodeStyleSettings::class.java, AsnCodeStyleSettings.FIELD_SPACE_AROUND_RANGE,
                    AsnBundle.message("codestyle.option.space-around-range"), constraintGroup,
                )
                consumer.showCustomOption(
                    AsnCodeStyleSettings::class.java, AsnCodeStyleSettings.FIELD_SPACE_AROUND_SET_OPERATORS,
                    AsnBundle.message("codestyle.option.space-around-set-operators"), constraintGroup,
                )
                consumer.showCustomOption(
                    AsnCodeStyleSettings::class.java, AsnCodeStyleSettings.FIELD_SPACE_AROUND_EXCEPTION_MARK,
                    AsnBundle.message("codestyle.option.space-around-exception-mark"), constraintGroup,
                )
            }

            else -> Unit
        }
    }

    /**
     * Sets the defaults that differ from the ones of the IDE: the indent options (indent 4, continuation indent 8,
     * tab size 4, spaces instead of tabs), the space within braces (on) and within parentheses (off) and no space in
     * front of a colon.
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
        commonSettings.SPACE_BEFORE_COLON = false
    }

    /**
     * The example of the preview in every tab; it is formatted with the current settings. The example of the tab
     * "Spacing" has more lines to show its options: an empty pair of parentheses is not valid ASN.1, which has no empty
     * parentheses, but the formatter works on any text.
     */
    override fun getCodeSample(settingsType: SettingsType): String =
        if (settingsType == SettingsType.SPACING_SETTINGS) SPACING_SAMPLE else CODE_SAMPLE

    /**
     * The names of the standard options of the IDE that are shown in the tabs "Spacing" and "Wrapping and Braces".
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
         * The standard option "space within brackets" of the IDE, shown for the groups of a `WITH SYNTAX` list.
         */
        const val OPTION_SPACE_WITHIN_BRACKETS: String = "SPACE_WITHIN_BRACKETS"

        /**
         * The standard option "space before comma" of the IDE.
         */
        const val OPTION_SPACE_BEFORE_COMMA: String = "SPACE_BEFORE_COMMA"

        /**
         * The standard option "space after comma" of the IDE.
         */
        const val OPTION_SPACE_AFTER_COMMA: String = "SPACE_AFTER_COMMA"

        /**
         * The standard option "space before colon" of the IDE.
         */
        const val OPTION_SPACE_BEFORE_COLON: String = "SPACE_BEFORE_COLON"

        /**
         * The standard option "space after colon" of the IDE.
         */
        const val OPTION_SPACE_AFTER_COLON: String = "SPACE_AFTER_COLON"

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
                shape SEQUENCE { width INTEGER, height INTEGER } ::= { width 4, height 2 }
                person SEQUENCE { name UTF8String, age INTEGER OPTIONAL, active BOOLEAN DEFAULT TRUE } ::= { name "Max", age 42 }
                limited SEQUENCE { a INTEGER, bbb INTEGER } (WITH COMPONENTS { a PRESENT, bbb ABSENT }) ::= { a 1 }

                /**
                 * An operation of the interface.
                 * @field code: how the operation is called
                 * @field Argument: what it is called with
                 * @note a class assignment
                 */
                Operation ::= CLASS { &code INTEGER UNIQUE, &Argument OPTIONAL }
                    WITH SYNTAX { CODE &code [ARGUMENT &Argument] }

                -- an information object
                openDoor Operation ::= { CODE 1 ARGUMENT BOOLEAN }
                closeDoor Operation ::= { &code 2, &Argument BOOLEAN }

                -- an information object set
                Doors Operation ::= { openDoor | closeDoor, ... }

            END
        """.trimIndent()

        private val SPACING_SAMPLE: String = """
            Sample-Module { iso(1) identified-organization(3) dod 6 }
            DEFINITIONS AUTOMATIC TAGS ::= BEGIN

                answer INTEGER ::= 42
                limited INTEGER (0..10 | 20..30) ::= 5
                checked INTEGER (1..100 ! 5) ::= 5
                nothing SEQUENCE { } ::= { }
                shape SEQUENCE { width INTEGER, height INTEGER } ::= { width 4, height 2 }
                pick CHOICE { name UTF8String, number INTEGER } ::= number: 5
                blank INTEGER ( ) ::= 0
                Operation ::= CLASS { &code INTEGER UNIQUE, &Argument OPTIONAL } WITH SYNTAX { CODE &code [ARGUMENT &Argument] [ ] }
                invoke SEQUENCE { opcode Operation.&code ({Operations}) } ::= { opcode 1 }

            END
        """.trimIndent()
    }
}
