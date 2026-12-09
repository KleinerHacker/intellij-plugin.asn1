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

import com.intellij.application.options.CodeStyleAbstractConfigurable
import com.intellij.application.options.CodeStyleAbstractPanel
import com.intellij.application.options.TabbedLanguageCodeStylePanel
import com.intellij.lang.Language
import com.intellij.psi.codeStyle.CodeStyleConfigurable
import com.intellij.psi.codeStyle.CodeStyleSettings
import com.intellij.psi.codeStyle.CodeStyleSettingsProvider
import com.intellij.psi.codeStyle.CustomCodeStyleSettings
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.AsnLanguage

/**
 * Registers the [AsnCodeStyleSettings] and the page Settings > Editor > Code Style > ASN.1. The tabs of the page are
 * the standard ones of the IDE (tabs and indents, spacing, wrapping and braces), which options they show is decided by
 * [AsnLanguageCodeStyleSettingsProvider], and two of ASN.1 itself: "Module" ([AsnModuleCodeStylePanel]) and "Structures"
 * ([AsnStructuresCodeStylePanel]).
 */
class AsnCodeStyleSettingsProvider : CodeStyleSettingsProvider() {
    /**
     * The settings object holding the ASN.1 specific options of [settings].
     */
    override fun createCustomSettings(settings: CodeStyleSettings): CustomCodeStyleSettings =
        AsnCodeStyleSettings(settings)

    /**
     * The language of the page: ASN.1. The IDE builds the id of the page from it, otherwise it falls back to the
     * display name and reports a plugin error when the page is opened.
     */
    override fun getLanguage(): Language = AsnLanguage

    /**
     * The name of the page in the code style settings.
     */
    override fun getConfigurableDisplayName(): String = AsnBundle.message("codestyle.display-name")

    /**
     * The page: the tabbed panel of the ASN.1 language on [modelSettings], with [settings] as the stored state.
     */
    override fun createConfigurable(settings: CodeStyleSettings, modelSettings: CodeStyleSettings): CodeStyleConfigurable =
        object : CodeStyleAbstractConfigurable(settings, modelSettings, AsnBundle.message("codestyle.display-name")) {
            override fun createPanel(settings: CodeStyleSettings): CodeStyleAbstractPanel =
                AsnCodeStylePanel(currentSettings, settings)
        }

    /**
     * The panel with the tabs of the ASN.1 language: the standard tabs for the indent, the spaces and the right margin,
     * which are created from [AsnLanguageCodeStyleSettingsProvider], then "Module" and "Structures". The tab "Blank
     * Lines" of the IDE is left out, it would have no option.
     */
    private class AsnCodeStylePanel(currentSettings: CodeStyleSettings, settings: CodeStyleSettings) :
        TabbedLanguageCodeStylePanel(AsnLanguage, currentSettings, settings) {
        /**
         * Adds the tabs in their order.
         */
        override fun initTabs(settings: CodeStyleSettings) {
            addIndentOptionsTab(settings)
            addSpacesTab(settings)
            addWrappingAndBracesTab(settings)
            addTab(AsnModuleCodeStylePanel(currentSettings, settings))
            addTab(AsnStructuresCodeStylePanel(currentSettings, settings))
        }
    }
}
