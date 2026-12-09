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
import com.intellij.psi.codeStyle.CodeStyleSettingsCustomizableOptions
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
        val renamedOptions = LinkedHashMap<String, String>()

        override fun showAllStandardOptions() = Unit

        override fun renameStandardOption(fieldName: String, newTitle: String) {
            renamedOptions[fieldName] = newTitle
        }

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
     * Expected: the object identifier in one line, `DEFINITIONS` and `::=` in a new line, the elements behind
     * it in one line if there is only one,
     * `BEGIN` in the line of `::=`, a space around `::=`, a space within braces but none within parentheses, a space
     * before braces and before the parentheses of a constraint but none before the
     * parentheses of a named number, a space within empty braces but none within empty parentheses, the right margin
     * of the global setting (-1), one blank line behind `BEGIN` and in front of `END`, further blank lines removed.
     */
    fun testDefaults() {
        val settings = CodeStyle.getSettings(project)
        val custom = settings.getCustomSettings(AsnCodeStyleSettings::class.java)
        val common = settings.getCommonSettings(AsnLanguage)

        assertEquals(AsnOidWrap.SINGLE_LINE, custom.oidWrap)
        assertEquals(AsnOidPosition.SAME_LINE, custom.oidPosition)
        assertEquals(AsnDefinitionsWrap.SINGLE_LINE_IF_ONE, custom.definitionsWrap)
        assertEquals(AsnBeginWrap.SAME_LINE, custom.beginWrap)
        assertEquals(AsnDefinitionsPosition.NEW_LINE, custom.definitionsPosition)
        assertEquals(AsnAssignPosition.NEW_LINE, custom.assignPosition)
        assertEquals(-1, common.RIGHT_MARGIN)
        assertTrue(custom.SPACE_AROUND_ASSIGN)
        assertTrue(common.SPACE_WITHIN_BRACES)
        assertFalse(common.SPACE_WITHIN_PARENTHESES)
        assertTrue(custom.SPACE_BEFORE_BRACES)
        assertTrue(custom.SPACE_BEFORE_CONSTRAINT_PARENTHESES)
        assertFalse(custom.SPACE_BEFORE_NUMBER_PARENTHESES)
        assertTrue(custom.SPACE_IN_EMPTY_BRACES)
        assertFalse(custom.SPACE_IN_EMPTY_PARENTHESES)
        assertEquals(1, custom.BLANK_LINES_AFTER_BEGIN)
        assertEquals(1, custom.BLANK_LINES_BEFORE_END)
        assertFalse(custom.KEEP_EXTRA_BLANK_LINES)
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
        assertEquals(AsnOidPosition.SAME_LINE, AsnOidPosition.of(99))
        assertEquals(AsnDefinitionsWrap.SINGLE_LINE_IF_ONE, AsnDefinitionsWrap.of(-1))
        assertEquals(AsnBeginWrap.SAME_LINE, AsnBeginWrap.of(42))
        assertEquals(AsnDefinitionsPosition.NEW_LINE, AsnDefinitionsPosition.of(7))
        assertEquals(AsnAssignPosition.NEW_LINE, AsnAssignPosition.of(7))
    }

    /**
     * Use case: the ids of the options are persisted, so they must be unique per enum and every option must find
     * itself again.
     * Expected: lookup by the id gives back the option.
     */
    fun testIdsAreUniqueAndFound() {
        for (option in AsnOidWrap.entries) assertSame(option, AsnOidWrap.of(option.id))
        for (option in AsnOidPosition.entries) assertSame(option, AsnOidPosition.of(option.id))
        for (option in AsnDefinitionsWrap.entries) assertSame(option, AsnDefinitionsWrap.of(option.id))
        for (option in AsnBeginWrap.entries) assertSame(option, AsnBeginWrap.of(option.id))
        for (option in AsnDefinitionsPosition.entries) assertSame(option, AsnDefinitionsPosition.of(option.id))
        for (option in AsnAssignPosition.entries) assertSame(option, AsnAssignPosition.of(option.id))
        assertEquals(AsnOidWrap.entries.size, AsnOidWrap.entries.map { it.id }.toSet().size)
        assertEquals(AsnOidPosition.entries.size, AsnOidPosition.entries.map { it.id }.toSet().size)
        assertEquals(AsnDefinitionsWrap.entries.size, AsnDefinitionsWrap.entries.map { it.id }.toSet().size)
        assertEquals(AsnBeginWrap.entries.size, AsnBeginWrap.entries.map { it.id }.toSet().size)
        assertEquals(AsnDefinitionsPosition.entries.size, AsnDefinitionsPosition.entries.map { it.id }.toSet().size)
        assertEquals(AsnAssignPosition.entries.size, AsnAssignPosition.entries.map { it.id }.toSet().size)
    }

    /**
     * Use case: changed options are saved to the settings file and read again.
     * Expected: every changed option has its value again after reading, the others have their default.
     */
    fun testSettingsAreWrittenAndRead() {
        val container = CodeStyle.createTestSettings(null)
        val changed = AsnCodeStyleSettings(container)
        changed.OID_WRAP = AsnOidWrap.WRAPPED.id
        changed.OID_POSITION = AsnOidPosition.NEW_LINE.id
        changed.DEFINITIONS_WRAP = AsnDefinitionsWrap.ALWAYS_WRAPPED.id
        changed.BEGIN_WRAP = AsnBeginWrap.NEW_LINE.id
        changed.DEFINITIONS_POSITION = AsnDefinitionsPosition.SAME_LINE.id
        changed.ASSIGN_POSITION = AsnAssignPosition.SAME_LINE.id
        changed.SPACE_AROUND_ASSIGN = false
        changed.SPACE_BEFORE_BRACES = false
        changed.SPACE_BEFORE_CONSTRAINT_PARENTHESES = false
        changed.SPACE_BEFORE_NUMBER_PARENTHESES = true
        changed.SPACE_IN_EMPTY_BRACES = false
        changed.SPACE_IN_EMPTY_PARENTHESES = true
        changed.BLANK_LINES_AFTER_BEGIN = 3
        changed.BLANK_LINES_BEFORE_END = 0
        changed.KEEP_EXTRA_BLANK_LINES = true
        val element = Element("code_scheme")

        changed.writeExternal(element, AsnCodeStyleSettings(container))
        val read = AsnCodeStyleSettings(container)
        read.readExternal(element)

        assertEquals(AsnOidWrap.WRAPPED, read.oidWrap)
        assertEquals(AsnOidPosition.NEW_LINE, read.oidPosition)
        assertEquals(AsnDefinitionsWrap.ALWAYS_WRAPPED, read.definitionsWrap)
        assertEquals(AsnBeginWrap.NEW_LINE, read.beginWrap)
        assertEquals(AsnDefinitionsPosition.SAME_LINE, read.definitionsPosition)
        assertEquals(AsnAssignPosition.SAME_LINE, read.assignPosition)
        assertFalse(read.SPACE_AROUND_ASSIGN)
        assertFalse(read.SPACE_BEFORE_BRACES)
        assertFalse(read.SPACE_BEFORE_CONSTRAINT_PARENTHESES)
        assertTrue(read.SPACE_BEFORE_NUMBER_PARENTHESES)
        assertFalse(read.SPACE_IN_EMPTY_BRACES)
        assertTrue(read.SPACE_IN_EMPTY_PARENTHESES)
        assertEquals(3, read.BLANK_LINES_AFTER_BEGIN)
        assertEquals(0, read.BLANK_LINES_BEFORE_END)
        assertTrue(read.KEEP_EXTRA_BLANK_LINES)
    }

    /**
     * Use case: the settings page asks the provider which options the tab "Wrapping and Braces" shows.
     * Expected: the six header layouts as selections (their labels and ids), all in the group "Module header", the
     * switch for further blank lines (a checkbox, no selection values) in the group "Module body" and the right margin
     * (hard wrap) as standard option of the IDE.
     */
    fun testWrappingTabShowsTheHeaderOptions() {
        val customizer = customizedFor(LanguageCodeStyleSettingsProvider.SettingsType.WRAPPING_AND_BRACES_SETTINGS)
        val options = customizer.options

        assertEquals(listOf("RIGHT_MARGIN"), customizer.standardOptions)

        assertEquals(
            listOf(
                AsnCodeStyleSettings.FIELD_OID_POSITION,
                AsnCodeStyleSettings.FIELD_OID_WRAP,
                AsnCodeStyleSettings.FIELD_DEFINITIONS_POSITION,
                AsnCodeStyleSettings.FIELD_DEFINITIONS_WRAP,
                AsnCodeStyleSettings.FIELD_ASSIGN_POSITION,
                AsnCodeStyleSettings.FIELD_BEGIN_WRAP,
                AsnCodeStyleSettings.FIELD_KEEP_EXTRA_BLANK_LINES,
            ),
            options.keys.toList(),
        )
        val keep = options.getValue(AsnCodeStyleSettings.FIELD_KEEP_EXTRA_BLANK_LINES)
        assertEquals(AsnBundle.message("codestyle.option.keep-extra-blank-lines"), keep.title)
        assertEquals(AsnBundle.message("codestyle.group.module-body"), keep.group)
        assertTrue(keep.options.isEmpty())
        val oid = options.getValue(AsnCodeStyleSettings.FIELD_OID_WRAP)
        assertEquals(AsnBundle.message("codestyle.option.oid-wrap"), oid.title)
        assertEquals(AsnBundle.message("codestyle.group.module-header"), oid.group)
        assertEquals(AsnOidWrap.entries.map { AsnBundle.message(it.textKey) }, (oid.options[0] as Array<*>).toList())
        assertEquals(AsnOidWrap.entries.map { it.id }, (oid.options[1] as IntArray).toList())
    }

    /**
     * Use case: the settings page asks the provider which options the tab "Spacing" shows.
     * Expected: the space within braces and within parentheses as standard options of the IDE, the space around `::=`
     * the three spaces in front of an opening brace or parenthesis (braces, constraint, named number) in the group
     * "Before opening brackets" and the space within empty braces and empty parentheses in the group "Within empty
     * brackets", all as switches (checkboxes, no selection values).
     */
    fun testSpacingTabShowsTheSpaceOptions() {
        val customizer = customizedFor(LanguageCodeStyleSettingsProvider.SettingsType.SPACING_SETTINGS)
        val options = customizer.options

        assertEquals(listOf("SPACE_WITHIN_BRACES", "SPACE_WITHIN_PARENTHESES"), customizer.standardOptions)
        assertEquals(
            mapOf("SPACE_WITHIN_BRACES" to AsnBundle.message("codestyle.option.space-within-braces")),
            customizer.renamedOptions,
        )
        assertEquals(
            listOf(
                AsnCodeStyleSettings.FIELD_SPACE_AROUND_ASSIGN,
                AsnCodeStyleSettings.FIELD_SPACE_BEFORE_BRACES,
                AsnCodeStyleSettings.FIELD_SPACE_BEFORE_CONSTRAINT_PARENTHESES,
                AsnCodeStyleSettings.FIELD_SPACE_BEFORE_NUMBER_PARENTHESES,
                AsnCodeStyleSettings.FIELD_SPACE_IN_EMPTY_BRACES,
                AsnCodeStyleSettings.FIELD_SPACE_IN_EMPTY_PARENTHESES,
            ),
            options.keys.toList(),
        )
        assertTrue(options.values.all { it.options.isEmpty() })
        for (field in listOf(
            AsnCodeStyleSettings.FIELD_SPACE_BEFORE_BRACES,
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
     * Use case: the settings page asks the provider which options the tab "Blank Lines" shows.
     * Expected: the number of blank lines behind `BEGIN` and in front of `END` (whole numbers, so no selection values),
     * both in the group "Minimum Blank Lines" of the IDE (the only group of this tab that takes custom options with a
     * number), and no standard option.
     */
    fun testBlankLinesTabShowsTheBlankLineCounts() {
        val customizer = customizedFor(LanguageCodeStyleSettingsProvider.SettingsType.BLANK_LINES_SETTINGS)
        val options = customizer.options
        val group = CodeStyleSettingsCustomizableOptions.getInstance().BLANK_LINES

        assertEquals(
            listOf(AsnCodeStyleSettings.FIELD_BLANK_LINES_AFTER_BEGIN, AsnCodeStyleSettings.FIELD_BLANK_LINES_BEFORE_END),
            options.keys.toList(),
        )
        assertEquals(AsnBundle.message("codestyle.option.blank-lines-after-begin"), options.getValue(AsnCodeStyleSettings.FIELD_BLANK_LINES_AFTER_BEGIN).title)
        assertEquals(AsnBundle.message("codestyle.option.blank-lines-before-end"), options.getValue(AsnCodeStyleSettings.FIELD_BLANK_LINES_BEFORE_END).title)
        assertTrue(options.values.all { it.group == group && it.options.isEmpty() })
        assertTrue(customizer.standardOptions.isEmpty())
    }

    /**
     * Use case: the settings page asks the provider for the other tab "Tabs and Indents".
     * Expected: no own options there.
     */
    fun testOtherTabsHaveNoOwnOptions() {
        val customizer = customizedFor(LanguageCodeStyleSettingsProvider.SettingsType.INDENT_SETTINGS)

        assertTrue(customizer.options.isEmpty())
        assertTrue(customizer.standardOptions.isEmpty())
    }

    /**
     * Use case: the preview of the tab "Spacing" has to show the options for the space within empty pairs.
     * Expected: the sample of this tab has an empty pair of braces and an empty pair of parentheses.
     */
    fun testSpacingSampleShowsEmptyBracketPairs() {
        val provider = checkNotNull(LanguageCodeStyleSettingsProvider.forLanguage(AsnLanguage))
        val sample = checkNotNull(provider.getCodeSample(LanguageCodeStyleSettingsProvider.SettingsType.SPACING_SETTINGS))

        assertTrue(sample.contains("{ }"))
        assertTrue(sample.contains("( )"))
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
