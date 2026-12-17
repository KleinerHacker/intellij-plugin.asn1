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
import com.intellij.psi.codeStyle.CodeStyleSettings
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType

/**
 * Tests for [AsnStructuresCodeStylePanel], the tab "Structures" of the code style page: it must show the layout and the
 * number of elements of every group of lists, write them back and tell when something is changed.
 */
class AsnStructuresCodeStylePanelTest : BasePlatformTestCase() {
    private lateinit var settings: CodeStyleSettings

    private lateinit var panel: AsnStructuresCodeStylePanel

    private val custom: AsnCodeStyleSettings
        get() = settings.getCustomSettings(AsnCodeStyleSettings::class.java)

    override fun setUp() {
        super.setUp()
        settings = CodeStyle.createTestSettings(CodeStyle.getSettings(project))
        panel = AsnStructuresCodeStylePanel(settings, settings)
    }

    override fun tearDown() {
        try {
            panel.dispose()
        } finally {
            super.tearDown()
        }
    }

    private fun previewText(): String {
        val method = AsnStructuresCodeStylePanel::class.java.getDeclaredMethod("previewSample").apply { isAccessible = true }
        return method.invoke(panel) as String
    }

    /**
     * Use case: the page shows the tab; its title is the one of the tab strip.
     * Expected: the title is "Structures".
     */
    fun testTabTitle() {
        val title = AsnStructuresCodeStylePanel::class.java.getDeclaredMethod("tabTitle").apply { isAccessible = true }.invoke(panel)

        assertEquals(AsnBundle.message("codestyle.tab.structures"), title)
    }

    /**
     * Use case: every group of lists is set to another layout and another number, and the user does not touch the controls.
     * Expected: the tab does not report a change, and writing the controls into other settings gives the same layout and
     * number for every group, and the same blank lines for every group of the types.
     */
    fun testResetShowsTheSettingsAndApplyWritesThemBack() {
        for ((index, group) in AsnListGroup.entries.withIndex()) {
            custom.setListWrap(group, AsnListWrap.entries[index % AsnListWrap.entries.size])
            custom.setListWrapCount(group, 10 + index)
            custom.setTypeBlankLines(group, index)
        }

        panel.reset(settings)
        val target = CodeStyle.createTestSettings(null)
        panel.apply(target)

        assertFalse(panel.isModified(settings))
        val written = target.getCustomSettings(AsnCodeStyleSettings::class.java)
        for ((index, group) in AsnListGroup.entries.withIndex()) {
            assertEquals(group.name, AsnListWrap.entries[index % AsnListWrap.entries.size], written.listWrap(group))
            assertEquals(group.name, 10 + index, written.listWrapCount(group))
            assertEquals(group.name, if (group.section == AsnListSection.TYPES) index else 0, written.typeBlankLines(group))
        }
    }

    /**
     * Use case: the layout of one phrase of an object and its number of parts are set, and the user does not touch the controls.
     * Expected: the tab does not report a change, and writing the controls into other settings gives the same layout and
     * number.
     */
    fun testPhraseSettingsAreShownAndWrittenBack() {
        custom.setObjectPhraseWrap(AsnListWrap.WRAP_ABOVE_COUNT)
        custom.setObjectPhraseWrapCount(7)

        panel.reset(settings)
        val target = CodeStyle.createTestSettings(null)
        panel.apply(target)

        assertFalse(panel.isModified(settings))
        val written = target.getCustomSettings(AsnCodeStyleSettings::class.java)
        assertEquals(AsnListWrap.WRAP_ABOVE_COUNT, written.objectPhraseWrap())
        assertEquals(7, written.objectPhraseWrapCount())
        assertTrue(panel.processListOptions().contains(AsnBundle.message("codestyle.object-phrase")))
    }

    /**
     * Use case: the controls show the settings, then a layout is changed elsewhere (e.g. another scheme is chosen).
     * Expected: the tab reports a change until it is reset again.
     */
    fun testChangedSettingsAreReported() {
        panel.reset(settings)

        custom.setListWrap(AsnListGroup.OID_VALUE, AsnListWrap.ALWAYS_WRAPPED)

        assertTrue(panel.isModified(settings))
        panel.reset(settings)
        assertFalse(panel.isModified(settings))
    }

    /**
     * Use case: a settings file holds numbers outside of the range of 1 to 99.
     * Expected: the controls show and write the nearest valid number; nothing fails.
     */
    fun testCountsAreLimited() {
        custom.STRUCTURE_TYPE_WRAP_COUNT = 0
        custom.ENUMERATED_TYPE_WRAP_COUNT = 1000

        panel.reset(settings)
        val target = CodeStyle.createTestSettings(null)
        panel.apply(target)

        val written = target.getCustomSettings(AsnCodeStyleSettings::class.java)
        assertEquals(AsnCodeStyleSettings.MIN_LIST_WRAP_COUNT, written.listWrapCount(AsnListGroup.STRUCTURE_TYPE))
        assertEquals(AsnCodeStyleSettings.MAX_LIST_WRAP_COUNT, written.listWrapCount(AsnListGroup.ENUMERATED_TYPE))
    }

    /**
     * Use case: the settings search of the IDE asks the tab for its texts.
     * Expected: the sections, the groups and the layouts are found.
     */
    fun testOptionsAreSearchable() {
        val options = panel.processListOptions()

        for (section in AsnListSection.entries) assertTrue(options.contains(AsnBundle.message(section.textKey)))
        for (group in AsnListGroup.entries) assertTrue(options.contains(AsnBundle.message(group.textKey)))
        for (wrap in AsnListWrap.entries) assertTrue(options.contains(AsnBundle.message(wrap.textKey)))
        assertTrue(options.contains(AsnBundle.message("codestyle.list.blank-lines")))
    }

    /**
     * Use case: the groups of lists are shown in sections.
     * Expected: every group belongs to a section, and every section has a group.
     */
    fun testEverySectionHasGroups() {
        for (section in AsnListSection.entries) {
            assertTrue(section.name, AsnListGroup.entries.any { it.section == section })
        }
    }

    /**
     * Use case: the preview of the tab is formatted with the settings.
     * Expected: the text of the preview is valid ASN.1 without a parser error and has a list for every group.
     */
    fun testPreviewIsValidAsn() {
        val sample = previewText()

        val file = myFixture.configureByText(AsnFileType, sample)

        assertEquals(emptyList<PsiErrorElement>(), PsiTreeUtil.findChildrenOfType(file, PsiErrorElement::class.java).toList())
        for (word in listOf("CHOICE", "ENUMERATED", "BIT STRING", "SEQUENCE", "WITH COMPONENTS", "OBJECT IDENTIFIER", "SEQUENCE OF")) {
            assertTrue(word, sample.contains(word))
        }
    }
}
