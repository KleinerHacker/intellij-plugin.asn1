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
     * of the global setting (-1), one blank line behind `BEGIN`, in front of `END` and before and behind a structure, an
     * enumeration and a bit string with a list, further blank lines kept.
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
        assertFalse(custom.SPACE_AROUND_DOT)
        assertTrue(common.SPACE_WITHIN_BRACES)
        assertFalse(common.SPACE_WITHIN_PARENTHESES)
        assertTrue(custom.SPACE_BEFORE_BRACES)
        assertTrue(custom.SPACE_BEFORE_CONSTRAINT_PARENTHESES)
        assertFalse(custom.SPACE_BEFORE_NUMBER_PARENTHESES)
        assertTrue(custom.SPACE_IN_EMPTY_BRACES)
        assertFalse(custom.SPACE_IN_EMPTY_PARENTHESES)
        assertEquals(1, custom.BLANK_LINES_AFTER_BEGIN)
        assertEquals(1, custom.BLANK_LINES_BEFORE_END)
        assertTrue(custom.KEEP_EXTRA_BLANK_LINES)
        for (group in AsnListGroup.entries.filter { it.section == AsnListSection.TYPES }) {
            assertEquals(group.name, 1, custom.typeBlankLines(group))
        }
        assertFalse(custom.SPACE_AROUND_RANGE)
        assertTrue(custom.SPACE_AROUND_SET_OPERATORS)
        assertTrue(custom.SPACE_AROUND_EXCEPTION_MARK)
        assertFalse(common.SPACE_BEFORE_COMMA)
        assertTrue(common.SPACE_AFTER_COMMA)
        assertFalse(common.SPACE_BEFORE_COLON)
        assertTrue(common.SPACE_AFTER_COLON)
    }

    /**
     * Use case: the code style settings of a project that has not been changed, the lists between braces.
     * Expected: the components of `SEQUENCE`, `SET` and `CHOICE` and the values of `SEQUENCE` and `SET` are always wrapped,
     * enumerations and bit strings (types and values) are wrapped above 3 elements, the values of an object identifier and
     * the list of `WITH COMPONENTS` stay in one line (the number of the latter is 1 if the layout is changed).
     */
    fun testListWrapDefaults() {
        val custom = CodeStyle.getSettings(project).getCustomSettings(AsnCodeStyleSettings::class.java)

        assertEquals(AsnListWrap.ALWAYS_WRAPPED, custom.listWrap(AsnListGroup.STRUCTURE_TYPE))
        assertEquals(AsnListWrap.WRAP_ABOVE_COUNT, custom.listWrap(AsnListGroup.ENUMERATED_TYPE))
        assertEquals(AsnListWrap.WRAP_ABOVE_COUNT, custom.listWrap(AsnListGroup.BIT_STRING_TYPE))
        assertEquals(AsnListWrap.ALWAYS_WRAPPED, custom.listWrap(AsnListGroup.STRUCTURE_VALUE))
        assertEquals(AsnListWrap.WRAP_ABOVE_COUNT, custom.listWrap(AsnListGroup.BIT_STRING_VALUE))
        assertEquals(AsnListWrap.SINGLE_LINE, custom.listWrap(AsnListGroup.OID_VALUE))
        assertEquals(AsnListWrap.SINGLE_LINE, custom.listWrap(AsnListGroup.WITH_COMPONENTS))
        for (group in AsnListGroup.entries) {
            assertEquals(group.name, if (group == AsnListGroup.WITH_COMPONENTS) 1 else 3, custom.listWrapCount(group))
        }
    }

    /**
     * Use case: a settings file holds a layout id that no option has and numbers outside of the range of the settings page.
     * Expected: the default layout of the group is taken for the unknown id, the number is limited to 1 and 99.
     */
    fun testListWrapUnknownIdAndCountAreLimited() {
        val custom = AsnCodeStyleSettings(CodeStyle.createTestSettings(null))
        custom.STRUCTURE_TYPE_WRAP = 42
        custom.OID_VALUE_WRAP = -1
        custom.STRUCTURE_VALUE_WRAP_COUNT = 0
        custom.WITH_COMPONENTS_WRAP_COUNT = 500

        assertEquals(AsnListWrap.ALWAYS_WRAPPED, custom.listWrap(AsnListGroup.STRUCTURE_TYPE))
        assertEquals(AsnListWrap.SINGLE_LINE, custom.listWrap(AsnListGroup.OID_VALUE))
        assertEquals(AsnCodeStyleSettings.MIN_LIST_WRAP_COUNT, custom.listWrapCount(AsnListGroup.STRUCTURE_VALUE))
        assertEquals(AsnCodeStyleSettings.MAX_LIST_WRAP_COUNT, custom.listWrapCount(AsnListGroup.WITH_COMPONENTS))
    }

    /**
     * Use case: the number of blank lines around the declarations of a type is set and read through the group, with
     * numbers outside of the range of the settings page, and for a group that is no type.
     * Expected: every type group has its own field, named after it; the number is limited to 0 and 10; a group of a value
     * or a constraint has none (0), setting it changes nothing.
     */
    fun testTypeBlankLinesAreStoredPerGroupAndLimited() {
        val custom = AsnCodeStyleSettings(CodeStyle.createTestSettings(null))

        custom.setTypeBlankLines(AsnListGroup.STRUCTURE_TYPE, 4)
        custom.setTypeBlankLines(AsnListGroup.ENUMERATED_TYPE, -2)
        custom.setTypeBlankLines(AsnListGroup.BIT_STRING_TYPE, 99)
        custom.setTypeBlankLines(AsnListGroup.OID_VALUE, 5)

        assertEquals(4, AsnCodeStyleSettings::class.java.getField(AsnCodeStyleSettings.blankLinesFieldOf(AsnListGroup.STRUCTURE_TYPE)).getInt(custom))
        assertEquals(4, custom.typeBlankLines(AsnListGroup.STRUCTURE_TYPE))
        assertEquals(0, custom.typeBlankLines(AsnListGroup.ENUMERATED_TYPE))
        assertEquals(AsnCodeStyleSettings.MAX_BLANK_LINES, custom.typeBlankLines(AsnListGroup.BIT_STRING_TYPE))
        assertEquals(0, custom.typeBlankLines(AsnListGroup.OID_VALUE))
    }

    /**
     * Use case: the layout and the number of every group of lists are set and read through the group.
     * Expected: every group has its own two fields, named after it, and setting one group leaves the others alone.
     */
    fun testListWrapIsStoredPerGroup() {
        val custom = AsnCodeStyleSettings(CodeStyle.createTestSettings(null))

        for ((index, group) in AsnListGroup.entries.withIndex()) {
            val wrap = AsnListWrap.entries[index % AsnListWrap.entries.size]
            custom.setListWrap(group, wrap)
            custom.setListWrapCount(group, 10 + index)

            val wrapField = AsnCodeStyleSettings::class.java.getField(AsnCodeStyleSettings.wrapFieldOf(group))
            val countField = AsnCodeStyleSettings::class.java.getField(AsnCodeStyleSettings.wrapCountFieldOf(group))
            assertEquals(group.name, wrap.id, wrapField.getInt(custom))
            assertEquals(group.name, 10 + index, countField.getInt(custom))
            assertEquals(group.name, wrap, custom.listWrap(group))
            assertEquals(group.name, 10 + index, custom.listWrapCount(group))
        }
    }

    /**
     * Use case: the settings of the body of an information object and of its phrases, for both notations, unchanged and
     * changed.
     * Expected: the raw notation is always wrapped by default, the notation of `WITH SYNTAX` is wrapped if it does not fit
     * (above 3 phrases when the count is chosen); a phrase of both is wrapped only if it does not fit; the two notations
     * are set apart from each other, the numbers are limited, an unknown stored layout falls back to the default, and
     * everything is persisted.
     */
    fun testObjectSettings() {
        val container = CodeStyle.createTestSettings(null)
        val custom = AsnCodeStyleSettings(container)

        assertEquals(AsnListWrap.ALWAYS_WRAPPED, custom.listWrap(AsnListGroup.OBJECT_RAW))
        assertEquals(AsnListWrap.WRAP_IF_LONG, custom.listWrap(AsnListGroup.OBJECT_SYNTAX))
        for (group in listOf(AsnListGroup.OBJECT_RAW, AsnListGroup.OBJECT_SYNTAX)) {
            assertEquals(group.name, 3, custom.listWrapCount(group))
            assertEquals(group.name, AsnListWrap.WRAP_IF_LONG, custom.objectPhraseWrap(group))
            assertEquals(group.name, 3, custom.objectPhraseWrapCount(group))
        }

        custom.setListWrap(AsnListGroup.OBJECT_RAW, AsnListWrap.SINGLE_LINE)
        custom.setListWrapCount(AsnListGroup.OBJECT_SYNTAX, 9)
        custom.setObjectPhraseWrap(AsnListGroup.OBJECT_RAW, AsnListWrap.WRAP_ABOVE_COUNT)
        custom.setObjectPhraseWrapCount(AsnListGroup.OBJECT_RAW, 1000)
        assertEquals(AsnCodeStyleSettings.MAX_LIST_WRAP_COUNT, custom.objectPhraseWrapCount(AsnListGroup.OBJECT_RAW))
        custom.setObjectPhraseWrapCount(AsnListGroup.OBJECT_RAW, 0)
        assertEquals(AsnCodeStyleSettings.MIN_LIST_WRAP_COUNT, custom.objectPhraseWrapCount(AsnListGroup.OBJECT_RAW))
        custom.setObjectPhraseWrapCount(AsnListGroup.OBJECT_RAW, 5)
        custom.setObjectPhraseWrap(AsnListGroup.OBJECT_SYNTAX, AsnListWrap.ALWAYS_WRAPPED)
        custom.setObjectPhraseWrapCount(AsnListGroup.OBJECT_SYNTAX, 6)

        // The other notation and the other groups are not touched.
        assertEquals(AsnListWrap.WRAP_IF_LONG, custom.listWrap(AsnListGroup.OBJECT_SYNTAX))
        assertEquals(3, custom.listWrapCount(AsnListGroup.OBJECT_RAW))
        assertEquals(AsnListGroup.WITH_SYNTAX.defaultWrap, custom.listWrap(AsnListGroup.WITH_SYNTAX))

        val element = Element("code_scheme")
        custom.writeExternal(element, AsnCodeStyleSettings(container))
        val read = AsnCodeStyleSettings(container)
        read.readExternal(element)
        assertEquals(AsnListWrap.SINGLE_LINE, read.listWrap(AsnListGroup.OBJECT_RAW))
        assertEquals(AsnListWrap.WRAP_IF_LONG, read.listWrap(AsnListGroup.OBJECT_SYNTAX))
        assertEquals(9, read.listWrapCount(AsnListGroup.OBJECT_SYNTAX))
        assertEquals(AsnListWrap.WRAP_ABOVE_COUNT, read.objectPhraseWrap(AsnListGroup.OBJECT_RAW))
        assertEquals(5, read.objectPhraseWrapCount(AsnListGroup.OBJECT_RAW))
        assertEquals(AsnListWrap.ALWAYS_WRAPPED, read.objectPhraseWrap(AsnListGroup.OBJECT_SYNTAX))
        assertEquals(6, read.objectPhraseWrapCount(AsnListGroup.OBJECT_SYNTAX))

        read.OBJECT_RAW_PHRASE_WRAP = -1
        read.OBJECT_SYNTAX_PHRASE_WRAP = -1
        assertEquals(AsnListWrap.WRAP_IF_LONG, read.objectPhraseWrap(AsnListGroup.OBJECT_RAW))
        assertEquals(AsnListWrap.WRAP_IF_LONG, read.objectPhraseWrap(AsnListGroup.OBJECT_SYNTAX))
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
        assertEquals(AsnListWrap.ALWAYS_WRAPPED, AsnListWrap.of(99, AsnListWrap.ALWAYS_WRAPPED))
        assertEquals(AsnListWrap.SINGLE_LINE, AsnListWrap.of(-3, AsnListWrap.SINGLE_LINE))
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
        for (option in AsnListWrap.entries) assertSame(option, AsnListWrap.of(option.id, AsnListWrap.SINGLE_LINE))
        assertEquals(AsnOidWrap.entries.size, AsnOidWrap.entries.map { it.id }.toSet().size)
        assertEquals(AsnOidPosition.entries.size, AsnOidPosition.entries.map { it.id }.toSet().size)
        assertEquals(AsnDefinitionsWrap.entries.size, AsnDefinitionsWrap.entries.map { it.id }.toSet().size)
        assertEquals(AsnBeginWrap.entries.size, AsnBeginWrap.entries.map { it.id }.toSet().size)
        assertEquals(AsnDefinitionsPosition.entries.size, AsnDefinitionsPosition.entries.map { it.id }.toSet().size)
        assertEquals(AsnAssignPosition.entries.size, AsnAssignPosition.entries.map { it.id }.toSet().size)
        assertEquals(AsnListWrap.entries.size, AsnListWrap.entries.map { it.id }.toSet().size)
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
        changed.SPACE_AROUND_DOT = true
        changed.SPACE_BEFORE_BRACES = false
        changed.SPACE_BEFORE_CONSTRAINT_PARENTHESES = false
        changed.SPACE_BEFORE_NUMBER_PARENTHESES = true
        changed.SPACE_IN_EMPTY_BRACES = false
        changed.SPACE_IN_EMPTY_PARENTHESES = true
        changed.BLANK_LINES_AFTER_BEGIN = 3
        changed.BLANK_LINES_BEFORE_END = 0
        changed.KEEP_EXTRA_BLANK_LINES = false
        changed.setTypeBlankLines(AsnListGroup.STRUCTURE_TYPE, 3)
        changed.setTypeBlankLines(AsnListGroup.BIT_STRING_TYPE, 0)
        changed.SPACE_AROUND_RANGE = true
        changed.SPACE_AROUND_SET_OPERATORS = false
        changed.SPACE_AROUND_EXCEPTION_MARK = false
        changed.setListWrap(AsnListGroup.STRUCTURE_TYPE, AsnListWrap.SINGLE_LINE)
        changed.setListWrapCount(AsnListGroup.STRUCTURE_TYPE, 7)
        changed.setListWrap(AsnListGroup.OID_VALUE, AsnListWrap.WRAP_IF_LONG)
        changed.setListWrap(AsnListGroup.WITH_COMPONENTS, AsnListWrap.ALWAYS_WRAPPED)
        changed.setListWrapCount(AsnListGroup.WITH_COMPONENTS, 12)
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
        assertTrue(read.SPACE_AROUND_DOT)
        assertFalse(read.SPACE_BEFORE_BRACES)
        assertFalse(read.SPACE_BEFORE_CONSTRAINT_PARENTHESES)
        assertTrue(read.SPACE_BEFORE_NUMBER_PARENTHESES)
        assertFalse(read.SPACE_IN_EMPTY_BRACES)
        assertTrue(read.SPACE_IN_EMPTY_PARENTHESES)
        assertEquals(3, read.BLANK_LINES_AFTER_BEGIN)
        assertEquals(0, read.BLANK_LINES_BEFORE_END)
        assertFalse(read.KEEP_EXTRA_BLANK_LINES)
        assertEquals(3, read.typeBlankLines(AsnListGroup.STRUCTURE_TYPE))
        assertEquals(0, read.typeBlankLines(AsnListGroup.BIT_STRING_TYPE))
        assertEquals(1, read.typeBlankLines(AsnListGroup.ENUMERATED_TYPE))
        assertTrue(read.SPACE_AROUND_RANGE)
        assertFalse(read.SPACE_AROUND_SET_OPERATORS)
        assertFalse(read.SPACE_AROUND_EXCEPTION_MARK)
        assertEquals(AsnListWrap.SINGLE_LINE, read.listWrap(AsnListGroup.STRUCTURE_TYPE))
        assertEquals(7, read.listWrapCount(AsnListGroup.STRUCTURE_TYPE))
        assertEquals(AsnListWrap.WRAP_IF_LONG, read.listWrap(AsnListGroup.OID_VALUE))
        assertEquals(AsnListWrap.ALWAYS_WRAPPED, read.listWrap(AsnListGroup.WITH_COMPONENTS))
        assertEquals(12, read.listWrapCount(AsnListGroup.WITH_COMPONENTS))
        assertEquals(AsnListWrap.ALWAYS_WRAPPED, read.listWrap(AsnListGroup.STRUCTURE_VALUE))
        assertEquals(3, read.listWrapCount(AsnListGroup.ENUMERATED_TYPE))
    }

    /**
     * Use case: the settings page asks the provider which options the tab "Wrapping and Braces" shows.
     * Expected: the right margin (hard wrap) as standard option of the IDE, the five switches that align a list in
     * columns and the switch for the documentation comments as custom options; the options of the module and of the lists are in the tabs "Module" and "Structures",
     * which cannot be shown by a standard tab (they need numbers).
     */
    fun testWrappingTabShowsOnlyTheRightMargin() {
        val customizer = customizedFor(LanguageCodeStyleSettingsProvider.SettingsType.WRAPPING_AND_BRACES_SETTINGS)

        assertEquals(listOf("RIGHT_MARGIN"), customizer.standardOptions)
        assertEquals(
            listOf(
                AsnCodeStyleSettings.FIELD_ALIGN_STRUCTURES,
                AsnCodeStyleSettings.FIELD_ALIGN_CLASSES,
                AsnCodeStyleSettings.FIELD_ALIGN_OBJECT_RAW,
                AsnCodeStyleSettings.FIELD_ALIGN_OBJECT_SYNTAX,
                AsnCodeStyleSettings.FIELD_ALIGN_WITH_COMPONENTS,
                AsnCodeStyleSettings.FIELD_FORMAT_DOC_COMMENTS,
            ),
            customizer.options.keys.toList(),
        )
        val groups = customizer.options.values.map { it.group }
        assertTrue(groups.dropLast(1).all { it == AsnBundle.message("codestyle.group.align") })
        assertEquals(AsnBundle.message("codestyle.group.doc-comments"), groups.last())
    }

    /**
     * Use case: the settings page asks the provider which options the tab "Spacing" shows.
     * Expected: the space within braces and within parentheses and the space before and after comma and colon as standard
     * options of the IDE, the space around `::=`, the three spaces in front of an opening brace or parenthesis (braces,
     * constraint, named number) in the group "Before opening brackets", the space within empty braces and empty
     * parentheses in the group "Within empty brackets" and the space around `..`, `|` and `^`, `!` in the group
     * "Constraint operators", all as switches (checkboxes, no selection values).
     */
    fun testSpacingTabShowsTheSpaceOptions() {
        val customizer = customizedFor(LanguageCodeStyleSettingsProvider.SettingsType.SPACING_SETTINGS)
        val options = customizer.options

        assertEquals(
            listOf(
                "SPACE_WITHIN_BRACES", "SPACE_WITHIN_PARENTHESES", "SPACE_WITHIN_BRACKETS", "SPACE_BEFORE_COMMA",
                "SPACE_AFTER_COMMA",
                "SPACE_BEFORE_COLON", "SPACE_AFTER_COLON",
            ),
            customizer.standardOptions,
        )
        assertEquals(
            mapOf(
                "SPACE_WITHIN_BRACES" to AsnBundle.message("codestyle.option.space-within-braces"),
                "SPACE_WITHIN_BRACKETS" to AsnBundle.message("codestyle.option.space-within-brackets"),
            ),
            customizer.renamedOptions,
        )
        assertEquals(
            listOf(
                AsnCodeStyleSettings.FIELD_SPACE_AROUND_ASSIGN,
                AsnCodeStyleSettings.FIELD_SPACE_AROUND_DOT,
                AsnCodeStyleSettings.FIELD_SPACE_BEFORE_BRACES,
                AsnCodeStyleSettings.FIELD_SPACE_BEFORE_CONSTRAINT_PARENTHESES,
                AsnCodeStyleSettings.FIELD_SPACE_BEFORE_NUMBER_PARENTHESES,
                AsnCodeStyleSettings.FIELD_SPACE_BEFORE_BRACKETS,
                AsnCodeStyleSettings.FIELD_SPACE_IN_EMPTY_BRACES,
                AsnCodeStyleSettings.FIELD_SPACE_IN_EMPTY_PARENTHESES,
                AsnCodeStyleSettings.FIELD_SPACE_IN_EMPTY_BRACKETS,
                AsnCodeStyleSettings.FIELD_SPACE_AROUND_RANGE,
                AsnCodeStyleSettings.FIELD_SPACE_AROUND_SET_OPERATORS,
                AsnCodeStyleSettings.FIELD_SPACE_AROUND_EXCEPTION_MARK,
            ),
            options.keys.toList(),
        )
        assertTrue(options.values.all { it.options.isEmpty() })
        assertEquals(
            AsnBundle.message("codestyle.group.object-class-field"),
            options.getValue(AsnCodeStyleSettings.FIELD_SPACE_AROUND_DOT).group,
        )
        for (field in listOf(
            AsnCodeStyleSettings.FIELD_SPACE_BEFORE_BRACES,
            AsnCodeStyleSettings.FIELD_SPACE_BEFORE_CONSTRAINT_PARENTHESES,
            AsnCodeStyleSettings.FIELD_SPACE_BEFORE_NUMBER_PARENTHESES,
            AsnCodeStyleSettings.FIELD_SPACE_BEFORE_BRACKETS,
        )) {
            assertEquals(AsnBundle.message("codestyle.group.before-brackets"), options.getValue(field).group)
        }
        for (field in listOf(
            AsnCodeStyleSettings.FIELD_SPACE_IN_EMPTY_BRACES, AsnCodeStyleSettings.FIELD_SPACE_IN_EMPTY_PARENTHESES,
            AsnCodeStyleSettings.FIELD_SPACE_IN_EMPTY_BRACKETS,
        )) {
            assertEquals(AsnBundle.message("codestyle.group.empty-brackets"), options.getValue(field).group)
        }
        for (field in listOf(
            AsnCodeStyleSettings.FIELD_SPACE_AROUND_RANGE,
            AsnCodeStyleSettings.FIELD_SPACE_AROUND_SET_OPERATORS,
            AsnCodeStyleSettings.FIELD_SPACE_AROUND_EXCEPTION_MARK,
        )) {
            assertEquals(AsnBundle.message("codestyle.group.constraint-operators"), options.getValue(field).group)
        }
    }

    /**
     * Use case: the settings page asks the provider which options the tab "Blank Lines" would show.
     * Expected: none, the blank lines are set in the tab "Module"; the page does not add the tab "Blank Lines".
     */
    fun testBlankLinesTabHasNoOptions() {
        val customizer = customizedFor(LanguageCodeStyleSettingsProvider.SettingsType.BLANK_LINES_SETTINGS)

        assertTrue(customizer.options.isEmpty())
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
     * Expected: the sample of this tab has an empty pair of braces and an empty pair of parentheses, and the operators of a
     * constraint, a comma and a colon for the other options.
     */
    fun testSpacingSampleShowsEmptyBracketPairs() {
        val provider = checkNotNull(LanguageCodeStyleSettingsProvider.forLanguage(AsnLanguage))
        val sample = checkNotNull(provider.getCodeSample(LanguageCodeStyleSettingsProvider.SettingsType.SPACING_SETTINGS))

        assertTrue(sample.contains("{ }"))
        assertTrue(sample.contains("( )"))
        assertTrue(sample.contains("|") && sample.contains("!") && sample.contains(".."))
        assertTrue(sample.contains(", ") && sample.contains(": "))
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
