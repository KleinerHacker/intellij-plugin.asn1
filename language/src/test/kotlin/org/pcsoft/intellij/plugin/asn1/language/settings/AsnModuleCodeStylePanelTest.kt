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
 * Tests for [AsnModuleCodeStylePanel], the tab "Module" of the code style page: it must show the settings of the module
 * header and of the blank lines, write them back and tell when something is changed.
 */
class AsnModuleCodeStylePanelTest : BasePlatformTestCase() {
    private lateinit var settings: CodeStyleSettings

    private lateinit var panel: AsnModuleCodeStylePanel

    private val custom: AsnCodeStyleSettings
        get() = settings.getCustomSettings(AsnCodeStyleSettings::class.java)

    override fun setUp() {
        super.setUp()
        settings = CodeStyle.createTestSettings(CodeStyle.getSettings(project))
        panel = AsnModuleCodeStylePanel(settings, settings)
    }

    override fun tearDown() {
        try {
            panel.dispose()
        } finally {
            super.tearDown()
        }
    }

    /**
     * Use case: the page shows the tab; its title is the one of the tab strip.
     * Expected: the title is "Module".
     */
    fun testTabTitle() {
        val title = AsnModuleCodeStylePanel::class.java.getDeclaredMethod("tabTitle").apply { isAccessible = true }.invoke(panel)

        assertEquals(AsnBundle.message("codestyle.tab.module"), title)
    }

    /**
     * Use case: the tab is laid out; the choices and the numbers of both groups are compared.
     * Expected: all of them start in the same column and have the same width, so no gap is left between the groups. The
     * borders of a text field and of a list differ by a few pixels, so the widths and the starts may differ by that much.
     */
    fun testControlsFillTheirColumn() {
        val scroll = com.intellij.util.ui.UIUtil.findComponentOfType(panel.panel, javax.swing.JScrollPane::class.java)!!
        val view = scroll.viewport.view as javax.swing.JComponent
        view.setSize(view.preferredSize)
        layoutRecursively(view)

        val boxes = com.intellij.util.ui.UIUtil.findComponentsOfType(view, com.intellij.openapi.ui.ComboBox::class.java)
        val numbers = com.intellij.util.ui.UIUtil.findComponentsOfType(view, com.intellij.ui.components.fields.IntegerField::class.java)
        val all = boxes + numbers
        assertEquals(6, boxes.size)
        assertEquals(2, numbers.size)
        val widths = all.map { it.width }
        val starts = all.map { javax.swing.SwingUtilities.convertPoint(it, 0, 0, view).x }
        assertTrue(widths.toString(), widths.max() - widths.min() <= 8)
        assertTrue(starts.toString(), starts.max() - starts.min() <= 8)
        assertTrue(all.first().width > 0)
    }

    private fun layoutRecursively(component: java.awt.Component) {
        if (component is java.awt.Container) {
            component.doLayout()
            component.components.forEach { layoutRecursively(it) }
        }
    }

    /**
     * Use case: the controls show settings that are not the defaults, and the user does not touch them.
     * Expected: after showing the settings the tab does not report a change, and writing the controls into other settings
     * gives the same values for the header layout, the blank lines and the switch.
     */
    fun testResetShowsTheSettingsAndApplyWritesThemBack() {
        custom.OID_WRAP = AsnOidWrap.WRAPPED.id
        custom.OID_POSITION = AsnOidPosition.NEW_LINE.id
        custom.DEFINITIONS_WRAP = AsnDefinitionsWrap.ALWAYS_WRAPPED.id
        custom.DEFINITIONS_POSITION = AsnDefinitionsPosition.SAME_LINE.id
        custom.ASSIGN_POSITION = AsnAssignPosition.SAME_LINE.id
        custom.BEGIN_WRAP = AsnBeginWrap.NEW_LINE.id
        custom.BLANK_LINES_AFTER_BEGIN = 4
        custom.BLANK_LINES_BEFORE_END = 0
        custom.KEEP_EXTRA_BLANK_LINES = false

        panel.reset(settings)
        val target = CodeStyle.createTestSettings(null)
        panel.apply(target)

        assertFalse(panel.isModified(settings))
        val written = target.getCustomSettings(AsnCodeStyleSettings::class.java)
        assertEquals(AsnOidWrap.WRAPPED, written.oidWrap)
        assertEquals(AsnOidPosition.NEW_LINE, written.oidPosition)
        assertEquals(AsnDefinitionsWrap.ALWAYS_WRAPPED, written.definitionsWrap)
        assertEquals(AsnDefinitionsPosition.SAME_LINE, written.definitionsPosition)
        assertEquals(AsnAssignPosition.SAME_LINE, written.assignPosition)
        assertEquals(AsnBeginWrap.NEW_LINE, written.beginWrap)
        assertEquals(4, written.BLANK_LINES_AFTER_BEGIN)
        assertEquals(0, written.BLANK_LINES_BEFORE_END)
        assertFalse(written.KEEP_EXTRA_BLANK_LINES)
    }

    /**
     * Use case: the controls show the settings, then the settings are changed elsewhere (e.g. another scheme is chosen).
     * Expected: the tab reports a change until it is reset again.
     */
    fun testChangedSettingsAreReported() {
        panel.reset(settings)

        custom.BLANK_LINES_AFTER_BEGIN = 5

        assertTrue(panel.isModified(settings))
        panel.reset(settings)
        assertFalse(panel.isModified(settings))
    }

    /**
     * Use case: a settings file holds a number of blank lines outside of the range of the control.
     * Expected: the control shows the nearest valid number and writes that one; nothing fails.
     */
    fun testBlankLineNumbersAreLimited() {
        custom.BLANK_LINES_AFTER_BEGIN = 99
        custom.BLANK_LINES_BEFORE_END = -4

        panel.reset(settings)
        val target = CodeStyle.createTestSettings(null)
        panel.apply(target)

        val written = target.getCustomSettings(AsnCodeStyleSettings::class.java)
        assertEquals(AsnCodeStyleSettings.MAX_BLANK_LINES, written.BLANK_LINES_AFTER_BEGIN)
        assertEquals(0, written.BLANK_LINES_BEFORE_END)
    }

    /**
     * Use case: the settings search of the IDE asks the tab for its texts.
     * Expected: the options of the module header and of the blank lines are found.
     */
    fun testOptionsAreSearchable() {
        val options = panel.processListOptions()

        assertTrue(options.contains(AsnBundle.message("codestyle.option.oid-wrap")))
        assertTrue(options.contains(AsnBundle.message("codestyle.option.blank-lines-after-begin")))
        assertTrue(options.contains(AsnBundle.message("codestyle.option.keep-extra-blank-lines")))
    }

    /**
     * Use case: the preview of the tab is formatted with the settings.
     * Expected: the text of the preview is valid ASN.1 without a parser error and has a module header and an `END`.
     */
    fun testPreviewIsValidAsn() {
        val method = AsnModuleCodeStylePanel::class.java.getDeclaredMethod("previewSample").apply { isAccessible = true }
        val sample = method.invoke(panel) as String

        val file = myFixture.configureByText(AsnFileType, sample)

        assertEquals(emptyList<PsiErrorElement>(), PsiTreeUtil.findChildrenOfType(file, PsiErrorElement::class.java).toList())
        assertTrue(sample.contains("DEFINITIONS") && sample.contains("BEGIN") && sample.trimEnd().endsWith("END"))
    }
}
