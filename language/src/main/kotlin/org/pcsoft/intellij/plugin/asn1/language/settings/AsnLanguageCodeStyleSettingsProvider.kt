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
 * Tells the code style settings of the IDE which options exist for ASN.1 and shows them in the standard tabs:
 * the indent options (indent, continuation indent, tabs) in "Tabs and Indents", the layout of the module header in
 * "Wrapping and Braces" and the space around `::=` in "Spacing". The defaults of the indent options are the ones of
 * Java: 4 spaces, continuation indent 8, no tab characters.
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
                val group = AsnBundle.message("codestyle.group.module-header")
                consumer.showCustomOption(
                    AsnCodeStyleSettings::class.java, AsnCodeStyleSettings.FIELD_OID_WRAP,
                    AsnBundle.message("codestyle.option.oid-wrap"), group,
                    AsnOidWrap.entries.map { AsnBundle.message(it.textKey) }.toTypedArray(),
                    AsnOidWrap.entries.map { it.id }.toIntArray(),
                )
                consumer.showCustomOption(
                    AsnCodeStyleSettings::class.java, AsnCodeStyleSettings.FIELD_DEFINITIONS_WRAP,
                    AsnBundle.message("codestyle.option.definitions-wrap"), group,
                    AsnDefinitionsWrap.entries.map { AsnBundle.message(it.textKey) }.toTypedArray(),
                    AsnDefinitionsWrap.entries.map { it.id }.toIntArray(),
                )
                consumer.showCustomOption(
                    AsnCodeStyleSettings::class.java, AsnCodeStyleSettings.FIELD_BEGIN_WRAP,
                    AsnBundle.message("codestyle.option.begin-wrap"), group,
                    AsnBeginWrap.entries.map { AsnBundle.message(it.textKey) }.toTypedArray(),
                    AsnBeginWrap.entries.map { it.id }.toIntArray(),
                )
            }

            SettingsType.SPACING_SETTINGS -> consumer.showCustomOption(
                AsnCodeStyleSettings::class.java, AsnCodeStyleSettings.FIELD_SPACE_AROUND_ASSIGN,
                AsnBundle.message("codestyle.option.space-around-assign"),
                AsnBundle.message("codestyle.group.assignment"),
            )

            else -> Unit
        }
    }

    /**
     * Sets the defaults of the indent options: indent 4, continuation indent 8, tab size 4, spaces instead of tabs.
     */
    override fun customizeDefaults(
        commonSettings: CommonCodeStyleSettings,
        indentOptions: CommonCodeStyleSettings.IndentOptions,
    ) {
        indentOptions.INDENT_SIZE = 4
        indentOptions.CONTINUATION_INDENT_SIZE = 8
        indentOptions.TAB_SIZE = 4
        indentOptions.USE_TAB_CHARACTER = false
    }

    /**
     * The example of the preview in every tab; it is formatted with the current settings.
     */
    override fun getCodeSample(settingsType: SettingsType): String = CODE_SAMPLE

    private companion object {
        val CODE_SAMPLE: String = """
            Sample-Module { iso(1) identified-organization(3) dod 6 }
            DEFINITIONS
                XER INSTRUCTIONS
                AUTOMATIC TAGS
                EXTENSIBILITY IMPLIED
            ::= BEGIN
                -- a value assignment
                answer INTEGER ::= 42
                shape SEQUENCE {
                    width INTEGER,
                    height INTEGER
                } ::= { width 4, height 2 }
            END
        """.trimIndent()
    }
}
