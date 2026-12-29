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

import com.intellij.application.options.CodeStyle
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.AsnLanguage

/**
 * Tests for [AsnCodeStyleSettingsProvider], the registration of the code style page of ASN.1.
 */
class AsnCodeStyleSettingsProviderTest : BasePlatformTestCase() {
    /**
     * Use case: the IDE opens Settings > Editor > Code Style and builds the id of every page. Without a language the
     * provider falls back to the display name and the IDE reports a plugin error.
     * Expected: the provider names the language ASN.1 and the display name of the page.
     */
    fun testProviderNamesItsLanguage() {
        val provider = AsnCodeStyleSettingsProvider()

        assertSame(AsnLanguage, provider.language)
        assertEquals(AsnBundle.message("codestyle.display-name"), provider.configurableDisplayName)
    }

    /**
     * Use case: the code style settings of a project are created, which asks every provider for its custom settings.
     * Expected: the settings of ASN.1 are there, created by the provider.
     */
    fun testCustomSettingsAreCreated() {
        val settings = CodeStyle.getSettings(project)

        assertNotNull(settings.getCustomSettings(AsnCodeStyleSettings::class.java))
        assertTrue(AsnCodeStyleSettingsProvider().createCustomSettings(settings) is AsnCodeStyleSettings)
    }

    /**
     * Use case: the IDE opens the page ASN.1 in Settings > Editor > Code Style.
     * Expected: the page is created and builds its tabbed component, it takes over the settings without a change and does
     * not report one.
     */
    fun testPageIsCreated() {
        val settings = CodeStyle.createTestSettings(CodeStyle.getSettings(project))
        val configurable = AsnCodeStyleSettingsProvider().createConfigurable(settings, settings)

        try {
            assertNotNull(configurable.createComponent())
            configurable.reset()
            assertFalse(configurable.isModified)
        } finally {
            configurable.disposeUIResources()
        }
    }

    /**
     * Use case: the code samples of the tabs of the page are shown as the preview and formatted with the current settings.
     * Expected: the sample of the tab "Wrapping and Braces" has a structure with `OPTIONAL` and `DEFAULT`, a class and a
     * `WITH COMPONENTS` constraint, so the three switches of the alignment in columns have something to show.
     */
    fun testWrappingSampleShowsEveryAlignedKind() {
        val sample = AsnLanguageCodeStyleSettingsProvider().getCodeSample(
            com.intellij.psi.codeStyle.LanguageCodeStyleSettingsProvider.SettingsType.WRAPPING_AND_BRACES_SETTINGS,
        )

        assertTrue(sample, sample.contains("OPTIONAL"))
        assertTrue(sample, sample.contains("DEFAULT"))
        assertTrue(sample, sample.contains("CLASS {"))
        assertTrue(sample, sample.contains("WITH SYNTAX"))
        assertTrue(sample, sample.contains("WITH COMPONENTS"))
        assertTrue(sample, sample.contains("@field code:"))
    }
}
