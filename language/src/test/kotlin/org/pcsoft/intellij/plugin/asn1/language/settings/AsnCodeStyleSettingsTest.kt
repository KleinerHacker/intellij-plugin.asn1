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
import com.intellij.psi.PsiErrorElement
import com.intellij.psi.codeStyle.CodeStyleSettingsCustomizable
import com.intellij.psi.codeStyle.CustomCodeStyleSettings
import com.intellij.psi.codeStyle.LanguageCodeStyleSettingsProvider
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.jdom.Element
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType
import org.pcsoft.intellij.plugin.asn1.language.AsnLanguage

/**
 * Tests for the code style settings of ASN.1: [AsnCodeStyleSettings] with its defaults and its persistence, the
 * option enums and what [AsnLanguageCodeStyleSettingsProvider] shows in the tabs of the settings page.
 */
class AsnCodeStyleSettingsTest : BasePlatformTestCase() {
    /**
     * Registration of the options the provider reports to the settings page, per field name.
     */
    private class RecordingCustomizer : CodeStyleSettingsCustomizable {
        class Option(val title: String, val group: String?, val options: List<Any?>)

        val options = LinkedHashMap<String, Option>()
        val standardOptions = ArrayList<String>()

        override fun showAllStandardOptions() = Unit

        override fun showStandardOptions(vararg optionNames: String) {
            standardOptions += optionNames
        }

        override fun showCustomOption(
            settingsClass: Class<out CustomCodeStyleSettings>,
            fieldName: String,
            title: String,
            groupName: String?,
            vararg options: Any?,
        ) {
            this.options[fieldName] = Option(title, groupName, options.toList())
        }
    }

    private fun customizedFor(type: LanguageCodeStyleSettingsProvider.SettingsType): RecordingCustomizer {
        val provider = checkNotNull(LanguageCodeStyleSettingsProvider.forLanguage(AsnLanguage))
        return RecordingCustomizer().also { provider.customizeSettings(it, type) }
    }

    /**
     * Use case: the code style settings of a project that has not been changed.
     * Expected: the object identifier in one line, the elements behind `DEFINITIONS` in one line if there is only one,
     * `BEGIN` in the line of `::=`, a space around `::=`, a space within braces but none within parentheses, a space
     * before the braces of a type and of a value and before the parentheses of a constraint but none before the
     * parentheses of a named number, a space within empty braces but none within empty parentheses.
     */
    fun testDefaults() {
        val settings = CodeStyle.getSettings(project)
        val custom = settings.getCustomSettings(AsnCodeStyleSettings::class.java)
        val common = settings.getCommonSettings(AsnLanguage)

        assertEquals(AsnOidWrap.SINGLE_LINE, custom.oidWrap)
        assertEquals(AsnDefinitionsWrap.SINGLE_LINE_IF_ONE, custom.definitionsWrap)
        assertEquals(AsnBeginWrap.SAME_LINE, custom.beginWrap)
        assertTrue(custom.SPACE_AROUND_ASSIGN)
        assertTrue(common.SPACE_WITHIN_BRACES)
        assertFalse(common.SPACE_WITHIN_PARENTHESES)
        assertTrue(custom.SPACE_BEFORE_TYPE_BRACES)
        assertTrue(custom.SPACE_BEFORE_VALUE_BRACES)
        assertTrue(custom.SPACE_BEFORE_CONSTRAINT_PARENTHESES)
        assertFalse(custom.SPACE_BEFORE_NUMBER_PARENTHESES)
        assertTrue(custom.SPACE_IN_EMPTY_BRACES)
        assertFalse(custom.SPACE_IN_EMPTY_PARENTHESES)
    }

    /**
     * Use case: the standard indent options of ASN.1 without any change by the user.
     * Expected: the defaults of Java, indent 4, continuation indent 8, tab size 4, spaces instead of tabs.
     */
    fun testIndentDefaultsAreTheOnesOfJava() {
        val options = CodeStyle.getSettings(project).getCommonSettings(AsnLanguage).initIndentOptions()

        assertEquals(4, options.INDENT_SIZE)
        assertEquals(8, options.CONTINUATION_INDENT_SIZE)
        assertEquals(4, options.TAB_SIZE)
        assertFalse(options.USE_TAB_CHARACTER)
    }

    /**
     * Use case: a settings file holds an id that no option has, e.g. written by a newer version of the plugin.
     * Expected: the default option is taken, nothing fails.
     */
    fun testUnknownIdFallsBackToTheDefault() {
        assertEquals(AsnOidWrap.SINGLE_LINE, AsnOidWrap.of(99))
        assertEquals(AsnDefinitionsWrap.SINGLE_LINE_IF_ONE, AsnDefinitionsWrap.of(-1))
        assertEquals(AsnBeginWrap.SAME_LINE, AsnBeginWrap.of(42))
    }

    /**
     * Use case: the ids of the options are persisted, so they must be unique per enum and every option must find
     * itself again.
     * Expected: lookup by the id gives back the option.
     */
    fun testIdsAreUniqueAndFound() {
        for (option in AsnOidWrap.entries) assertSame(option, AsnOidWrap.of(option.id))
        for (option in AsnDefinitionsWrap.entries) assertSame(option, AsnDefinitionsWrap.of(option.id))
        for (option in AsnBeginWrap.entries) assertSame(option, AsnBeginWrap.of(option.id))
        assertEquals(AsnOidWrap.entries.size, AsnOidWrap.entries.map { it.id }.toSet().size)
        assertEquals(AsnDefinitionsWrap.entries.size, AsnDefinitionsWrap.entries.map { it.id }.toSet().size)
        assertEquals(AsnBeginWrap.entries.size, AsnBeginWrap.entries.map { it.id }.toSet().size)
    }

    /**
     * Use case: changed options are saved to the settings file and read again.
     * Expected: every changed option has its value again after reading, the others have their default.
     */
    fun testSettingsAreWrittenAndRead() {
        val container = CodeStyle.createTestSettings(null)
        val changed = AsnCodeStyleSettings(container)
        changed.OID_WRAP = AsnOidWrap.WRAPPED.id
        changed.DEFINITIONS_WRAP = AsnDefinitionsWrap.ALWAYS_WRAPPED.id
        changed.BEGIN_WRAP = AsnBeginWrap.NEW_LINE.id
        changed.SPACE_AROUND_ASSIGN = false
        changed.SPACE_BEFORE_TYPE_BRACES = false
        changed.SPACE_BEFORE_VALUE_BRACES = false
        changed.SPACE_BEFORE_CONSTRAINT_PARENTHESES = false
        changed.SPACE_BEFORE_NUMBER_PARENTHESES = true
        changed.SPACE_IN_EMPTY_BRACES = false
        changed.SPACE_IN_EMPTY_PARENTHESES = true
        val element = Element("code_scheme")

        changed.writeExternal(element, AsnCodeStyleSettings(container))
        val read = AsnCodeStyleSettings(container)
        read.readExternal(element)

        assertEquals(AsnOidWrap.WRAPPED, read.oidWrap)
        assertEquals(AsnDefinitionsWrap.ALWAYS_WRAPPED, read.definitionsWrap)
        assertEquals(AsnBeginWrap.NEW_LINE, read.beginWrap)
        assertFalse(read.SPACE_AROUND_ASSIGN)
        assertFalse(read.SPACE_BEFORE_TYPE_BRACES)
        assertFalse(read.SPACE_BEFORE_VALUE_BRACES)
        assertFalse(read.SPACE_BEFORE_CONSTRAINT_PARENTHESES)
        assertTrue(read.SPACE_BEFORE_NUMBER_PARENTHESES)
        assertFalse(read.SPACE_IN_EMPTY_BRACES)
        assertTrue(read.SPACE_IN_EMPTY_PARENTHESES)
    }

    /**
     * Use case: the settings page asks the provider which options the tab "Wrapping and Braces" shows.
     * Expected: the three header layouts as selections (their labels and ids), all in the group "Module header".
     */
    fun testWrappingTabShowsTheHeaderOptions() {
        val options = customizedFor(LanguageCodeStyleSettingsProvider.SettingsType.WRAPPING_AND_BRACES_SETTINGS).options

        assertEquals(
            listOf(
                AsnCodeStyleSettings.FIELD_OID_WRAP,
                AsnCodeStyleSettings.FIELD_DEFINITIONS_WRAP,
                AsnCodeStyleSettings.FIELD_BEGIN_WRAP,
            ),
            options.keys.toList(),
        )
        val oid = options.getValue(AsnCodeStyleSettings.FIELD_OID_WRAP)
        assertEquals(AsnBundle.message("codestyle.option.oid-wrap"), oid.title)
        assertEquals(AsnBundle.message("codestyle.group.module-header"), oid.group)
        assertEquals(AsnOidWrap.entries.map { AsnBundle.message(it.textKey) }, (oid.options[0] as Array<*>).toList())
        assertEquals(AsnOidWrap.entries.map { it.id }, (oid.options[1] as IntArray).toList())
    }

    /**
     * Use case: the settings page asks the provider which options the tab "Spacing" shows.
     * Expected: the space within braces and within parentheses as standard options of the IDE, the space around `::=`
     * the four spaces in front of an opening brace or parenthesis (type, value, constraint, named number) in the group
     * "Before opening brackets" and the space within empty braces and empty parentheses in the group "Within empty
     * brackets", all as switches (checkboxes, no selection values).
     */
    fun testSpacingTabShowsTheSpaceOptions() {
        val customizer = customizedFor(LanguageCodeStyleSettingsProvider.SettingsType.SPACING_SETTINGS)
        val options = customizer.options

        assertEquals(listOf("SPACE_WITHIN_BRACES", "SPACE_WITHIN_PARENTHESES"), customizer.standardOptions)
        assertEquals(
            listOf(
                AsnCodeStyleSettings.FIELD_SPACE_AROUND_ASSIGN,
                AsnCodeStyleSettings.FIELD_SPACE_BEFORE_TYPE_BRACES,
                AsnCodeStyleSettings.FIELD_SPACE_BEFORE_VALUE_BRACES,
                AsnCodeStyleSettings.FIELD_SPACE_BEFORE_CONSTRAINT_PARENTHESES,
                AsnCodeStyleSettings.FIELD_SPACE_BEFORE_NUMBER_PARENTHESES,
                AsnCodeStyleSettings.FIELD_SPACE_IN_EMPTY_BRACES,
                AsnCodeStyleSettings.FIELD_SPACE_IN_EMPTY_PARENTHESES,
            ),
            options.keys.toList(),
        )
        assertTrue(options.values.all { it.options.isEmpty() })
        for (field in listOf(
            AsnCodeStyleSettings.FIELD_SPACE_BEFORE_TYPE_BRACES,
            AsnCodeStyleSettings.FIELD_SPACE_BEFORE_VALUE_BRACES,
            AsnCodeStyleSettings.FIELD_SPACE_BEFORE_CONSTRAINT_PARENTHESES,
            AsnCodeStyleSettings.FIELD_SPACE_BEFORE_NUMBER_PARENTHESES,
        )) {
            assertEquals(AsnBundle.message("codestyle.group.before-brackets"), options.getValue(field).group)
        }
        assertEquals(
            AsnBundle.message("codestyle.group.empty-brackets"),
            options.getValue(AsnCodeStyleSettings.FIELD_SPACE_IN_EMPTY_BRACES).group,
        )
        assertEquals(
            AsnBundle.message("codestyle.group.empty-brackets"),
            options.getValue(AsnCodeStyleSettings.FIELD_SPACE_IN_EMPTY_PARENTHESES).group,
        )
    }

    /**
     * Use case: the settings page asks the provider for the other tabs.
     * Expected: no own options there.
     */
    fun testOtherTabsHaveNoOwnOptions() {
        for (type in listOf(
            LanguageCodeStyleSettingsProvider.SettingsType.INDENT_SETTINGS,
            LanguageCodeStyleSettingsProvider.SettingsType.BLANK_LINES_SETTINGS,
        )) {
            val customizer = customizedFor(type)

            assertTrue(customizer.options.isEmpty())
            assertTrue(customizer.standardOptions.isEmpty())
        }
    }

    /**
     * Use case: the preview of the settings page shows the code sample of the provider, which is then formatted.
     * Expected: the sample is valid ASN.1 (no parser error) with a header of three elements, so every option is
     * visible in it.
     */
    fun testCodeSampleIsValidAsn() {
        val provider = checkNotNull(LanguageCodeStyleSettingsProvider.forLanguage(AsnLanguage))
        val sample = checkNotNull(
            provider.getCodeSample(LanguageCodeStyleSettingsProvider.SettingsType.WRAPPING_AND_BRACES_SETTINGS),
        )

        val file = myFixture.configureByText(AsnFileType, sample)

        assertEquals(emptyList<PsiErrorElement>(), PsiTreeUtil.findChildrenOfType(file, PsiErrorElement::class.java).toList())
        assertTrue(sample.contains("XER INSTRUCTIONS") && sample.contains("AUTOMATIC TAGS") && sample.contains("EXTENSIBILITY IMPLIED"))
    }
}
